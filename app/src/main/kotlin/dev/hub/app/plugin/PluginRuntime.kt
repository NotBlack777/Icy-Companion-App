package dev.hub.app.plugin

import android.content.Context
import dev.hub.app.data.InstalledExtension
import dev.hub.app.root.RootManager
import dev.hub.sdk.HubExtension
import dev.hub.sdk.HubPermission
import dalvik.system.DexClassLoader

/**
 * Loads plugin APKs. The parent class loader is Hub's own, which is what lets a plugin compiled
 * with `compileOnly` Compose and Kotlin use the copies already in the Hub process.
 */
class PluginRuntime(
    private val context: Context,
    private val storage: ExtensionStorage,
    private val permissions: PermissionRequestHost,
    private val root: RootManager,
) {

    sealed interface OpenResult {
        data class Ready(val session: PluginSession) : OpenResult
        data class Failed(val message: String) : OpenResult
    }

    fun open(extension: InstalledExtension, onClose: () -> Unit): OpenResult {
        if (!extension.enabled) {
            return OpenResult.Failed("${extension.name} is disabled because it crashed while launching. Re-enable it from its info sheet if you want to try again.")
        }

        val apk = storage.apkFile(extension.id)
        if (!apk.isFile || apk.length() == 0L) {
            return OpenResult.Failed("The plugin files for ${extension.name} are missing. Uninstall it and install it again.")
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
            return OpenResult.Failed("Hub could not open ${extension.name}'s code: ${describe(t)}")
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
            return OpenResult.Failed("${extension.name} failed to start: ${describe(t)}")
        }

        val hubContext = HubContextImpl(
            appContext = context.applicationContext,
            extension = extension,
            permissions = permissions,
            root = root,
            filesDir = storage.pluginDataDir(extension.id),
            cacheDir = storage.pluginCacheDir(extension.id),
            onClose = onClose,
        )

        val session = PluginSession(extension, instance, hubContext)
        val started = session.start()
        if (started.isFailure) {
            session.dispose()
            return OpenResult.Failed("${extension.name} crashed while starting: ${describe(started.exceptionOrNull())}")
        }
        return OpenResult.Ready(session)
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

    fun start(): Result<Unit> = runCatching { instance.onCreate(hubContext) }

    /** Resumes the plugin and lets it open sensors again. Repeated resumes are ignored. */
    fun resume(): Result<Unit> {
        // A closed session must never be woken up: onResume after onDestroy would leak its work.
        if (disposed) return Result.success(Unit)
        hubContext.resumeSensors()
        if (everResumed && !paused) return Result.success(Unit)
        paused = false
        everResumed = true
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
        if (!everResumed) return Result.success(Unit)
        return runCatching { instance.onPause() }
    }

    /**
     * Closes the plugin for good: pause first (the documented close order), then destroy. A
     * session taken straight from the screen would otherwise never see onPause.
     */
    fun destroy(): Result<Unit> {
        if (disposed) return Result.success(Unit)
        pause()
        disposed = true
        return runCatching { instance.onDestroy() }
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
