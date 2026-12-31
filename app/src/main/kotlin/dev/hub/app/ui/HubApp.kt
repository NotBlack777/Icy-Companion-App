package dev.hub.app.ui

import dev.hub.app.ui.theme.*

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.hub.app.AppContainer
import dev.hub.app.data.AppLockScope
import dev.hub.app.data.HubSettings
import dev.hub.app.data.RootConsentDecision
import dev.hub.app.data.lockRequired
import dev.hub.app.data.relockAfterBackground
import dev.hub.app.data.rootConsentDecision
import dev.hub.app.data.usesRootPermission
import dev.hub.app.data.InstalledExtension
import dev.hub.app.ui.settings.SettingsActions
import dev.hub.app.ui.theme.HubBackdrop
import dev.hub.app.ui.theme.HubTheme

@Composable
fun HubApp(container: AppContainer) {
    val vm: HubViewModel = viewModel(
        factory = viewModelFactory { initializer { HubViewModel(container) } },
    )
    val settings by vm.settings.collectAsStateWithLifecycle()
    val startupComplete by container.startupComplete.collectAsStateWithLifecycle()

    HubTheme(settings.theme, settings.palette, settings.activeThemePack) {
        Box(Modifier.fillMaxSize()) {
            // The ambient layer sits behind every screen; the screens themselves stay transparent.
            HubBackdrop(enabled = settings.backgroundEffects, effects = hubTokens().effects)
            if (startupComplete) {
                HubRoot(vm, container, settings)
            } else {
                LoadingScreen()
            }
            // Optional diagnostics pill; the settings switch lives under Settings -> Display.
            if (settings.showFps) {
                FpsOverlay(
                    Modifier
                        .align(Alignment.TopStart)
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(start = hubDp(10), top = hubDp(6)),
                )
            }
        }
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Hub",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(hubDp(16)))
            HubCircularProgress(color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(hubDp(12)))
            Text(
                text = "Setting up extensions…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            )
        }
    }
}

private sealed interface Route {
    data object Home : Route
    data object Store : Route
    data object Settings : Route
    data object Add : Route
    data object Benchmark : Route
    data object UiCheck : Route
    data class Open(val extension: InstalledExtension) : Route
    data class Permissions(val extensionId: String) : Route
}

private val Route.isTab: Boolean
    get() = this is Route.Home || this is Route.Store || this is Route.Settings

