package dev.hub.app.ui

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.hub.app.AppContainer
import dev.hub.app.BuildConfig
import dev.hub.app.data.BackupCodec
import dev.hub.app.data.BackupCrypto
import dev.hub.app.data.CacheBehavior
import dev.hub.app.data.CrashInfo
import dev.hub.app.data.CacheLimits
import dev.hub.app.data.HubPalette
import dev.hub.app.data.HubSettings
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.ShareLinks
import dev.hub.app.data.PermissionUsageEvent
import dev.hub.app.data.panicMessage
import dev.hub.app.data.StoreEntry
import dev.hub.app.data.StoreIndex
import dev.hub.app.data.StorageUsage
import dev.hub.app.data.StoreInstallMatch
import dev.hub.app.data.ThemeMode
import dev.hub.app.theme.ThemePack
import dev.hub.app.theme.ThemePackInvalid
import dev.hub.app.theme.ThemePacks
import dev.hub.app.data.compareVersions
import dev.hub.app.github.HubException
import dev.hub.app.github.RepoRef
import dev.hub.app.install.AppUpdateState
import dev.hub.app.install.PendingInstall
import dev.hub.app.install.downloadFailureMessage
import dev.hub.app.install.hubDownloadFailureMessage
import dev.hub.app.install.shouldCheckForAppUpdate
import dev.hub.app.install.updateAllMessage
import dev.hub.app.plugin.CacheSnapshot
import dev.hub.app.plugin.PluginSession
import dev.hub.sdk.HubPermission
import dev.hub.app.root.RootAuditEntry
import dev.hub.app.root.RootCheck
import dev.hub.app.root.RootManagerApp
import dev.hub.app.root.RootState
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstallState(
    val phase: Phase = Phase.IDLE,
    val pending: PendingInstall? = null,
    val error: String? = null,
    val installed: InstalledExtension? = null,
) {
    enum class Phase { IDLE, LOADING, PREVIEW, INSTALLING, DONE, ERROR }

    val busy: Boolean get() = phase == Phase.LOADING || phase == Phase.INSTALLING
}

data class StoreState(
    val loading: Boolean = false,
    val index: StoreIndex? = null,
    val error: String? = null,
    /** Release facts per repository (`owner/repo`), filled in after the index loads. */
    val trust: Map<String, dev.hub.app.store.StoreTrust> = emptyMap(),
    /** True when the list shown is the last saved copy because the network failed. */
    val fromCache: Boolean = false,
    val trustLoading: Set<String> = emptySet(),
    /** Parsed theme packs per theme URL, so theme cards can show their colors and version. */
    val themes: Map<String, ThemePack> = emptyMap(),
    val themeErrors: Map<String, String> = emptyMap(),
    /** The theme URL whose Install button is working, if any. */
    val themeBusy: String? = null,
)

/**
 * What the permission page needs about one extension: the permissions its installed manifest asks
 * for (which is the only set the user can grant) and which of those Android itself already allows.
 */
/** Progress of the optional in-app update download, shown on the Updater page. */
data class AppDownloadState(
    val downloading: Boolean = false,
    val downloaded: Long = 0L,
    val total: Long = 0L,
    val ready: Boolean = false,
    val error: String? = null,
)

data class PermissionEditorState(
    val extensionId: String,
    val loading: Boolean = true,
    val requested: List<HubPermission> = emptyList(),
    val androidGranted: Set<HubPermission> = emptySet(),
    val error: String? = null,
    /** Bounded capability-use history, newest last. */
    val usage: List<PermissionUsageEvent> = emptyList(),
)

/**
 * One view model for the whole host UI. Install work is sequential by design: two plugins
 * downloading at once would only make the progress harder to understand.
 */
class HubViewModel(private val container: AppContainer) : ViewModel() {

