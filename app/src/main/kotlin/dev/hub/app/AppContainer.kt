package dev.hub.app

import android.app.Application
import dev.hub.app.data.ExtensionRepository
import dev.hub.app.data.HubSettings
import dev.hub.app.data.SettingsRepository
import dev.hub.app.data.hubDataStore
import dev.hub.app.github.GitHubClient
import dev.hub.app.install.AutoUpdater
import dev.hub.app.install.BundledExtensionInstaller
import dev.hub.app.install.ExtensionInstaller
import dev.hub.app.plugin.ExtensionStorage
import dev.hub.app.plugin.PermissionBridge
import dev.hub.app.plugin.PluginRuntime
import dev.hub.app.plugin.PluginSessionMarker
import dev.hub.app.root.RootAuditLog
import dev.hub.app.root.RootManager
import dev.hub.app.store.StoreRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

    val settings = SettingsRepository(dataStore)
    val registry = ExtensionRepository(dataStore, json)
    val storage = ExtensionStorage(app)
    private val github = GitHubClient { settings.githubToken() }
    val permissions = PermissionBridge()
    val rootAudit = RootAuditLog(dataStore, json)

    @Volatile
    var currentSettings: HubSettings = HubSettings()
        private set

    val root = RootManager(app, { currentSettings }, rootAudit)
    val installer = ExtensionInstaller(app, registry, github, storage, settings, json)
    val store = StoreRepository(github, settings, json)
    val runtime = PluginRuntime(app, storage, permissions, root)
    val sessionMarker = PluginSessionMarker(File(storage.root, ".session"))
    val bundled = BundledExtensionInstaller(app, settings, installer, registry, json)
    val autoUpdater = AutoUpdater(settings, installer, registry)

    init {
        scope.launch {
            settings.settings.collect { currentSettings = it }
        }
    }

    fun start() {
        scope.launch {
            // A marker left behind means the previous launch died inside a plugin.
            sessionMarker.pending()?.let { crashedId ->
                registry.recordLaunchCrash(crashedId)
                sessionMarker.clear()
            }
            runCatching { bundled.ensureInstalled() }
            // Never touch su unless the user has turned superuser access on: probing can make a
            // root manager show a prompt, and Hub has no reason to ask while the switch is off.
            val current = settings.current()
            if (current.allowRoot && !current.safeMode) runCatching { root.detect() }
        }
    }
}