@Composable
private fun HubRoot(vm: HubViewModel, container: AppContainer, settings: HubSettings) {
    var route by remember { mutableStateOf<Route>(Route.Home) }
    // Back from a permission page returns to the tab that opened it, not always to Home.
    var permissionsReturn by remember { mutableStateOf<Route>(Route.Settings) }
    val extensions by vm.extensions.collectAsStateWithLifecycle()
    val rootLog by vm.rootLog.collectAsStateWithLifecycle()
    val cache by vm.cacheSnapshot.collectAsStateWithLifecycle()
    // Rebuilt only when the data changes. Building these maps inline made every home tile and store
    // row recompose whenever anything else in the app updated.
    val cachedBytes by remember(cache.entries) {
        derivedStateOf { cache.entries.associate { it.id to it.approxBytes } }
    }
    val snackbar = remember { SnackbarHostState() }
    val message = vm.message

    // ---------------------------------------------------------------- app lock
    // Unlocked once per app session for the whole-app lock, and once per root extension for the
    // narrower one. Android's own lock screen does the checking, so nothing is stored in Hub.
    var unlockedApp by remember { mutableStateOf(false) }
    var unlockedExtensionId by remember { mutableStateOf<String?>(null) }
    val lockedExtension = (route as? Route.Open)?.extension
    val rootExtension = lockedExtension?.let { usesRootPermission(it.permissions) } ?: false
    // The tested helper says whether this scope asks at all; the two flags remember what was
    // already confirmed, so the whole-app lock asks once and a root extension asks once.
    val needsLock = lockRequired(settings.appLock, usesRoot = rootExtension) &&
        when (settings.appLock) {
            AppLockScope.OFF -> false
            AppLockScope.APP -> !unlockedApp
            AppLockScope.ROOT_EXTENSIONS -> unlockedExtensionId != lockedExtension?.id
        }
    if (needsLock) {
        LockGate(onUnlocked = {
            if (settings.appLock == AppLockScope.APP) {
                unlockedApp = true
            } else {
                unlockedExtensionId = lockedExtension?.id
            }
        })
        return
    }

    // Re-lock after the chosen time away: ON_STOP remembers when Hub left the screen, ON_START
    // clears the unlocked flags when enough time passed, so the lock asks again.
    var backgroundAt by remember { mutableStateOf<Long?>(null) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        backgroundAt = SystemClock.elapsedRealtime()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        val leftAt = backgroundAt
        backgroundAt = null
        if (relockAfterBackground(leftAt, SystemClock.elapsedRealtime(), settings.appLockTimeout.seconds)) {
            unlockedApp = false
            unlockedExtensionId = null
        }
    }

    // First-use root consent: an extension that uses root asks once before it opens with root on.
    val openExtension = lockedExtension
    val consentDecision = if (openExtension != null) {
        rootConsentDecision(
            openExtension.permissions,
            settings.allowRoot,
            settings.rootConsents[openExtension.id],
        )
    } else {
        RootConsentDecision.NOT_NEEDED
    }
    if (openExtension != null && (consentDecision == RootConsentDecision.ASK || consentDecision == RootConsentDecision.DENIED)) {
        RootConsentGate(
            extensionName = openExtension.name,
            deniedBefore = consentDecision == RootConsentDecision.DENIED,
            onAllow = { vm.setRootConsent(openExtension.id, true) },
            onDeny = {
                vm.setRootConsent(openExtension.id, false)
                route = Route.Home
            },
        )
        return
    }

    LaunchedEffect(message) {
        val current = message
        if (current != null) {
            snackbar.showSnackbar(current)
            vm.consumeMessage()
        }
    }

    // Extension updates that need no new permission are applied on start; anything else keeps its
    // UPDATE badge and goes through the Add screen. Hub also checks its own releases at most once
    // a day when the Updater settings allow it.
    LaunchedEffect(Unit) {
        vm.startAutoUpdate()
        vm.startAppUpdateCheck()
        // Passive only: this cannot pop a superuser prompt unless Hub was already allowed.
        vm.startRootCheck()
    }

    // Which extensions have a kept-aside previous version is a disk fact, so it is re-read
    // whenever the installed list changes (install, update, rollback).
    LaunchedEffect(extensions) { vm.refreshPreviousVersions() }

    // Leaving an open extension always goes through the cache question first.
    BackHandler(enabled = route != Route.Home) {
        val open = route as? Route.Open
        if (open != null) vm.requestLeave(open.extension)
        route = Route.Home
    }

    // A prepared install is always reviewed on the Add screen, so "Update" from the home grid
    // ends up in the same preview the store install flow uses. Preparation errors go there too:
    // that is where the message and the Retry button live.
    val installPhase = vm.install.phase
    LaunchedEffect(installPhase) {
        if (installPhase == InstallState.Phase.PREVIEW || installPhase == InstallState.Phase.ERROR) {
            route = Route.Add
        }
    }

    when (val current = route) {
        is Route.Open -> ExtensionHostScreen(
            container = container,
            record = extensions.firstOrNull { it.id == current.extension.id } ?: current.extension,
            safeMode = settings.safeMode,
            onClose = {
                vm.requestLeave(current.extension)
                route = Route.Home
            },
            onUninstall = {
                vm.uninstall(current.extension)
                route = Route.Home
            },
            onCrash = { crash, counts -> if (counts) vm.onPluginFailure(current.extension, crash) },
        )

        is Route.Permissions -> {
            val record = extensions.firstOrNull { it.id == current.extensionId }
            if (record == null) {
                LaunchedEffect(current.extensionId) { route = permissionsReturn }
            } else {
                PermissionsScreen(
                    extension = record,
                    state = vm.permissionEditor,
                    onLoad = vm::openPermissions,
                    onBack = {
                        vm.closePermissions()
                        route = permissionsReturn
                    },
                    onSetPermission = vm::setPermission,
                    onAllowAll = vm::allowAllPermissions,
                    onDenyAll = vm::denyAllPermissions,
                    onClearUsage = { vm.clearPermissionUsage(current.extensionId) },
                )
            }
        }

        else -> Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { HubSnackbarHost(snackbar) },
            bottomBar = {
                if (current.isTab) {
                    HubBottomBar(current, updateAvailable = vm.appUpdate.available != null) { route = it }
                }
            },
            floatingActionButton = {
                if (current is Route.Home) {
                    HubExtendedFab(
                        onClick = { route = Route.Add },
                        icon = Icons.Default.Add,
                        text = "Add extension",
                    )
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding)) {
                when (current) {
                    Route.Home -> HomeScreen(
                        extensions = extensions,
                        pinnedIds = settings.pinnedIds,
                        homeOrder = settings.homeOrder,
                        busyIds = vm.busyIds,
                        safeMode = settings.safeMode,
                        onOpen = { route = Route.Open(it) },
                        onAdd = { route = Route.Add },
                        onCheckUpdate = vm::checkUpdate,
                        onUninstall = vm::uninstall,
                        onSetEnabled = vm::setEnabled,
                        onRevokePermission = vm::revokePermission,
                        onManagePermissions = { extension ->
                            permissionsReturn = Route.Home
                            route = Route.Permissions(extension.id)
                        },
                        previousVersions = vm.previousVersions,
                        onRollback = { extension, version -> vm.rollback(extension, version) },
                        onSetAutoUpdate = vm::setExtensionAutoUpdate,
                        cachedBytes = cachedBytes,
                        cacheChoices = settings.cacheChoices,
                        onRemoveFromCache = vm::removeFromCache,
                        onCacheChoice = vm::setCacheChoice,
                        updatingAll = vm.updatingAll,
                        onUpdateAll = vm::updateAllExtensions,
                        onSetPinned = vm::setPinned,
                        onSetHomeOrder = vm::setHomeOrder,
                        refreshRates = settings.extensionRefreshRates,
                        onSetRefreshRate = vm::setExtensionRefreshRate,
                    )

                    Route.Store -> StoreScreen(
                        state = vm.store,
                        extensions = extensions,
                        installedThemes = settings.themePacks,
                        activeThemeId = settings.activeThemePackId,
                        onLoad = { vm.loadStore() },
                        onRefresh = { vm.loadStore(force = true) },
                        onInstall = { entry ->
                            vm.installFromStore(entry)
                            route = Route.Add
                        },
                        onInstallTheme = vm::installTheme,
                        onApplyTheme = vm::setThemePack,
                    )

                    Route.Settings -> SettingsScreen(
                        settings = settings,
                        extensions = extensions,
                        cachedExtensions = cache.entries,
                        autoCacheLimitMb = vm.autoCacheLimitMb,
                        rootCheck = vm.rootCheck,
                        rootChecking = vm.rootChecking,
                        rootManager = vm.rootManager,
                        rootLog = rootLog,
                        installedBytes = vm.installedBytes,
                        storageUsage = vm.storageUsage,
                        appUpdate = vm.appUpdate,
                        appDownload = vm.appDownload,
                        // Built once per view model: the category pages read it on every settings
                        // change, and rebuilding the lambdas would recompose them needlessly.
                        actions = remember(vm) {
                            SettingsActions(
                                theme = vm::setTheme,
                                palette = vm::setPalette,
                                themePack = vm::setThemePack,
                                resetTheme = vm::resetTheme,
                                removeThemePack = vm::removeThemePack,
                                backgroundEffects = vm::setBackgroundEffects,
                                saveCustomTheme = vm::saveCustomTheme,
                                autoUpdate = vm::setAutoUpdate,
                                appAutoCheck = vm::setAppAutoCheck,
                                appUpdateNotifications = vm::setAppUpdateNotifications,
                                appUpdateBeta = vm::setAppUpdateBeta,
                                checkAppUpdate = vm::checkAppUpdate,
                                downloadAppUpdate = vm::downloadAppUpdate,
                                cancelAppDownload = vm::cancelAppDownload,
                                installAppUpdate = vm::installAppUpdate,
                                safeMode = vm::setSafeMode,
                                allowRoot = vm::setAllowRoot,
                                developerMode = vm::setDeveloperMode,
                                refreshRate = vm::setRefreshRate,
                                showFps = vm::setShowFps,
                                rustMode = vm::setRustMode,
                                cacheAuto = vm::setCacheAuto,
                                cacheLimit = vm::setCacheLimit,
                                cacheChoice = vm::setCacheChoice,
                                removeCached = vm::removeFromCache,
                                clearCached = vm::clearExtensionCache,
                                storeUrl = vm::setStoreUrl,
                                githubToken = vm::setGithubToken,
                                clearCache = vm::clearCache,
                                restoreSamples = vm::restoreBundledSamples,
                                checkRoot = vm::checkRoot,
                                cancelRootCheck = vm::cancelRootCheck,
                                clearRootLog = vm::clearRootLog,
                                managePermissions = { extension ->
                                    permissionsReturn = Route.Settings
                                    route = Route.Permissions(extension.id)
                                },
                                uninstall = vm::uninstall,
                                open = { route = Route.Open(it) },
                                refreshStorage = {
                                    vm.refreshStorageSize()
                                    vm.refreshStorageUsage()
                                },
                                clearExtensionData = vm::clearExtensionData,
                                clearExtensionCache = vm::clearExtensionCacheFiles,
                                appLock = vm::setAppLock,
                                lockTimeout = vm::setAppLockTimeout,
                                createBackup = vm::createBackup,
                                restoreBackup = vm::restoreBackup,
                                panicSwitch = vm::panicSwitch,
                                advancedMode = vm::setAdvancedMode,
                                openBenchmark = { route = Route.Benchmark },
                                openUiCheck = { route = Route.UiCheck },
                            )
                        },
                    )

                    Route.Add -> AddExtensionScreen(
                        state = vm.install,
                        developerMode = settings.developerMode,
                        onFetch = { vm.fetchPreview(it) },
                        onPrepareLocal = vm::prepareLocalInstall,
                        onInstall = vm::confirmInstall,
                        onDismiss = vm::dismissInstall,
                        onOpenInstalled = { installed ->
                            val record = extensions.firstOrNull { it.id == installed.id }
                            route = if (record != null) Route.Open(record) else Route.Home
                        },
                        onBack = {
                            vm.dismissInstall()
                            route = Route.Home
                        },
                    )

                    is Route.Open -> Unit
                    is Route.Permissions -> Unit
                    Route.Benchmark -> BenchmarkScreen(
                        container = container,
                        onBack = { route = Route.Settings },
                    )

                    Route.UiCheck -> UiCheckScreen(
                        settings = settings,
                        extensions = extensions,
                        onBack = { route = Route.Settings },
                        onOpenBenchmark = { route = Route.Benchmark },
                    )
                }
            }
        }
    }

    vm.leavePrompt?.let { extension ->
        KeepInCacheDialog(
            extension = extension,
            onAnswer = { keepInCache, remember -> vm.confirmLeave(keepInCache, remember) },
            onDismiss = vm::dismissLeavePrompt,
        )
    }
}