    val extensions: StateFlow<List<InstalledExtension>> = container.registry.extensions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<HubSettings> = container.settings.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HubSettings())

    val rootLog: StateFlow<List<RootAuditEntry>> = container.rootAudit.entries
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Cached extensions (paused, still loaded) with their approximate memory estimate. */
    val cacheSnapshot: StateFlow<CacheSnapshot> = container.cache.snapshot

    /** The limit "Auto" picked from this device's free memory, in megabytes. */
    val autoCacheLimitMb: Int = container.autoCacheLimitMb

    /** The extension waiting for an answer to "Keep it in cache?", if any. */
    var leavePrompt by mutableStateOf<InstalledExtension?>(null)
        private set

    // The paused session held aside while the dialog is up: it is neither drawn nor cached yet.
    private var pendingLeaveSession: PluginSession? = null

    var install by mutableStateOf(InstallState())
        private set

    var store by mutableStateOf(StoreState())
        private set

    // Bumped whenever the store state is reset, so a slow load for an old URL cannot land.
    private var storeRequest = 0

    private var autoUpdateStarted = false

    private var appUpdateCheckStarted = false

    /** Result of the last check for a newer Hub release, shown on the Updater page. */
    var appUpdate by mutableStateOf(AppUpdateState())
        private set

    /** Download progress for the update the Updater page offers to install. */
    var appDownload by mutableStateOf(AppDownloadState())
        private set

    // Download progress arrives on an IO thread; state is only ever written from the main thread.
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private var downloadJob: Job? = null
    private var downloadAttempt = 0L

    var message by mutableStateOf<String?>(null)
        private set

    init {
        if (container.rustModeResetPending) {
            message = "Rust mode was turned off after a native crash."
            container.rustModeResetPending = false
        }
    }

    var busyIds by mutableStateOf<Set<String>>(emptySet())
        private set

    /**
     * Hub's own root state. Passive at startup (it never pops a prompt), and refreshed only when
     * the user taps Check root — the old code skipped the check while the switch was off, so the
     * page said "not granted" without anything ever asking.
     */
    var rootCheck by mutableStateOf<RootCheck?>(null)
        private set

    /**
     * The root manager app Hub can see, if any, so Settings can name it and offer Open.
     * Loaded by package manager only, never by running su.
     */
    var rootManager by mutableStateOf<RootManagerApp?>(null)
        private set

    /** True while a Check root request is waiting for the superuser app's answer. */
    var rootChecking by mutableStateOf(false)
        private set

    private var rootCheckJob: Job? = null
    private var rootCheckStarted = false

    /** The extension whose permission page is open, or null. */
    var permissionEditor by mutableStateOf<PermissionEditorState?>(null)
        private set

    /** Ids of installed extensions with a kept-aside previous version, mapped to that version. */
    var previousVersions by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    var installedBytes by mutableStateOf(0L)
        private set

    // ---------------------------------------------------------------- install flow

    fun fetchPreview(input: String, updating: InstalledExtension? = null) {
        if (install.busy) return
        install = InstallState(phase = InstallState.Phase.LOADING)
        viewModelScope.launch {
            try {
                // A Hub share link is turned back into its repository first, so a pasted
                // `hub://extension/owner/repo` installs exactly like the plain repository.
                val repo = RepoRef.parse(ShareLinks.installInput(input)) ?: throw HubException(
                    "That is not a GitHub repository or Hub link.\n\nPaste a link such as " +
                        "https://github.com/owner/repo, hub://extension/owner/repo, or just owner/repo.",
                )
                val pending = container.installer.prepare(repo, updating)
                install = InstallState(phase = InstallState.Phase.PREVIEW, pending = pending)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HubException) {
                install = InstallState(phase = InstallState.Phase.ERROR, error = e.message)
            } catch (e: Exception) {
                install = InstallState(
                    phase = InstallState.Phase.ERROR,
                    error = "Could not read that release: ${e.message ?: e::class.java.simpleName}",
                )
            }
        }
    }

    /** Prepares a build picked on this device. The installer re-checks Developer mode itself. */
    fun prepareLocalInstall(apk: Uri, apkName: String?, manifest: Uri, manifestName: String?) {
        if (install.busy) return
        install = InstallState(phase = InstallState.Phase.LOADING)
        viewModelScope.launch {
            try {
                val pending = container.installer.prepareLocal(apk, apkName, manifest, manifestName)
                install = InstallState(phase = InstallState.Phase.PREVIEW, pending = pending)
            } catch (e: CancellationException) {
                throw e
            } catch (e: HubException) {
                install = InstallState(phase = InstallState.Phase.ERROR, error = e.message)
            } catch (e: Exception) {
                install = InstallState(
                    phase = InstallState.Phase.ERROR,
                    error = "Could not read that file: ${e.message ?: e::class.java.simpleName}",
                )
            }
        }
    }

    fun confirmInstall() {
        // The Crossfade keeps the preview card tappable while it fades out; without this guard a
        // second tap would start a second install for the same pending APK.
        if (install.phase != InstallState.Phase.PREVIEW) return
        val pending = install.pending ?: return
        install = install.copy(phase = InstallState.Phase.INSTALLING, error = null)
        viewModelScope.launch {
            try {
                val record = container.installer.install(pending)
                // An update replaces the code on disk, so an old cached session must not stay.
                container.cache.drop(record.id)
                installedBytes = storageSize()
                install = InstallState(phase = InstallState.Phase.DONE, installed = record)
                message = if (pending.updating != null) {
                    "${record.name} updated to ${record.version}"
                } else {
                    "${record.name} installed"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HubException) {
                install = install.copy(phase = InstallState.Phase.ERROR, error = e.message)
            } catch (e: Exception) {
                install = install.copy(
                    phase = InstallState.Phase.ERROR,
                    error = "Install failed: ${e.message ?: e::class.java.simpleName}",
                )
            }
        }
    }

    fun dismissInstall() {
        if (install.busy) return
        install = InstallState()
    }

    // ---------------------------------------------------------------- extensions

    fun checkUpdate(extension: InstalledExtension) {
        val repoSlug = extension.repo
        if (repoSlug == null) {
            message = "${extension.name} ships with Hub, so there is nothing to update."
            return
        }
        if (extension.id in busyIds) return
        busyIds = busyIds + extension.id
        viewModelScope.launch {
            try {
                val repo = RepoRef.parse(repoSlug)
                    ?: throw HubException("The saved repository for ${extension.name} is invalid.")
                val version = container.installer.remoteVersion(repo)
                when {
                    version == null -> message = "${extension.name} publishes no manifest.json in its latest release."
                    compareVersions(version, extension.version) > 0 -> {
                        container.registry.setLatestVersion(extension.id, version)
                        fetchPreview(repo.slug, updating = extension)
                    }
                    else -> {
                        container.registry.setLatestVersion(extension.id, null)
                        message = "${extension.name} is up to date (${extension.version})."
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HubException) {
                message = e.message
            } catch (e: Exception) {
                message = "Update check failed: ${e.message ?: e::class.java.simpleName}"
            } finally {
                busyIds = busyIds - extension.id
            }
        }
    }

    fun uninstall(extension: InstalledExtension) {
        viewModelScope.launch {
            container.cache.drop(extension.id)
            withContext(Dispatchers.IO) {
                container.storage.withTransaction(extension.id) {
                    container.registry.remove(extension.id)
                    container.storage.delete(extension.id)
                    container.usageLog.clear(extension.id)
                }
            }
            installedBytes = storageSize()
            message = "${extension.name} uninstalled"
        }
    }

    /** Reads which extensions currently have a rollback available. Runs on the install tree. */
    fun refreshPreviousVersions() {
        viewModelScope.launch {
            val known = withContext(Dispatchers.IO) {
                extensions.value.mapNotNull { extension ->
                    container.rollback.previousVersion(extension)?.let { extension.id to it }
                }.toMap()
            }
            previousVersions = known
        }
    }

    /**
     * Restores the version kept aside by the last update, keeping the extension's data.
     * [confirmedVersion] is the version the user confirmed in the UI; if the kept manifest's
     * version does not match, the rollback is refused so a stale confirmation cannot roll back
     * to the wrong version.
     */
    fun rollback(extension: InstalledExtension, confirmedVersion: String? = null) {
        viewModelScope.launch {
            val result = if (confirmedVersion != null) {
                container.rollback.rollback(extension, confirmedVersion)
            } else {
                container.rollback.rollbackUnverified(extension)
            }
            when (result) {
                is dev.hub.app.install.ExtensionRollback.Result.Done -> {
                    // The code on disk changed, so a cached session must not survive.
                    container.cache.drop(extension.id)
                    message = "${extension.name} rolled back to ${result.version}"
                }
                is dev.hub.app.install.ExtensionRollback.Result.Refused -> message = result.message
            }
            refreshPreviousVersions()
        }
    }

    fun setExtensionAutoUpdate(extension: InstalledExtension, enabled: Boolean) {
        viewModelScope.launch {
            container.registry.setAutoUpdate(extension.id, enabled)
            message = if (enabled) {
                "${extension.name} will update automatically again."
            } else {
                "${extension.name} is pinned: Hub will not auto-update it."
            }
        }
    }

    /** Pins an extension to the top of Home, or removes it from the pinned group. */
    fun setPinned(extension: InstalledExtension, pinned: Boolean) {
        viewModelScope.launch {
            container.settings.setHomePinned(extension.id, pinned)
            message = if (pinned) {
                "${extension.name} pinned to the top"
            } else {
                "${extension.name} unpinned"
            }
        }
    }

    /** Saves the order the user dragged Home tiles into. */
    fun setHomeOrder(ids: List<String>) {
        viewModelScope.launch { container.settings.setHomeOrder(ids) }
    }

    fun setEnabled(extension: InstalledExtension, enabled: Boolean) {
        viewModelScope.launch {
            // A disabled extension must not keep a paused session in memory.
            if (!enabled) container.cache.drop(extension.id)
            container.registry.setEnabled(extension.id, enabled)
            message = if (enabled) "${extension.name} enabled" else "${extension.name} disabled"
        }
    }

    /** Revokes one previously granted permission for an extension, effective immediately. */
    fun revokePermission(extension: InstalledExtension, permissionId: String) {
        viewModelScope.launch {
            // Remove it from the record as saved now, not from the snapshot the dialog opened
            // with, so a second revoke cannot restore the first one.
            val newPermissions = container.registry.revokePermission(extension.id, permissionId)
            if (newPermissions == null) {
                message = "${extension.name} is no longer installed"
                return@launch
            }
            applyApproved(extension.id, newPermissions)
            if (permissionId == HubPermission.ROOT.id) container.settings.setRootConsent(extension.id, null)
            logActivity(extension.id, permissionId, "revoked")
            message = "Revoked $permissionId for ${extension.name}"
        }
    }

    /** Notes a grant, revoke or root answer in the extension's bounded activity history. */
    private fun logActivity(extensionId: String, capability: String, kind: String) {
        viewModelScope.launch {
            runCatching {
                container.usageLog.record(
                    extensionId,
                    capability,
                    foreground = false,
                    generation = container.usageLog.generation(extensionId),
                    kind = kind,
                )
            }
        }
    }

    /** Saves the first-use root answer for one extension and records it in its history. */
    fun setRootConsent(extensionId: String, allowed: Boolean) {
        launchSetting {
            container.settings.setRootConsent(extensionId, if (allowed) "allowed" else "denied")
            logActivity(extensionId, HubPermission.ROOT.id, if (allowed) "allowed" else "denied")
        }
    }

    // ---------------------------------------------------------------- permissions

    /** Loads the installed manifest so the permission page knows what can be granted. */
    private var permissionLoadRequest = 0

    fun openPermissions(extension: InstalledExtension) {
        // Invalidate any in-flight load for a different extension so a stale result cannot
        // overwrite the current editor.
        permissionLoadRequest++
        permissionEditor = PermissionEditorState(extensionId = extension.id)
        val requestId = permissionLoadRequest
        viewModelScope.launch {
            val requested = withContext(Dispatchers.IO) {
                container.installedManifest(extension.id)?.permissionIds
                    ?.mapNotNull { HubPermission.fromId(it) }
            }
            val usage = withContext(Dispatchers.IO) { container.usageLog.eventsFor(extension.id) }
            // Only publish if this request is still the current one.
            if (requestId != permissionLoadRequest) return@launch
            permissionEditor = PermissionEditorState(
                extensionId = extension.id,
                loading = false,
                requested = requested.orEmpty(),
                androidGranted = requested.orEmpty().filter { container.androidPermissionGranted(it) }.toSet(),
                usage = usage,
                error = if (requested == null) {
                    "Hub could not read this extension's manifest. Reinstall it to repair the install."
                } else {
                    null
                },
            )
        }
    }

    fun closePermissions() {
        permissionEditor = null
        // Invalidate the current load request so a late result cannot republish.
        permissionLoadRequest++
    }

    /** Forgets the capability history for one extension; permissions are unaffected. */
    fun clearPermissionUsage(extensionId: String) {
        viewModelScope.launch {
            container.usageLog.clear(extensionId)
            val editor = permissionEditor
            if (editor != null && editor.extensionId == extensionId) {
                permissionEditor = editor.copy(usage = emptyList())
            }
            message = "Permission history cleared"
        }
    }

    /**
     * Turns one permission on or off. Granting a permission that Android guards asks Android
     * first, and only saves the grant when it says yes; everything is effective immediately.
     */
    fun setPermission(extension: InstalledExtension, permission: HubPermission, granted: Boolean) {
        if (!granted) {
            revokePermission(extension, permission.id)
            return
        }
        if (container.androidPermissionGranted(permission)) {
            viewModelScope.launch { grant(extension, permission) }
            return
        }
        // The bridge answers on the main thread after the OS dialog, including after a rotation.
        container.permissions.request(permission.androidPermissions) { allowed ->
            viewModelScope.launch {
                refreshAndroidGrants()
                if (allowed) {
                    grant(extension, permission)
                } else {
                    message = "Android did not allow ${permission.title.lowercase()} for Hub, " +
                        "so ${extension.name} cannot use it."
                }
            }
        }
    }

    /**
     * Turns every non-root permission the manifest declares on, asking Android once for the OS
     * ones. ROOT is excluded: it always goes through the dedicated confirmation dialog on the
     * permission page, never through "Allow all".
     */
    fun allowAllPermissions(extension: InstalledExtension) {
        val requested = permissionEditor?.takeIf { it.extensionId == extension.id }?.requested.orEmpty()
            .filter { it != HubPermission.ROOT }
        if (requested.isEmpty()) return
        val missingAndroid = requested
            .filterNot { container.androidPermissionGranted(it) }
            .flatMap { it.androidPermissions }
            .distinct()
        if (missingAndroid.isEmpty()) {
            viewModelScope.launch { savePermissions(extension, requested) }
            return
        }
        container.permissions.request(missingAndroid) { _ ->
            viewModelScope.launch {
                refreshAndroidGrants()
                // Some OS permissions may still be refused; grant what is actually usable now.
                val grantable = requested.filter { container.androidPermissionGranted(it) }
                savePermissions(extension, grantable)
                val blocked = requested.size - grantable.size
                if (blocked > 0) message = "Android blocked $blocked permission(s) for ${extension.name}."
            }
        }
    }

    /** Turns every declared permission off at once. */
    fun denyAllPermissions(extension: InstalledExtension) {
        viewModelScope.launch {
            container.registry.setPermissions(extension.id, emptyList())
            applyApproved(extension.id, emptyList())
            container.settings.setRootConsent(extension.id, null)
            logActivity(extension.id, "all", "revoked")
            message = "All permissions turned off for ${extension.name}"
        }
    }

    private suspend fun grant(extension: InstalledExtension, permission: HubPermission) {
        val saved = container.registry.grantPermission(extension.id, permission.id)
        if (saved == null) {
            message = "${extension.name} is no longer installed"
            return
        }
        applyApproved(extension.id, saved)
        logActivity(extension.id, permission.id, "granted")
        message = "${permission.title} allowed for ${extension.name}"
    }

    private suspend fun savePermissions(extension: InstalledExtension, permissions: List<HubPermission>) {
        val ids = permissions.map { it.id }.distinct()
        if (ids.isEmpty()) {
            message = "No Android permission is left to allow for ${extension.name}."
            return
        }
        // Add to the existing saved grants instead of replacing them, so previously granted
        // permissions are kept even if Android denies a re-request for some of them.
        val saved = container.registry.addPermissions(extension.id, ids)
        if (saved == null) {
            message = "${extension.name} is no longer installed"
            return
        }
        applyApproved(extension.id, saved)
        ids.forEach { logActivity(extension.id, it, "granted") }
        message = "Allowed ${ids.size} permission(s) for ${extension.name}"
    }

    /** Pushes the saved set into a live session and retires any cached one with the old access. */
    private fun applyApproved(extensionId: String, saved: List<String>) {
        val approved = saved.mapNotNull { HubPermission.fromId(it) }.toSet()
        container.cache.active
            ?.takeIf { it.extensionId == extensionId }
            ?.hubContext
            ?.updateApprovedPermissions(approved)
        container.cache.dropCached(extensionId)
    }

    private fun refreshAndroidGrants() {
        val editor = permissionEditor ?: return
        permissionEditor = editor.copy(
            androidGranted = editor.requested.filter { container.androidPermissionGranted(it) }.toSet(),
        )
    }

    // ---------------------------------------------------------------- cache

    /**
     * Called when the user leaves an extension screen. Parks the paused session when the saved
     * choice says so, closes it when it says so, and shows the question otherwise.
     */
    fun requestLeave(record: InstalledExtension) {
        val active = container.cache.active ?: return
        when (container.currentSettings.cacheChoices[record.id] ?: CacheBehavior.ASK) {
            CacheBehavior.ALWAYS -> leaveExtension(record, keepInCache = true)
            CacheBehavior.NEVER -> leaveExtension(record, keepInCache = false)
            CacheBehavior.ASK -> {
                // Hold the session aside paused: the screen goes away, the dialog decides later.
                pendingLeaveSession = container.cache.detachActive()
                // The extension left the screen normally, so this is never a crash strike.
                clearCrashStrike(active.extensionId)
                leavePrompt = record
            }
        }
    }

    fun confirmLeave(keepInCache: Boolean, remember: Boolean) {
        val record = leavePrompt ?: return
        leavePrompt = null
        if (remember) {
            val behavior = CacheLimits.rememberedBehavior(keepInCache)
            viewModelScope.launch { runCatching { container.settings.setCacheChoice(record.id, behavior) } }
        }
        val session = pendingLeaveSession
        pendingLeaveSession = null
        if (session == null) {
            leaveExtension(record, keepInCache)
            return
        }
        if (keepInCache) parkSession(record, session) else container.cache.discard(session)
        clearCrashStrike(record.id)
    }

    /** Tapping outside the dialog counts as "Close": nothing is kept in memory. */
    fun dismissLeavePrompt() {
        confirmLeave(keepInCache = false, remember = false)
    }

    private fun leaveExtension(record: InstalledExtension, keepInCache: Boolean) {
        val session = container.cache.detachActive() ?: return
        if (keepInCache) parkSession(record, session) else container.cache.discard(session)
        clearCrashStrike(record.id)
    }

    private fun parkSession(record: InstalledExtension, session: PluginSession) {
        val parked = container.cache.park(record, session)
        message = when {
            !parked.cached -> "${record.name} was closed: it needs more memory than the cache limit."
            parked.evicted.isNotEmpty() ->
                "Closed ${parked.evicted.joinToString { it.name }} to free memory"
            else -> null
        }
    }

    /** A normal close or a cache must never count as a crash. */
    private fun clearCrashStrike(extensionId: String) {
        container.sessionMarker.clear()
        container.scope.launch { runCatching { container.registry.clearLaunchCrashes(extensionId) } }
    }

    fun removeFromCache(id: String, name: String) {
        val removed = container.cache.drop(id)
        message = if (removed) "$name removed from the cache" else "$name is not cached."
    }

    fun clearExtensionCache() {
        val count = container.cache.clear()
        message = if (count == 0) "Nothing is cached." else "Closed $count cached extension(s)"
    }

    fun setCacheAuto(enabled: Boolean) = launchSetting { container.settings.setCacheAuto(enabled) }

    fun setCacheLimit(mb: Int) = launchSetting { container.settings.setCacheLimitMb(mb) }

    fun setRefreshRate(mode: dev.hub.app.data.RefreshRateMode) =
        launchSetting { container.settings.setRefreshRate(mode) }

    fun setShowFps(enabled: Boolean) = launchSetting { container.settings.setShowFps(enabled) }
    fun setRustMode(enabled: Boolean) = launchSetting {
        container.settings.setRustMode(enabled)
        message = if (enabled) {
            if (dev.hub.app.rust.RustBridge.loaded) "Rust mode is on: the three hot paths use Rust."
            else "Rust mode is on, but the native library is not available; Kotlin is used."
        } else {
            "Rust mode is off: the three hot paths use Kotlin."
        }
    }

    /** Gives one extension its own refresh rate, or removes the override when [mode] is null. */
    fun setExtensionRefreshRate(extension: InstalledExtension, mode: dev.hub.app.data.RefreshRateMode?) =
        launchSetting {
            container.settings.setExtensionRefreshRate(extension.id, mode)
            message = if (mode == null) {
                "${extension.name} follows the global refresh rate again."
            } else {
                "Refresh rate saved for ${extension.name}"
            }
        }

    fun setCacheChoice(extensionId: String, behavior: CacheBehavior) = launchSetting {
        container.settings.setCacheChoice(extensionId, behavior)
    }

    /** Called when a plugin throws while launching or composing. Two strikes disable it. */
    fun onPluginFailure(extension: InstalledExtension, crash: CrashInfo? = null) {
        viewModelScope.launch {
            val updated = container.registry.recordLaunchCrash(extension.id, crash)
            message = if (updated != null && !updated.enabled) {
                "${extension.name} crashed twice and was disabled."
            } else {
                "${extension.name} crashed. It will be disabled if it crashes again."
            }
        }
    }

    // ---------------------------------------------------------------- store

    fun loadStore(force: Boolean = false) {
        if (store.loading) return
        if (!force && store.index != null) return
        store = store.copy(loading = true, error = null)
        val request = ++storeRequest
        viewModelScope.launch {
            try {
                val loaded = container.store.load()
                val index = loaded.index
                if (request == storeRequest) {
                    store = StoreState(loading = false, index = index, fromCache = loaded.fromCache)
                    loadStoreTrust(request, index)
                    loadStoreThemes(request, index)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HubException) {
                if (request == storeRequest) store = StoreState(loading = false, index = null, error = e.message)
            } catch (e: Exception) {
                if (request == storeRequest) {
                    store = StoreState(
                        loading = false,
                        index = null,
                        error = "Could not load the store: ${e.message ?: e::class.java.simpleName}",
                    )
                }
            }
        }
    }

    /**
     * Loads the signature/permission/date facts one repository at a time so the cards fill in as
     * each answer arrives, and a slow repository never holds the list back.
     */
    private fun loadStoreTrust(request: Int, index: StoreIndex) {
        val repos = index.extensions
            .map { it.repo.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        store = store.copy(trustLoading = repos.toSet())
        repos.forEach { repo ->
            viewModelScope.launch {
                val trust = runCatching { container.storeTrust.load(repo) }.getOrElse {
                    dev.hub.app.store.StoreTrust(
                        error = "Could not read the release: ${it.message ?: it::class.java.simpleName}",
                    )
                }
                // A refresh or a new store URL bumps the request, so a late answer cannot land.
                if (request != storeRequest) return@launch
                store = store.copy(
                    trust = store.trust + (repo to trust),
                    trustLoading = store.trustLoading - repo,
                )
            }
        }
    }

    /**
     * Reads and validates the theme JSON for each theme entry, one URL at a time, so a broken pack
     * is reported on its own card and the colors are available before anything is installed.
     */
    private fun loadStoreThemes(request: Int, index: StoreIndex) {
        val urls = index.extensions
            .filter { it.themeEntry }
            .map { it.url.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        urls.forEach { url ->
            viewModelScope.launch {
                val result = runCatching { container.themePacks.load(url) }
                if (request != storeRequest) return@launch
                val failure = result.exceptionOrNull()
                store = store.copy(
                    themes = result.getOrNull()?.let { store.themes + (url to it) } ?: store.themes,
                    themeErrors = if (failure != null) {
                        store.themeErrors + (url to (failure.message ?: "Could not read this theme."))
                    } else {
                        store.themeErrors
                    },
                )
            }
        }
    }

    /**
     * Store "Reinstall" passes the installed record so the install is treated as an update. The id
     * is optional in store.json, so an entry without one is matched by its repository; otherwise
     * the preview would refuse an already-installed extension with "uninstall it first".
     */
    fun installFromStore(entry: StoreEntry) =
        fetchPreview(entry.repo, updating = StoreInstallMatch.installedFor(entry, extensions.value))

    /** Downloads, validates and applies a Store theme. Themes are data, so there is no APK path. */
    fun installTheme(entry: StoreEntry) {
        if (store.themeBusy != null) return
        val url = entry.url.trim()
        if (url.isEmpty()) {
            message = "This theme entry has no link to download."
            return
        }
        store = store.copy(themeBusy = url)
        viewModelScope.launch {
            try {
                val pack = container.themePacks.load(url)
                container.settings.installThemePack(ThemePacks.id(pack.name, entry.id), pack)
                message = "${pack.name} is installed and applied."
            } catch (e: CancellationException) {
                throw e
            } catch (e: HubException) {
                message = e.message
            } catch (e: Exception) {
                message = "Could not install that theme: ${e.message ?: e::class.java.simpleName}"
            } finally {
                store = store.copy(themeBusy = null)
            }
        }
    }

    // ---------------------------------------------------------------- settings

    fun setTheme(mode: ThemeMode) = launchSetting { container.settings.setTheme(mode) }

    fun setPalette(palette: HubPalette) = launchSetting { container.settings.setPalette(palette) }

    /** Applies an installed pack; blank goes back to the built-in palette. */
    fun setThemePack(id: String) = launchSetting {
        container.settings.setActiveThemePack(id)
        message = if (id.isBlank()) "Back to your palette." else "Theme applied."
    }

    /** Clears the applied pack and resets palette and light/dark mode to their defaults. */
    fun resetTheme() = launchSetting {
        container.settings.setActiveThemePack("")
        container.settings.setPalette(HubPalette.AURORA)
        container.settings.setTheme(ThemeMode.SYSTEM)
        message = "Theme reset to default."
    }

    fun removeThemePack(id: String) = launchSetting {
        container.settings.removeThemePack(id)
        message = "Theme removed."
    }

    /** Validates the theme customizer draft and saves it as the applied "Custom" pack. */
    fun saveCustomTheme(draft: ThemePack) = launchSetting {
        val normalized = try {
            ThemePacks.validatePack(
                draft.copy(name = "Custom", author = "You", version = "1.0.0", format = 2),
            )
        } catch (e: ThemePackInvalid) {
            message = e.message ?: "That theme is not valid."
            return@launchSetting
        } catch (e: Exception) {
            message = "Could not save that theme: ${e.message ?: e::class.java.simpleName}"
            return@launchSetting
        }
        container.settings.installThemePack(ThemePacks.CUSTOM_ID, normalized)
        message = "Custom theme saved and applied."
    }

    fun setBackgroundEffects(enabled: Boolean) = launchSetting {
        container.settings.setBackgroundEffects(enabled)
    }

    /**
     * Runs the startup auto-update once per process. Settings decides whether it does anything,
     * so this is safe to call from every composition of the root screen.
     */
    fun startAutoUpdate() {
        if (autoUpdateStarted) return
        autoUpdateStarted = true
        viewModelScope.launch {
            val summary = runCatching { container.autoUpdater.run() }.getOrNull() ?: return@launch
            if (summary.silent) return@launch
            // The same rule as a manual update: replaced code must not leave a cached session.
            summary.updatedIds.forEach { container.cache.drop(it) }
            installedBytes = storageSize()
            message = when {
                summary.updated.isNotEmpty() && summary.needsReview.isNotEmpty() ->
                    "Updated ${summary.updated.joinToString()}; ${summary.needsReview.joinToString()} needs review"
                summary.updated.isNotEmpty() -> "Updated ${summary.updated.joinToString()}"
                // Review can be triggered by new permissions, a new publisher key or a signature
                // Hub could not verify; the badge and preview screen explain which.
                else -> "${summary.needsReview.joinToString()} has an update that needs review"
            }
        }
    }

    /** True while Home's "Update all" button is working through the list. */
    var updatingAll by mutableStateOf(false)
        private set

    /**
     * Home's "Update all" tap. Every update still goes through the installer's normal checks: a
     * release that is unsigned, signed by a new key or asks for new permissions is left with its
     * UPDATE badge for the review screen instead of being applied silently.
     */
    fun updateAllExtensions() {
        if (updatingAll) return
        updatingAll = true
        viewModelScope.launch {
            try {
                val summary = container.autoUpdater.updateAll()
                // Replaced code must never leave a cached session behind.
                summary.updatedIds.forEach { container.cache.drop(it) }
                installedBytes = storageSize()
                message = updateAllMessage(summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Update all failed: ${e.message ?: e::class.java.simpleName}"
            } finally {
                updatingAll = false
            }
        }
    }

    fun setAutoUpdate(enabled: Boolean) = launchSetting {
        container.settings.setAutoUpdate(enabled)
        message = if (enabled) "Hub will install safe extension updates on start." else "Auto-update is off."
    }

    // ---------------------------------------------------------------- app updates

    /**
     * Runs Hub's own update check once per process when the daily interval has passed. It only
     * looks at the latest GitHub release: Android still asks the user to approve the install.
     */
    fun startAppUpdateCheck() {
        if (appUpdateCheckStarted) return
        appUpdateCheckStarted = true
        viewModelScope.launch {
            // Read the store instead of the in-memory snapshot: at startup the collector may not
            // have emitted the user's saved choice yet, and the default is "on".
            if (!container.settings.current().appAutoCheck) return@launch
            val now = System.currentTimeMillis()
            if (!shouldCheckForAppUpdate(now, container.settings.lastAppUpdateCheck())) return@launch
            container.settings.setLastAppUpdateCheck(now)
            runAppUpdateCheck(announce = true)
        }
    }

    /** The Updater page's own button: always checks, ignoring the daily interval. */
    fun checkAppUpdate() {
        if (appUpdate.checking) return
        viewModelScope.launch {
            container.settings.setLastAppUpdateCheck(System.currentTimeMillis())
            runAppUpdateCheck(announce = false)
        }
    }

    private suspend fun runAppUpdateCheck(announce: Boolean) {
        if (appUpdate.checking) return
        appUpdate = appUpdate.copy(checking = true, error = null)
        try {
            val includeBeta = container.settings.current().appUpdateBeta
            val update = container.appUpdates.check(BuildConfig.VERSION_NAME, includeBeta = includeBeta)
            // Let the old attempt finish cleanup before another release can download.
            downloadJob?.cancelAndJoin()
            downloadAttempt++
            // A new answer invalidates any file downloaded for the previous one.
            appDownload = AppDownloadState()
            appUpdate = if (update != null) {
                AppUpdateState(available = update, lastChecked = System.currentTimeMillis())
            } else {
                AppUpdateState(upToDate = true, lastChecked = System.currentTimeMillis())
            }
            if (update != null && announce) {
                // With notifications off the check is still not silent: the snackbar says so when
                // Hub starts, so the switch only controls the system notification. One release is
                // announced at most once, however often the check runs.
                val current = container.settings.current()
                val alreadyAnnounced = current.appNotifiedVersion == update.version
                if (current.appUpdateNotifications) {
                    if (!alreadyAnnounced) {
                        // Only record the announcement if the notification can actually be posted.
                        // A blocked notification must not count as announced.
                        if (container.updateNotifier.notifyAndReportPost(update)) {
                            container.settings.setAppNotifiedVersion(update.version)
                        } else {
                            // The app setting is on but Android blocks notifications: use the
                            // snackbar so the user still sees the update is available.
                            message = "Hub ${update.version} is available."
                        }
                    }
                } else {
                    message = "Hub ${update.version} is available."
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: HubException) {
            appUpdate = AppUpdateState(error = e.message, lastChecked = System.currentTimeMillis())
        } catch (e: Exception) {
            appUpdate = AppUpdateState(
                error = "Could not check for updates: ${e.message ?: e::class.java.simpleName}",
                lastChecked = System.currentTimeMillis(),
            )
        }
    }

    /**
     * Downloads the update APK into the cache. Nothing is installed here: the user taps Install
     * afterwards and Android shows its own confirmation screen.
     */
    fun downloadAppUpdate() {
        val update = appUpdate.available ?: return
        if (downloadJob != null || appDownload.downloading) return
        if (update.apkUrl == null) {
            message = "That release has no .apk attached. Open the release page to download it."
            return
        }
        container.appUpdateInstaller.discardDownload(update)
        appDownload = AppDownloadState(downloading = true, total = update.apkBytes)
        val attempt = ++downloadAttempt
        downloadJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val file = container.appUpdateInstaller.download(update) { done, total ->
                    mainHandler.post {
                        // Ignore progress from an attempt whose release no longer matches the
                        // current appUpdate.available, since a new check invalidated the previous
                        // answer.
                        if (downloadJob != null && downloadAttempt == attempt && appUpdate.available?.version == update.version) {
                            appDownload = appDownload.copy(downloaded = done, total = total)
                        }
                    }
                }
                // Only update state if this attempt's release still matches the current one.
                if (downloadAttempt == attempt && appUpdate.available?.version == update.version) {
                    appDownload = appDownload.copy(downloaded = file.length())
                }
                // Nothing is offered for install until it is proven to be the published Hub APK.
                // Verification does I/O (SHA-256, APK parsing), so it runs on IO.
                withContext(Dispatchers.IO) {
                    container.appUpdateInstaller.verify(update, file)
                }
                if (downloadAttempt == attempt && appUpdate.available?.version == update.version) {
                    appDownload = AppDownloadState(
                        downloaded = file.length(),
                        total = file.length(),
                        ready = true,
                    )
                    message = "Hub ${update.version} downloaded and checked. Tap Install to finish."
                }
            } catch (e: CancellationException) {
                container.appUpdateInstaller.discardDownload(update)
                if (downloadAttempt == attempt && appUpdate.available?.version == update.version) {
                    appDownload = AppDownloadState(error = "Download cancelled.")
                }
                // Cancellation must keep propagating; the state above is only for the UI.
                throw e
            } catch (e: HubException) {
                if (downloadAttempt == attempt && appUpdate.available?.version == update.version) {
                    // The network layer wraps the real I/O failure (a full cache, a broken
                    // connection) in a HubException; name that cause instead of the wrapper.
                    // Hub's own HTTP and verification messages have no cause and stay as they are.
                    appDownload = AppDownloadState(error = hubDownloadFailureMessage(e))
                }
            } catch (e: Exception) {
                if (downloadAttempt == attempt && appUpdate.available?.version == update.version) {
                    appDownload = AppDownloadState(error = downloadFailureMessage(e))
                }
            } finally {
                if (downloadAttempt == attempt) {
                    downloadJob = null
                    downloadAttempt++
                }
            }
        }
        downloadJob?.start()
    }

    /** Stops a running download; the half-written file is deleted. */
    fun cancelAppDownload() {
        // Keep the attempt busy until its cancellation handler has removed its files.
        downloadJob?.cancel()
    }

    /**
     * Verifies the downloaded file again and opens Android's installer, or the "unknown apps"
     * page first. Hub never installs anything itself.
     */
    fun installAppUpdate() {
        // verify() suspends, so the whole handoff runs in the view model's own scope.
        viewModelScope.launch {
            val update = appUpdate.available ?: return@launch
            val file = container.appUpdateInstaller.downloadedFile(update)
            if (file == null) {
                appDownload = AppDownloadState(
                    error = "The update is no longer downloaded. Download it again.",
                )
                return@launch
            }
            try {
                // Verification does I/O (SHA-256, APK parsing), so it runs on IO.
                withContext(Dispatchers.IO) {
                    container.appUpdateInstaller.verify(update, file)
                }
            } catch (e: HubException) {
                appDownload = AppDownloadState(error = e.message)
                return@launch
            }
            container.appUpdateInstaller.install(file)?.let { message = it }
        }
    }

    fun setAppAutoCheck(enabled: Boolean) = launchSetting {
        container.settings.setAppAutoCheck(enabled)
        message = if (enabled) {
            "Hub will check for app updates at most once a day."
        } else {
            "Automatic app update checks are off."
        }
    }

    fun setAppUpdateNotifications(enabled: Boolean) = launchSetting {
        container.settings.setAppUpdateNotifications(enabled)
        message = if (enabled) {
            "Hub will notify you when an update is available."
        } else {
            "Update notifications are off."
        }
    }

    fun setAppUpdateBeta(enabled: Boolean) = launchSetting {
        container.settings.setAppUpdateBeta(enabled)
        message = if (enabled) {
            "Update checks now include beta and debug releases. Tap Check for updates to look now."
        } else {
            "Update checks only look at stable releases."
        }
    }

    fun setAppLock(scope: dev.hub.app.data.AppLockScope) = launchSetting {
        container.settings.setAppLock(scope)
        message = when (scope) {
            dev.hub.app.data.AppLockScope.OFF -> "Hub no longer asks for your lock."
            dev.hub.app.data.AppLockScope.APP -> "Hub asks for your phone's lock when it opens."
            dev.hub.app.data.AppLockScope.ROOT_EXTENSIONS ->
                "Hub asks for your phone's lock before opening a root extension."
        }
    }

    /** How long Hub waits after leaving before it asks for the lock again. */
    fun setAppLockTimeout(timeout: dev.hub.app.data.LockTimeout) = launchSetting {
        container.settings.setAppLockTimeout(timeout)
        message = if (timeout == dev.hub.app.data.LockTimeout.NEVER) {
            "Hub will ask for your lock only when it restarts."
        } else {
            "Hub will ask for your lock again ${timeout.description}."
        }
    }

    /** Encrypts a settings-only backup with [passphrase]; the callback gets the file text. */
    fun createBackup(passphrase: String, onReady: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val result = runCatching {
                val backup = container.settings.exportBackup(BuildConfig.VERSION_NAME)
                BackupCrypto.encrypt(BackupCodec.encode(backup), passphrase.toCharArray())
            }
            onReady(result)
            if (result.isSuccess) message = "Backup ready to save."
        }
    }

    /** Decrypts and applies a backup file. The GitHub token and installed extensions stay as they are. */
    fun restoreBackup(text: String, passphrase: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            try {
                val payload = BackupCrypto.decrypt(text, passphrase.toCharArray())
                val backup = BackupCodec.decode(payload)
                container.settings.restoreBackup(backup)
                storeRequest++
                store = StoreState()
                message = "Settings restored from the backup."
                onDone(true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = e.message ?: "Could not restore the backup."
                onDone(false)
            }
        }
    }

    fun setAdvancedMode(enabled: Boolean) = launchSetting {
        container.settings.setAdvancedMode(enabled)
        message = if (enabled) "Advanced mode is on: power-user switches are shown." else "Advanced mode is off."
    }

    fun setDeveloperMode(enabled: Boolean) = launchSetting {
        container.settings.setDeveloperMode(enabled)
        message = if (enabled) {
            "Developer mode is on: unsigned local builds can be installed, but signed extensions stay pinned to their key."
        } else {
            "Developer mode is off: every extension release must be signed."
        }
    }

    fun setSafeMode(enabled: Boolean) = launchSetting {
        container.settings.setSafeMode(enabled)
        message = if (enabled) "Safe mode is on: extensions will not load." else "Safe mode is off."
    }

    fun setAllowRoot(enabled: Boolean) = launchSetting {
        container.settings.setAllowRoot(enabled)
        message = if (enabled) "Extensions with root approval can now run as root." else "Superuser access for extensions is off."
    }

    fun setStoreUrl(url: String) = launchSetting {
        container.settings.setStoreUrl(url)
        storeRequest++
        store = StoreState()
        message = "Store URL saved"
    }

    fun setGithubToken(token: String) = launchSetting {
        container.settings.setGithubToken(token)
        message = "GitHub token saved"
    }

    fun clearCache() {
        viewModelScope.launch {
            // Deleting the dex output or a plugin's cache folder under a loaded session would
            // break it the next time it loads a class or writes a file, so close them first.
            container.cache.clear()
            withContext(Dispatchers.IO) { container.storage.clearCaches() }
            installedBytes = storageSize()
            message = "Download and dex caches cleared"
        }
    }

    fun restoreBundledSamples() {
        viewModelScope.launch {
            val failures = container.bundled.reinstall()
            installedBytes = storageSize()
            message = if (failures == 0) {
                "Bundled samples restored"
            } else {
                "Restored the bundled samples, but $failures could not be installed"
            }
        }
    }

    fun refreshStorageSize() {
        viewModelScope.launch { installedBytes = storageSize() }
    }

    /** Per-extension disk use, for the storage page. Unknown ids simply show nothing yet. */
    var storageUsage by mutableStateOf<Map<String, StorageUsage>>(emptyMap())
        private set

    fun refreshStorageUsage() {
        viewModelScope.launch {
            val usage = withContext(Dispatchers.IO) {
                extensions.value.associate { extension ->
                    extension.id to StorageUsage(
                        dataBytes = container.storage.dataBytes(extension.id),
                        cacheBytes = container.storage.extensionCacheBytes(extension.id),
                    )
                }
            }
            storageUsage = usage
        }
    }

    /** Deletes one extension's saved data and cache. The extension itself stays installed. */
    fun clearExtensionData(extension: InstalledExtension) {
        viewModelScope.launch {
            // A loaded session would keep writing into the folders being deleted.
            container.cache.drop(extension.id)
            withContext(Dispatchers.IO) { container.storage.clearData(extension.id) }
            installedBytes = storageSize()
            refreshStorageUsage()
            message = "${extension.name} data cleared"
        }
    }

    /** Deletes only one extension's cached files; its saved data is kept. */
    fun clearExtensionCacheFiles(extension: InstalledExtension) {
        viewModelScope.launch {
            container.cache.drop(extension.id)
            withContext(Dispatchers.IO) { container.storage.clearExtensionCache(extension.id) }
            installedBytes = storageSize()
            refreshStorageUsage()
            message = "${extension.name} cache cleared"
        }
    }

    /** Walking the install tree touches the filesystem, so it never runs on the main thread. */
    private suspend fun storageSize(): Long =
        withContext(Dispatchers.IO) { container.storage.installedBytes() }

    /**
     * Startup reads passive facts only, so a revoked grant cannot trigger a prompt.
     */
    fun startRootCheck() {
        if (rootCheckStarted) return
        rootCheckStarted = true
        viewModelScope.launch {
            val check = container.root.quietCheck(false)
            // Package manager lookups are a binder call, so they stay off the main thread.
            rootManager = withContext(Dispatchers.IO) { container.root.detectedManager() }
            rootCheck = check
            if (check.state == RootState.ALLOWED) container.settings.setRootLastGranted(true)
            if (check.state == RootState.DENIED) container.settings.setRootLastGranted(false)
        }
    }

    /**
     * The Check root button. This is the only path that deliberately runs `su`, so the superuser
     * app finally shows its request. It never turns on the extension switch by itself.
     */
    fun checkRoot() {
        if (rootChecking) return
        rootCheckJob?.cancel()
        rootChecking = true
        rootCheck = RootCheck(RootState.WAITING)
        rootCheckJob = viewModelScope.launch {
            val check = try {
                container.root.requestAccess()
            } catch (e: CancellationException) {
                rootChecking = false
                rootCheck = RootCheck(RootState.CHECK_FAILED, "The root check was cancelled.")
                throw e
            } catch (e: Exception) {
                RootCheck(RootState.CHECK_FAILED, "The root check could not run.")
            }
            rootChecking = false
            rootCheck = check
            rootManager = withContext(Dispatchers.IO) { container.root.detectedManager() }
            container.settings.setRootLastGranted(check.state == RootState.ALLOWED)
            message = when (check.state) {
                RootState.ALLOWED -> "Root is allowed. Turn on 'Allow root' to let extensions use it."
                RootState.DENIED -> "Root was not allowed."
                RootState.NOT_AVAILABLE -> "No root is available on this device."
                else -> "The root check did not finish."
            }
        }
    }

    /** Stops waiting for the superuser app; the request cannot be un-asked, but Hub stops here. */
    fun cancelRootCheck() {
        rootCheckJob?.cancel()
        rootCheckJob = null
        rootChecking = false
        rootCheck = RootCheck(RootState.CHECK_FAILED, "The root check was cancelled.")
    }

    fun clearRootLog() {
        viewModelScope.launch { container.rootAudit.clear() }
    }

    /**
     * The panic switch. Closes every cached extension, turns off Allow root and revokes every
     * extension permission in one tap. Nothing is uninstalled: the extensions keep their code and
     * data, and access can be granted again later.
     */
    fun panicSwitch() {
        viewModelScope.launch {
            // A loaded plugin must not keep a permission it was given when it opened.
            container.cache.clear()
            val rootWasOn = container.currentSettings.allowRoot
            val records = extensions.value
            withContext(Dispatchers.IO) {
                records.forEach { container.registry.setPermissions(it.id, emptyList()) }
            }
            container.settings.setAllowRoot(false)
            container.settings.clearRootConsents()
            message = panicMessage(records.size, rootWasOn)
        }
    }

    fun consumeMessage() {
        message = null
    }

    private fun launchSetting(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Could not save that setting: ${e.message ?: e::class.java.simpleName}"
            }
        }
    }
}
