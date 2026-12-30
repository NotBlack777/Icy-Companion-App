package dev.hub.app.plugin

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import androidx.core.content.ContextCompat
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.PermissionUsageLog
import dev.hub.app.root.RootManager
import dev.hub.sdk.HubContext
import dev.hub.sdk.HubPermission
import dev.hub.sdk.HubSensors
import dev.hub.sdk.RootResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The host services handed to one plugin. Everything is filtered through the permissions the user
 * approved for that plugin, so a plugin cannot borrow a capability it never asked for.
 */
class HubContextImpl(
    private val appContext: Context,
    private val extension: InstalledExtension,
    private val permissions: PermissionRequestHost,
    private val root: RootManager,
    override val filesDir: File,
    override val cacheDir: File,
    private val usageLog: PermissionUsageLog,
    private val onClose: () -> Unit,
    private val themeProvider: () -> dev.hub.sdk.HubTheme = { dev.hub.sdk.HubTheme.Default },
) : HubContext {

    /** Active Hub theme snapshot for this plugin; refreshed when the theme changes. */
    override val theme: dev.hub.sdk.HubTheme get() = themeProvider()

    override val context: Context get() = appContext

    @Volatile
    private var _approvedPermissions: Set<HubPermission> =
        (extension.permissions.mapNotNull { HubPermission.fromId(it) }).toSet()

    override val approvedPermissions: Set<HubPermission> get() = _approvedPermissions

    /** Replaces the approved set in one step so revocation takes effect for live SDK calls. */
    fun updateApprovedPermissions(permissions: Set<HubPermission>) {
        _approvedPermissions = permissions.toSet()
        // Revocation must reach listeners that are already registered, not just new calls.
        sensorBridge.onPermissionsChanged()
    }

    private val sensorBridge = HubSensorsImpl(
        context = appContext,
        approvedProvider = { approvedPermissions },
        onStreamStarted = { recordUsage(HubPermission.SENSORS) },
    )

    /**
     * Notes one capability use. Only the permission id, a timestamp and whether this session was
     * on screen are written: never arguments, values or anything the plugin handled.
     */
    private fun recordUsage(permission: HubPermission, kind: String = "use") {
        val foreground = active
        val generation = usageLog.generation(extension.id)
        scope.launch {
            runCatching { usageLog.record(extension.id, permission.id, foreground, generation, kind) }
        }
    }

    override val sensors: HubSensors get() = sensorBridge

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** False while the session is paused or cached, so stale work cannot drive Hub's UI or root. */
    @Volatile
    private var active = true

    internal fun setActive(value: Boolean) {
        active = value
    }

    /** Pause and resume the plugin's sensor streams with the plugin itself. */
    internal fun pauseSensors() = sensorBridge.pause()

    internal fun resumeSensors() = sensorBridge.resume()

    override fun vibrate(durationMs: Long) {
        if (!active) return
        if (HubPermission.VIBRATE !in approvedPermissions) return
        val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator ?: return
        if (!vibrator.hasVibrator()) return
        runCatching {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs.coerceIn(1L, 1_000L), VibrationEffect.DEFAULT_AMPLITUDE))
            recordUsage(HubPermission.VIBRATE)
        }
    }

    override fun toast(message: String) {
        mainHandler.post {
            if (!active) return@post
            runCatching { Toast.makeText(appContext, message.take(300), Toast.LENGTH_SHORT).show() }
        }
    }

    override fun close() {
        mainHandler.post { if (active) onClose() }
    }

    /**
     * Stops everything this host owns once its plugin session is closed: pending callbacks are
     * dropped, sensor streams are released and background work (root results, usage writes) is
     * cancelled. Without this a destroyed session kept its callback and coroutine scope alive.
     */
    internal fun dispose() {
        active = false
        sensorBridge.pause()
        scope.cancel()
        mainHandler.removeCallbacksAndMessages(null)
    }

    override fun isPermissionGranted(permission: HubPermission): Boolean {
        if (permission !in approvedPermissions) return false
        if (permission.androidPermissions.isEmpty()) return true
        return permission.androidPermissions.all {
            ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    override fun requestPermission(permission: HubPermission, onResult: (Boolean) -> Unit) {
        // Every result, including the immediate refusals, lands on the main thread so a plugin
        // can touch its own UI state without caring where the answer came from.
        fun reply(granted: Boolean) {
            mainHandler.post {
                // Plugin code runs here: a throwing callback must not crash Hub's main thread.
                runCatching { onResult(granted) }.onFailure { onClose() }
            }
        }
        if (!active || permission !in approvedPermissions) {
            reply(false)
            return
        }
        if (isPermissionGranted(permission) || permission.androidPermissions.isEmpty()) {
            // This records the permission request; it does not prove the capability was used.
            if (permission.androidPermissions.isNotEmpty()) recordUsage(permission, "request")
            reply(true)
            return
        }
        permissions.request(permission.androidPermissions) { granted ->
            if (granted && permission.androidPermissions.isNotEmpty()) recordUsage(permission, "request")
            reply(granted)
        }
    }

    override val hasRoot: Boolean
        get() = active && HubPermission.ROOT in approvedPermissions && root.isAllowed()

    /**
     * The live reason root is not usable right now, or null when it is. Asked again by
     * [RootManager] when the command actually starts, so a queued command cannot run after a
     * revocation, a pause or a dispose.
     */
    private fun rootBlockedReason(): String? = when {
        !active -> "This extension is paused, so it cannot run commands as root."
        HubPermission.ROOT !in approvedPermissions ->
            "Superuser access was not approved for this extension."
        else -> null
    }

    private fun hasRootPermissionNow(): Boolean = HubPermission.ROOT in approvedPermissions

    /**
     * One protected reply path for every root result, refusals included. Plugin code runs in the
     * callback, so a throw is caught and closes the extension instead of crashing Hub's main
     * thread; successful results still arrive on the main thread.
     */
    private fun replyRoot(onResult: (RootResult) -> Unit, result: RootResult) {
        mainHandler.post {
            runCatching { onResult(result) }.onFailure { onClose() }
        }
    }

    @Deprecated("Blocking call. Use execAsRootAsync.")
    override fun execAsRoot(argv: List<String>, timeoutMs: Long): RootResult {
        rootBlockedReason()?.let { return RootResult(-1, "", it) }
        val result = runBlockingRoot {
            root.exec(
                extension.id,
                extension.name,
                argv,
                timeoutMs,
                hasRootPermission = ::hasRootPermissionNow,
                blockedReason = ::rootBlockedReason,
            )
        }
        if (result.exitCode == 0) recordUsage(HubPermission.ROOT)
        return result
    }

    override fun execAsRootAsync(
        argv: List<String>,
        timeoutMs: Long,
        onResult: (RootResult) -> Unit,
    ) {
        rootBlockedReason()?.let {
            replyRoot(onResult, RootResult(-1, "", it))
            return
        }
        scope.launch {
            val result = runCatching {
                root.exec(
                    extension.id,
                    extension.name,
                    argv,
                    timeoutMs,
                    hasRootPermission = ::hasRootPermissionNow,
                    blockedReason = ::rootBlockedReason,
                )
            }.getOrElse { RootResult(-1, "", "Could not run as root: ${it.message ?: it::class.java.simpleName}") }
            if (result.exitCode == 0) recordUsage(HubPermission.ROOT)
            replyRoot(onResult, result)
        }
    }

    private fun runBlockingRoot(block: suspend () -> RootResult): RootResult =
        kotlinx.coroutines.runBlocking { block() }
}