@Composable
private fun RootConsentGate(
    extensionName: String,
    deniedBefore: Boolean,
    onAllow: () -> Unit,
    onDeny: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(hubDp(24)),
        contentAlignment = Alignment.Center,
    ) {
        HubCard {
            Column(Modifier.padding(hubDp(20))) {
                Text(
                    text = if (deniedBefore) "Root is off for $extensionName" else "Allow root for $extensionName?",
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    fontSize = hubSp(18),
                )
                Spacer(Modifier.height(hubDp(8)))
                Text(
                    text = if (deniedBefore) {
                        "You said no to root the first time this extension opened. Turn 'Allow root' on in Settings and allow it here to use root."
                    } else {
                        "This extension has root permission approved. Root lets it run commands as the superuser on this phone. Allow it only if you trust it."
                    },
                    fontSize = hubSp(13),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(hubDp(16)))
                Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(hubDp(10))) {
                    HubOutlinedButton(onClick = onDeny, modifier = Modifier.weight(1f)) {
                        Text(if (deniedBefore) "Back to Home" else "Don't allow")
                    }
                    HubButton(onClick = onAllow, modifier = Modifier.weight(1f)) {
                        Text("Allow root")
                    }
                }
            }
        }
    }
}

@Composable
private fun KeepInCacheDialog(
    extension: InstalledExtension,
    onAnswer: (keepInCache: Boolean, remember: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var remember by remember(extension.id) { mutableStateOf(false) }
    HubDialog(
        onDismissRequest = onDismiss,
        title = { Text("Keep ${extension.name} in cache?") },
        text = {
            Column {
                Text(
                    "A cached extension stays loaded but paused, so opening it again is instant. " +
                        "It keeps using memory until you remove it or Hub closes it.",
                )
                Spacer(Modifier.height(hubDp(8)))
                Row(
                    modifier = Modifier.toggleable(
                        value = remember,
                        role = Role.Checkbox,
                        onValueChange = { remember = it },
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HubCheckbox(checked = remember, onCheckedChange = null)
                    Text("Remember my choice for this extension", fontSize = hubSp(13))
                }
            }
        },
        confirmButton = {
            HubTextButton(onClick = { onAnswer(true, remember) }) { Text("Keep in cache") }
        },
        dismissButton = {
            HubTextButton(onClick = { onAnswer(false, remember) }) { Text("Close") }
        },
    )
}

@Composable
private fun HubBottomBar(
    current: Route,
    updateAvailable: Boolean,
    onSelect: (Route) -> Unit,
) {
    HubBottomBar {
        HubBottomItem(
            label = "Home",
            icon = Icons.Default.Home,
            selected = current is Route.Home,
            onClick = { onSelect(Route.Home) },
        )
        HubBottomItem(
            label = "Store",
            icon = Icons.Default.ShoppingCart,
            selected = current is Route.Store,
            onClick = { onSelect(Route.Store) },
        )
        // The badge is the quiet signal that a newer Hub release is waiting in Settings → Updater.
        HubBottomItem(
            label = "Settings",
            icon = Icons.Default.Settings,
            selected = current is Route.Settings,
            badge = updateAvailable,
            onClick = { onSelect(Route.Settings) },
        )
    }
}
