package dev.hub.app.plugin

import android.content.Context
import dev.hub.app.data.CrashInfo
import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.PermissionUsageLog
import dev.hub.app.root.RootManager
import dev.hub.sdk.HubExtension
import dev.hub.sdk.HubPermission
import dalvik.system.DexClassLoader
import kotlin.concurrent.withLock
import kotlinx.serialization.json.Json

/**
 * Loads plugin APKs. The parent class loader is Hub's own, which is what lets a plugin compiled
 * with `compileOnly` Compose and Kotlin use the copies already in the Hub process.
 */
class PluginRuntime(
    private val context: Context,
    private val storage: ExtensionStorage,
    private val permissions: PermissionRequestHost,
    private val root: RootManager,
    private val json: Json,
    private val usageLog: PermissionUsageLog,
    private val themeProvider: () -> dev.hub.sdk.HubTheme = { dev.hub.sdk.HubTheme.Default },
) {

    sealed interface OpenResult {
        data class Ready(val session: PluginSession) : OpenResult
        data class Failed(
            val message: String,
            val countsAsCrash: Boolean = false,
            /** Redacted, bounded failure record for the details dialog. */
            val crash: CrashInfo? = null,
        ) : OpenResult
    }

    fun open(extension: InstalledExtension, onClose: () -> Unit): OpenResult =
        storage.installLock(extension.id).withLock { openLocked(extension, onClose) }

    private fun openLocked(extension: InstalledExtension, onClose: () -> Unit): OpenResult {
        if (!extension.enabled) {
            return OpenResult.Failed("${extension.name} is disabled because it crashed while launching. Re-enable it from its info sheet if you want to try again.")
        }

        installedManifestProblem(extension)?.let { return OpenResult.Failed(it, false) }

        val apk = storage.apkFile(extension.id)
        if (!apk.isFile || apk.length() == 0L) {
            return OpenResult.Failed("The plugin files for ${extension.name} are missing. Uninstall it and install it again.", false)
        }
        storage.markReadOnly(apk)

        val loader = try {
            // The APK path is handed over as-is: DexClassLoader reads every classes*.dex in it, so
            // multi-dex plugins load the same way single-dex ones do.
            DexClassLoader(
                apk.absolutePath,
                storage.codeCacheFor(extension.id).absolutePath,
                null,
                HubExtension::class.java.classLoader,
            )
        } catch (t: Throwable) {
            return OpenResult.Failed(
                "Hub could not open ${extension.name}'s code: ${describe(t)}",
                countsAsCrash = true,
                crash = CrashDetails.capture(t, extension.version),
            )
        }

        val instance = try {
            val type = Class.forName(extension.entryClass, true, loader)
            if (!HubExtension::class.java.isAssignableFrom(type)) {
                return OpenResult.Failed("${extension.name}'s entry class does not implement HubExtension. Reinstall it from the publisher's latest release.")
            }
            val constructor = type.getDeclaredConstructor()
            constructor.isAccessible = true
            constructor.newInstance() as HubExtension
        } catch (t: Throwable) {
            return OpenResult.Failed(
                "${extension.name} failed to start: ${describe(t)}",
                countsAsCrash = true,
                crash = CrashDetails.capture(t, extension.version),
            )
        }

        val hubContext = HubContextImpl(
            appContext = context.applicationContext,
            extension = extension,
            permissions = permissions,
            root = root,
            filesDir = storage.pluginDataDir(extension.id),
            cacheDir = storage.pluginCacheDir(extension.id),
            usageLog = usageLog,
            onClose = onClose,
            themeProvider = themeProvider,
        )

        val session = PluginSession(extension, instance, hubContext)
        val started = session.start()
        if (started.isFailure) {
            session.dispose()
            return OpenResult.Failed(
                "${extension.name} crashed while starting: ${describe(started.exceptionOrNull())}",
                countsAsCrash = true,
                crash = CrashDetails.capture(started.exceptionOrNull(), extension.version),
            )
        }
        return OpenResult.Ready(session)
    }

    /**
     * The files on disk must still be the release the registry approved. This closes the window
     * during an update where the registry already names the new version but the old (or a refused)
     * APK is still at the live path, and it also fails closed after an interrupted install.
     */
    private fun installedManifestProblem(extension: InstalledExtension): String? {
        val file = storage.manifestFile(extension.id)
        if (!file.isFile) {
            return "The plugin files for ${extension.name} are incomplete. Uninstall it and install it again."
        }
        val manifest = try {
            json.decodeFromString(ExtensionManifest.serializer(), file.readText())
        } catch (_: Exception) {
            return "Hub could not read ${extension.name}'s manifest. Uninstall it and install it again."
        }
        val approved = extension.permissions
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        // A revoked permission is removed from `approved` but still requested by the manifest,
        // so the installed files remain valid when the approved set is a subset of the requested
        // ones rather than an exact match.
        val requested = manifest.permissionIds
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()
        val matches = manifest.id == extension.id &&
            manifest.version == extension.version &&
            manifest.entryClass == extension.entryClass &&
            approved.all { it in requested }
        if (matches) return null
        return "${extension.name} is being updated, or its files no longer match what Hub approved. " +
            "Wait a moment and open it again, or reinstall it."
    }

    companion object {
        fun describe(error: Throwable?): String {
            if (error == null) return "unknown error"
            val name = error::class.java.simpleName
            val message = error.message?.take(200)
            return if (message.isNullOrBlank()) name else "$name: $message"
        }
    }
}

