package dev.hub.app

import android.app.ActivityManager
import android.app.Application
import android.os.SystemClock
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dev.hub.app.data.CacheLimits
import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.ExtensionRepository
import dev.hub.app.data.HubSettings
import dev.hub.app.data.PermissionUsageLog
import dev.hub.app.data.SecureTokenStore
import dev.hub.app.data.SettingsRepository
import dev.hub.app.data.hubDataStore
import dev.hub.app.github.GitHubClient
import dev.hub.app.install.AppUpdateChecker
import dev.hub.app.install.AppUpdateInstaller
import dev.hub.app.install.AppUpdateNotifier
import dev.hub.app.install.AutoUpdater
import dev.hub.app.install.BundledExtensionInstaller
import dev.hub.app.install.ExtensionInstaller
import dev.hub.app.install.ExtensionRollback
import dev.hub.app.plugin.CrashDetails
import dev.hub.app.plugin.ExtensionCache
import dev.hub.app.plugin.ExtensionStorage
import dev.hub.app.plugin.PermissionBridge
import dev.hub.app.plugin.PluginRuntime
import dev.hub.app.plugin.PluginSessionMarker
import dev.hub.app.rust.RustBridge
import dev.hub.app.rust.RustCrashReset
import dev.hub.app.root.RootAuditLog
import dev.hub.app.root.RootManager
import dev.hub.app.store.StoreRepository
import dev.hub.app.store.StoreTrustLoader
import dev.hub.app.store.ThemePackRepository
import dev.hub.sdk.HubPermission
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/**
 * Manual dependency container. Small enough that a DI framework would be noise.
 */
class AppContainer(app: Application) {

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val dataStore = app.hubDataStore

    private fun availableRamBytes(context: Context): Long = runCatching {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return@runCatching 0L
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        info.availMem
    }.getOrDefault(0L)

    private fun cacheLimitBytes(): Long {
        val current = currentSettings
        val mb = if (current.cacheAuto) autoCacheLimitMb else current.cacheLimitMb
        return CacheLimits.bytes(mb)
    }

    val settings = SettingsRepository(dataStore, SecureTokenStore(app), json)
    val registry = ExtensionRepository(dataStore, json)
    val storage = ExtensionStorage(app)
    private val github = GitHubClient { settings.githubToken() }
    val permissions = PermissionBridge()
    val rootAudit = RootAuditLog(dataStore, json)
    val usageLog = PermissionUsageLog(dataStore, json)

    @Volatile
    var currentSettings: HubSettings = HubSettings()
        private set

    @Volatile
    var rustModeResetPending: Boolean = false

    /**
     * The automatic cache limit is read once: the device's free memory moves constantly and a
     * limit that jumps around would evict extensions for no visible reason.
     */
    val autoCacheLimitMb: Int = CacheLimits.autoLimitMb(availableRamBytes(app))

    val root = RootManager(app, { currentSettings }, rootAudit)
    val installer = ExtensionInstaller(app, registry, github, storage, settings, json)
    val rollback = ExtensionRollback(registry, storage, json)
    val store = StoreRepository(github, settings, json, File(app.filesDir, "store-cache.json"))
    val storeTrust = StoreTrustLoader(github, json)
    val themePacks = ThemePackRepository(github)
    val runtime = PluginRuntime(app, storage, permissions, root, json, usageLog) {
        val nightMask = app.resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK
        dev.hub.app.theme.hubThemeFor(
            currentSettings,
            nightMask == android.content.res.Configuration.UI_MODE_NIGHT_YES,
        )
    }
    val cache = ExtensionCache(runtime) { cacheLimitBytes() }
    val sessionMarker = PluginSessionMarker(File(storage.root, ".session"))
    val rustCrashMarker = PluginSessionMarker(File(storage.root, ".rust-crash"))
    init { RustBridge.crashMarker = rustCrashMarker }
    val bundled = BundledExtensionInstaller(app, settings, installer, registry, json)
    val autoUpdater = AutoUpdater(settings, installer, registry) { id -> installedManifest(id) }
    val appUpdates = AppUpdateChecker(github)
    val updateNotifier = AppUpdateNotifier(app)
    val appUpdateInstaller = AppUpdateInstaller(app, github)

    private val appContext = app.applicationContext

    /** The manifest of the installed release, or null when its file is missing or unreadable. */
    fun installedManifest(id: String): ExtensionManifest? = runCatching {
        json.decodeFromString(ExtensionManifest.serializer(), storage.manifestFile(id).readText())
    }.getOrNull()

    /** Whether Android itself currently allows [permission]; empty permission lists count as yes. */
    fun androidPermissionGranted(permission: HubPermission): Boolean =
        permission.androidPermissions.all {
            ContextCompat.checkSelfPermission(appContext, it) == PackageManager.PERMISSION_GRANTED
        }

    private val _startupComplete = MutableStateFlow(false)
    /** True once Hub's startup work (crash-strike check, bundled samples, root probe) is done. */
    val startupComplete: StateFlow<Boolean> = _startupComplete.asStateFlow()

    private val startupStartedAt = SystemClock.elapsedRealtime()
    private val _startupDurationMs = MutableStateFlow<Long?>(null)
    /** Elapsed milliseconds from container creation to startup completion. */
    val startupDurationMs: StateFlow<Long?> = _startupDurationMs.asStateFlow()

    fun markStartupComplete() {
        if (_startupDurationMs.value == null) {
            _startupDurationMs.value = SystemClock.elapsedRealtime() - startupStartedAt
        }
        _startupComplete.value = true
    }

    init {
        scope.launch {
            settings.settings.collect { currentSettings = it }
        }
    }

    fun start() {
        scope.launch {
            // Migrate any legacy plaintext GitHub token to encrypted storage first.
            runCatching { settings.migrateGithubToken() }
            // If the last launch died inside a Rust call, turn Rust mode off.
            val reset = runCatching {
                RustCrashReset.resetIfNeeded(rustCrashMarker) { settings.setRustMode(false) }
            }.getOrDefault(false)
            if (reset) rustModeResetPending = true
            // A marker left behind means the previous launch died inside a plugin.
            sessionMarker.pending()?.let { crashedId ->
                val known = registry.get(crashedId)
                registry.recordLaunchCrash(
                    crashedId,
                    CrashDetails.processDeath(known?.version.orEmpty()),
                )
                sessionMarker.clear()
            }
            runCatching { bundled.ensureInstalled() }
            markStartupComplete()
        }
    }
}
