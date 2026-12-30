package dev.hub.sdk

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File

/**
 * Everything a plugin is allowed to touch from the host.
 *
 * Hub creates one of these per plugin session and hands it to [HubExtension.onCreate].
 * It is deliberately narrow: plugins never receive Hub's Activity, its repositories or its
 * navigation state, so a badly written plugin cannot reach past what the user approved.
 */
interface HubContext {

    /** The application context. Use it for system services, never to start activities of Hub. */
    val context: Context

    /** Sensor access, the only sensor API a plugin needs. */
    val sensors: HubSensors

    /**
     * The active Hub theme (colors, shapes, type, spacing, motion). Extensions may read this to
     * match Hub's look; it is optional and older hosts return [HubTheme.Default].
     */
    val theme: HubTheme get() = HubTheme.Default

    /** Private storage for this plugin: `<filesDir>/extensions/<id>/`. Survives restarts. */
    val filesDir: File

    /** Private cache for this plugin. Hub may clear it at any time (Settings → Clear cache). */
    val cacheDir: File

    /** The permissions the user approved for this plugin at install time. Never anything else. */
    val approvedPermissions: Set<HubPermission>

    /** Short haptic pulse. Honours the device's vibration setting. */
    fun vibrate(durationMs: Long = 40)

    /** Show a short message over the plugin. */
    fun toast(message: String)

    /** Close the plugin and return to Hub's home screen. */
    fun close()

    /** True when the approved permission is also granted by the OS right now. */
    fun isPermissionGranted(permission: HubPermission): Boolean

    /**
     * Ask the OS for a permission the user already approved at install time.
     * [onResult] is always called, on the main thread. Returns `false` immediately, without
     * showing a dialog, for any permission that is not in [approvedPermissions].
     */
    fun requestPermission(permission: HubPermission, onResult: (Boolean) -> Unit)

    /**
     * True when this plugin declared [HubPermission.ROOT], the user approved it, root is available
     * on the device and the global "Allow extensions to use root" switch is on.
     *
     * Root is never assumed: query it, and degrade gracefully when it is false.
     */
    val hasRoot: Boolean

    /**
     * Run a command as the superuser.
     *
     * [argv] is exec-style: each element is one argument and Hub quotes it, so no element is ever
     * interpreted by the shell. The first element is the program, e.g. `listOf("id")` or
     * `listOf("cat", "/sys/class/thermal/thermal_zone0/temp")`.
     *
     * Returns a failure result when the plugin did not get root approval, root is disabled in
     * Hub's settings, or the command times out. Never throws.
     *
     * @deprecated This blocks the calling thread. Use [execAsRootAsync] instead so the UI
     * cannot freeze. Kept for binary compatibility with plugins compiled against older SDKs.
     */
    @Deprecated("Blocking call. Use execAsRootAsync for a non-blocking call.", ReplaceWith("execAsRootAsync(argv, timeoutMs) { }"))
    fun execAsRoot(argv: List<String>, timeoutMs: Long = 10_000L): RootResult

    /**
     * Non-blocking version of [execAsRoot]. Runs the command off the calling thread and delivers
     * the result to [onResult] on the main thread. Never blocks; safe to call from the UI thread.
     *
     * The default implementation delegates to the blocking [execAsRoot] for compatibility with
     * hosts that predate this method; Hub overrides it with a truly asynchronous implementation.
     */
    fun execAsRootAsync(
        argv: List<String>,
        timeoutMs: Long = 10_000L,
        onResult: (RootResult) -> Unit,
    ) {
        Thread {
            val result = execAsRoot(argv, timeoutMs)
            Handler(Looper.getMainLooper()).post { onResult(result) }
        }.start()
    }
}