/** One live plugin: lifecycle calls wrapped so a plugin can never take Hub down with it. */
class PluginSession(
    val extension: InstalledExtension,
    val instance: HubExtension,
    val hubContext: HubContextImpl,
) : CacheableSession {

    private var disposed = false
    private var paused = false
    private var everResumed = false

    /** How much memory this session is estimated to hold, filled in by [ExtensionCache]. */
    var approxBytes: Long = 0L

    override val extensionId: String get() = extension.id

    fun start(): Result<Unit> {
        hubContext.setActive(true)
        return runCatching { instance.onCreate(hubContext) }
    }

    /** Resumes the plugin and lets it open sensors again. Repeated resumes are ignored. */
    fun resume(): Result<Unit> {
        // A closed session must never be woken up: onResume after onDestroy would leak its work.
        if (disposed) return Result.success(Unit)
        hubContext.resumeSensors()
        if (everResumed && !paused) return Result.success(Unit)
        paused = false
        everResumed = true
        hubContext.setActive(true)
        return runCatching { instance.onResume() }
    }

    /**
     * Pauses the plugin and releases its sensors. Repeated pauses are ignored, so leaving the
     * screen and parking in the cache cannot call a plugin's onPause twice.
     */
    fun pause(): Result<Unit> {
        if (disposed) return Result.success(Unit)
        // Sensors are released before the plugin hears about the pause: even a plugin that does
        // not implement onPause stops draining the battery.
        hubContext.pauseSensors()
        if (paused) return Result.success(Unit)
        paused = true
        val result = if (!everResumed) Result.success(Unit) else runCatching { instance.onPause() }
        // After onPause returns, a cached or backgrounded session must no longer drive Hub.
        hubContext.setActive(false)
        return result
    }

    /**
     * Closes the plugin for good: pause first (the documented close order), then destroy. A
     * session taken straight from the screen would otherwise never see onPause.
     */
    fun destroy(): Result<Unit> {
        if (disposed) return Result.success(Unit)
        pause()
        disposed = true
        val result = runCatching { instance.onDestroy() }
        // Release the host's handler, sensor streams and coroutine scope even when onDestroy throws.
        hubContext.dispose()
        return result
    }

    override fun onCached() {
        pause()
    }

    override fun onRestored() {
        resume()
    }

    override fun dispose() {
        destroy()
    }

    /** The set of permissions this session was approved for, for display. */
    val approvedPermissions: Set<HubPermission> get() = hubContext.approvedPermissions
}
