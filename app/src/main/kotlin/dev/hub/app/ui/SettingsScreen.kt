package dev.hub.app.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import android.os.Build

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import dev.hub.app.BuildConfig
import dev.hub.app.R
import dev.hub.app.data.AppLockScope
import dev.hub.app.data.CacheBehavior
import dev.hub.app.data.DiagnosticsReport
import dev.hub.app.data.DisplayMode
import dev.hub.app.data.HubPalette
import dev.hub.app.data.HubSettings
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.RefreshRateMode
import dev.hub.app.data.RefreshRates
import dev.hub.app.data.StorageUsage
import dev.hub.app.data.ThemeMode
import dev.hub.app.data.storageRows
import dev.hub.app.display.DisplayTuning
import dev.hub.app.display.findActivity
import dev.hub.app.install.AppUpdate
import dev.hub.app.install.AppUpdateState
import dev.hub.app.install.apkChecksSummary
import dev.hub.app.plugin.CachedExtensionInfo
import dev.hub.app.root.RootAuditEntry
import dev.hub.app.root.RootCheck
import dev.hub.app.root.RootManagerApp
import dev.hub.app.root.RootState
import dev.hub.app.root.canAskAgain
import dev.hub.app.root.followUp
import dev.hub.app.root.headline
import dev.hub.app.root.rootCheckDetailsText
import dev.hub.app.theme.ThemePack
import dev.hub.app.theme.themeColor
import dev.hub.app.ui.settings.SettingEntry
import dev.hub.app.ui.settings.SettingsActions
import dev.hub.app.ui.settings.SettingsCatalog
import dev.hub.app.ui.settings.SettingsCategory
import dev.hub.app.ui.theme.LocalHubCardShape
import dev.hub.sdk.HubPermission
import dev.hub.sdk.HubSdk
import kotlinx.coroutines.delay

/**
 * Settings is a short list of categories; each category opens its own page with a back arrow.
 *
 * The search box at the top matches individual settings, including ones buried in a category, and
 * jumps straight to them: the category page scrolls to the matching card and tints it briefly.
 */
@Composable
fun SettingsScreen(
    settings: HubSettings,
    extensions: List<InstalledExtension>,
    cachedExtensions: List<CachedExtensionInfo>,
    autoCacheLimitMb: Int,
    rootCheck: RootCheck?,
    rootChecking: Boolean,
    rootManager: RootManagerApp?,
    rootLog: List<RootAuditEntry>,
    installedBytes: Long,
    storageUsage: Map<String, StorageUsage> = emptyMap(),
    appUpdate: AppUpdateState,
    appDownload: AppDownloadState,
    actions: SettingsActions,
) {
    var openCategoryId by rememberSaveable { mutableStateOf("") }
    var focusId by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }

    var storeUrlDialog by remember { mutableStateOf(false) }
    var tokenDialog by remember { mutableStateOf(false) }
    var logDialog by remember { mutableStateOf(false) }
    var uninstallFor by remember { mutableStateOf<InstalledExtension?>(null) }

    val context = LocalContext.current
    // The mode list almost never changes, so it is read once per Settings visit.
    val displayModes = remember(context) { DisplayTuning.modes(context.findActivity()) }

    LaunchedEffect(Unit) {
        // Storage is a disk fact worth re-reading; root is deliberately not re-checked here,
        // because opening Settings must never run su. The Check root button does that.
        actions.refreshStorage()
    }

    val openCategory = SettingsCategory.fromId(openCategoryId)

    BackHandler(enabled = openCategory != null) {
        openCategoryId = ""
        focusId = ""
    }

    AnimatedContent(
        targetState = openCategory,
        transitionSpec = {
            // Short slide + fade so opening a category feels like moving forward and Back like
            // returning; the whole transition is under a fifth of a second.
            val direction = if (targetState != null) 1 else -1
            (slideInHorizontally(tween(190)) { width -> direction * width / 8 } + fadeIn(tween(190)))
                .togetherWith(
                    slideOutHorizontally(tween(160)) { width -> -direction * width / 8 } + fadeOut(tween(120)),
                )
        },
        label = "settings-pane",
    ) { category ->
        if (category == null) {
            CategoryListPane(
                query = query,
                advancedMode = settings.advancedMode,
                onQueryChange = { query = it },
                onOpenCategory = { chosen ->
                    query = ""
                    focusId = ""
                    openCategoryId = chosen.name
                },
                onOpenEntry = { entry ->
                    query = ""
                    focusId = entry.id
                    openCategoryId = entry.category.name
                },
            )
        } else {
            val page = SettingsPage(
                settings = settings,
                extensions = extensions,
                cached = cachedExtensions,
                autoCacheLimitMb = autoCacheLimitMb,
                rootCheck = rootCheck,
                rootChecking = rootChecking,
                rootManager = rootManager,
                rootLog = rootLog,
                installedBytes = installedBytes,
                storageUsage = storageUsage,
                appUpdate = appUpdate,
                appDownload = appDownload,
                displayModes = displayModes,
                actions = actions,
                onEditStoreUrl = { storeUrlDialog = true },
                onEditToken = { tokenDialog = true },
                onShowRootLog = { logDialog = true },
                onAskUninstall = { uninstallFor = it },
            )
            CategoryPane(
                category = category,
                page = page,
                focusId = focusId,
                onBack = {
                    openCategoryId = ""
                    focusId = ""
                },
                onFocusShown = { focusId = "" },
            )
        }
    }

    if (storeUrlDialog) {
        TextEditDialog(
            title = "Store URL",
            initial = settings.storeUrl,
            label = "https://raw.githubusercontent.com/…/store.json",
            onDismiss = { storeUrlDialog = false },
            onSave = {
                storeUrlDialog = false
                actions.storeUrl(it)
            },
        )
    }

    if (tokenDialog) {
        TextEditDialog(
            title = "GitHub token",
            initial = settings.githubToken,
            label = "ghp_… (optional, read-only scope)",
            secret = true,
            onDismiss = { tokenDialog = false },
            onSave = {
                tokenDialog = false
                actions.githubToken(it)
            },
        )
    }

    if (logDialog) {
        AlertDialog(
            onDismissRequest = { logDialog = false },
            title = { Text("Root commands") },
            text = {
                if (rootLog.isEmpty()) {
                    Text("No extension has run a root command.", fontSize = 13.sp)
                } else {
                    LazyColumn(Modifier.heightIn(max = 380.dp)) {
                        items(rootLog) { entry ->
                            Column(Modifier.padding(vertical = 6.dp)) {
                                Text(
                                    text = "${entry.extensionName} · exit ${entry.exitCode}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = entry.argv.joinToString(" "),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = formatTime(entry.timestamp),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row {
                    if (rootLog.isNotEmpty()) {
                        TextButton(onClick = {
                            actions.clearRootLog()
                            logDialog = false
                        }) { Text("Clear") }
                    }
                    TextButton(onClick = { logDialog = false }) { Text("Close") }
                }
            },
        )
    }

    uninstallFor?.let { extension ->
        AlertDialog(
            onDismissRequest = { uninstallFor = null },
            title = { Text("Uninstall ${extension.name}?") },
            text = { Text("The plugin code and its private storage are deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    uninstallFor = null
                    actions.uninstall(extension)
                }) { Text("Uninstall", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { uninstallFor = null }) { Text("Cancel") }
            },
        )
    }
}

// -------------------------------------------------------------------------------------------
// Category list + search
// -------------------------------------------------------------------------------------------

@Composable
private fun CategoryListPane(
    query: String,
    onQueryChange: (String) -> Unit,
    advancedMode: Boolean,
    onOpenCategory: (SettingsCategory) -> Unit,
    onOpenEntry: (SettingEntry) -> Unit,
) {
    val results = remember(query, advancedMode) { SettingsCatalog.search(query, advancedMode = advancedMode) }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Text("Settings", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search settings") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
        )
        Spacer(Modifier.height(12.dp))

        when {
            query.isBlank() -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    SettingsCatalog.visibleCategories(advancedMode),
                    key = { it.name },
                    contentType = { "category" },
                ) { category ->
                    CategoryRow(category = category, onClick = { onOpenCategory(category) })
                }
            }

            results.isEmpty() -> Text(
                text = "No setting matches \"$query\".",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 20.dp),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(results, key = { it.id }, contentType = { "setting" }) { entry ->
                    SearchResultRow(entry = entry, onClick = { onOpenEntry(entry) })
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(category: SettingsCategory, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            // Explicit: a container color with alpha would otherwise leave the text uncoloured.
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = category.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(category.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = category.subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SearchResultRow(entry: SettingEntry, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(entry.title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = entry.category.title,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

// -------------------------------------------------------------------------------------------
// One category page
// -------------------------------------------------------------------------------------------

/** Everything a category page needs, assembled once per Settings visit. */
private class SettingsPage(
    val settings: HubSettings,
    val extensions: List<InstalledExtension>,
    val cached: List<CachedExtensionInfo>,
    val autoCacheLimitMb: Int,
    val rootCheck: RootCheck?,
    val rootChecking: Boolean,
    val rootManager: RootManagerApp?,
    val rootLog: List<RootAuditEntry>,
    val installedBytes: Long,
    val storageUsage: Map<String, StorageUsage>,
    val appUpdate: AppUpdateState,
    val appDownload: AppDownloadState,
    val displayModes: List<DisplayMode>,
    val actions: SettingsActions,
    val onEditStoreUrl: () -> Unit,
    val onEditToken: () -> Unit,
    val onShowRootLog: () -> Unit,
    val onAskUninstall: (InstalledExtension) -> Unit,
)

@Composable
private fun CategoryPane(
    category: SettingsCategory,
    page: SettingsPage,
    focusId: String,
    onBack: () -> Unit,
    onFocusShown: () -> Unit,
) {
    val entries = remember(category, page.settings.advancedMode) {
        SettingsCatalog.inCategory(category, page.settings.advancedMode)
    }
    val listState = rememberLazyListState()

    // A search result jumps here: scroll to the card, let the tint fade, then forget the focus so
    // coming back to this page later does not scroll again.
    LaunchedEffect(focusId) {
        if (focusId.isBlank()) return@LaunchedEffect
        val index = entries.indexOfFirst { it.id == focusId }
        if (index >= 0) listState.scrollToItem(index)
        delay(1_500)
        onFocusShown()
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 16.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to settings",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = category.title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(entries, key = { _, entry -> entry.id }, contentType = { _, _ -> "setting" }) { _, entry ->
                SettingsCard(highlighted = entry.id == focusId) {
                    EntryContent(entry = entry, page = page)
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(highlighted: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val shape = LocalHubCardShape.current
    Card(
        modifier = Modifier.fillMaxWidth().hubCardBorder(shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column(content = content)
    }
}

@Composable
private fun EntryContent(entry: SettingEntry, page: SettingsPage) {
    when (entry.id) {
        "appearance.theme" -> ThemeEntry(page)
        "appearance.palette" -> PaletteEntry(page)
        "appearance.theme-packs" -> ThemePacksEntry(page)
        "appearance.backdrop" -> SwitchRow(
            title = "Ambient background",
            subtitle = "Slow palette-colored glows behind the screens. Turn off to save battery.",
            checked = page.settings.backgroundEffects,
            onCheckedChange = page.actions.backgroundEffects,
        )

        "display.refresh" -> RefreshRateEntry(page)
        "display.fps" -> SwitchRow(
            title = "Show FPS counter",
            subtitle = "A small frames-per-second pill in the top corner, to check the refresh rate.",
            checked = page.settings.showFps,
            onCheckedChange = page.actions.showFps,
        )

        "cache.auto" -> SwitchRow(
            title = "Automatic cache limit",
            subtitle = if (page.settings.cacheAuto) {
                "Hub picked ${page.autoCacheLimitMb} MB from this device's free memory."
            } else {
                "Off, so you set the limit yourself."
            },
            checked = page.settings.cacheAuto,
            onCheckedChange = page.actions.cacheAuto,
        )

        "cache.limit" -> MemoryAllocation(
            enabled = !page.settings.cacheAuto,
            limitMb = if (page.settings.cacheAuto) page.autoCacheLimitMb else page.settings.cacheLimitMb,
            usedBytes = page.cached.sumOf { it.approxBytes },
            onCommit = page.actions.cacheLimit,
        )

        "cache.entries" -> CachedListEntry(page)
        "cache.behavior" -> CacheBehaviorEntry(page)

        "network.store-url" -> SettingRow(title = "Store URL", subtitle = page.settings.storeUrl) {
            TextButton(onClick = page.onEditStoreUrl) { Text("Edit") }
        }

        "network.token" -> SettingRow(
            title = "GitHub token",
            subtitle = if (page.settings.githubToken.isBlank()) {
                "not set (60 requests/hour)"
            } else {
                "saved (5000 requests/hour)"
            },
        ) {
            TextButton(onClick = page.onEditToken) { Text("Edit") }
        }

        "network.storage" -> StorageUsageEntry(page)

        "extensions.autoupdate" -> SwitchRow(
            title = "Auto-update extensions",
            subtitle = "Checks GitHub when Hub starts and installs updates that ask for no new permission.",
            checked = page.settings.autoUpdate,
            onCheckedChange = page.actions.autoUpdate,
        )

        "extensions.installed" -> InstalledListEntry(page)
        "extensions.restore" -> SettingRow(
            title = "Restore bundled samples",
            subtitle = "Reinstall Compass and 2048 if you removed them.",
        ) {
            TextButton(onClick = page.actions.restoreSamples) { Text("Restore") }
        }

        // Off / whole app / only root extensions. Android's own lock screen does the checking.
        "security.lock" -> Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text("Lock Hub", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(2.dp))
            Text(
                text = page.settings.appLock.description,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLockScope.entries.forEach { scope ->
                    FilterChip(
                        selected = page.settings.appLock == scope,
                        onClick = { page.actions.appLock(scope) },
                        label = { Text(scope.label) },
                    )
                }
            }
            if (page.settings.appLock != AppLockScope.OFF) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Hub uses your phone's own lock screen, so no PIN is stored in Hub.",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // One tap that closes and denies everything, without uninstalling a thing.
        "security.panic" -> SettingRow(
            title = "Disable all permissions & drop cache",
            subtitle = "Closes every cached extension, revokes every extension permission and turns off " +
                "Allow root. Nothing is uninstalled.",
        ) {
            TextButton(onClick = page.actions.panicSwitch) {
                Text("Disable all", color = MaterialTheme.colorScheme.error)
            }
        }

        "security.safe-mode" -> SwitchRow(
            title = "Safe mode",
            subtitle = "Extensions do not load. Use this when a plugin misbehaves.",
            checked = page.settings.safeMode,
            onCheckedChange = page.actions.safeMode,
        )

        "security.root" -> SwitchRow(
            title = "Allow extensions to use root",
            subtitle = "Off by default. An extension also needs its own superuser permission approved at install.",
            checked = page.settings.allowRoot,
            onCheckedChange = page.actions.allowRoot,
        )

        // Hub's own root access, not the per-extension permission: the switch above stays the
        // user's decision, and a successful check only points at it.
        "security.root-status" -> RootStatusEntry(page)

        "security.root-log" -> SettingRow(
            title = "Root audit log",
            subtitle = if (page.rootLog.isEmpty()) {
                "no root commands yet"
            } else {
                "${page.rootLog.size} commands recorded"
            },
        ) {
            TextButton(onClick = page.onShowRootLog) { Text("View") }
        }

        "updater.version" -> SettingRow(
            title = "Version: ${BuildConfig.VERSION_NAME}",
            subtitle = "Version code ${BuildConfig.VERSION_CODE} · ${if (BuildConfig.DEBUG) "debug build" else "release build"}",
        ) {}

        "updater.auto" -> SwitchRow(
            title = "Automatically check for updates",
            subtitle = "Checks GitHub for a newer Hub release at most once a day when Hub starts.",
            checked = page.settings.appAutoCheck,
            onCheckedChange = page.actions.appAutoCheck,
        )

        "updater.notifications" -> AppUpdateNotificationEntry(page)

        "updater.check" -> AppUpdateCheckEntry(page)

        "permissions.manage" -> PermissionOverviewEntry(page)

        "security.developer" -> SwitchRow(
            title = "Developer mode: allow unsigned local installs",
            subtitle = "Lets you install a release without extension.sig while testing. An installed " +
                "extension stays pinned to its publisher key.",
            checked = page.settings.developerMode,
            onCheckedChange = page.actions.developerMode,
        )

        "about.version" -> SettingRow(
            title = "${stringResource(R.string.app_name)} ${BuildConfig.VERSION_NAME}",
            subtitle = "Plugin SDK ${HubSdk.VERSION} · API level ${HubSdk.API_LEVEL}",
        ) {}

        "advanced.mode" -> SwitchRow(
            title = "Advanced mode",
            subtitle = "Shows the Advanced page and the power-user switches. Turning it off only hides " +
                "them; nothing you saved is changed.",
            checked = page.settings.advancedMode,
            onCheckedChange = page.actions.advancedMode,
        )

        "about.diagnostics" -> DiagnosticsEntry(page)

        "about.plugins" -> Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text("How plugins run", fontSize = 14.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Extensions are native code loaded from app-private storage with " +
                    "DexClassLoader. Hub keeps no WebView and no sandbox.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // A card with no matching content can only appear if the catalog and this list disagree;
        // the title keeps the page readable instead of leaving a blank card.
        else -> Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(entry.title, fontSize = 14.sp)
        }
    }
}

// -------------------------------------------------------------------------------------------
// Individual settings
// -------------------------------------------------------------------------------------------

@Composable
private fun ThemeEntry(page: SettingsPage) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Theme", fontSize = 14.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            "Follow the system, or force light or dark.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = mode == page.settings.theme,
                    onClick = { page.actions.theme(mode) },
                    label = { Text(mode.label) },
                )
            }
        }
    }
}

@Composable
private fun PaletteEntry(page: SettingsPage) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Palette", fontSize = 14.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            "Accent colors used across Hub and its extensions.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HubPalette.entries.forEach { palette ->
                FilterChip(
                    selected = palette == page.settings.palette,
                    onClick = { page.actions.palette(palette) },
                    label = { Text(palette.label) },
                    leadingIcon = {
                        Box(Modifier.size(12.dp).background(palette.preview, CircleShape))
                    },
                )
            }
        }
    }
}

/**
 * Theme packs live next to the palettes: each one is shown with its own colors and can be applied
 * or removed here. Removing the applied pack goes back to the built-in palette.
 */
@Composable
private fun ThemePacksEntry(page: SettingsPage) {
    val packs = page.settings.themePacks
    val active = page.settings.activeThemePackId
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Theme packs", fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { page.actions.themePack("") }, enabled = active.isNotBlank()) {
                Text("Use palette")
            }
        }
        Spacer(Modifier.height(2.dp))
        Text(
            "Installed from the Store. A theme pack overrides the palette while it is applied.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        if (packs.isEmpty()) {
            Text(
                "No theme packs installed. Open the Store tab and choose Themes.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            packs.forEach { (id, pack) ->
                ThemePackRow(
                    pack = pack,
                    applied = id == active,
                    onApply = { page.actions.themePack(id) },
                    onRemove = { page.actions.removeThemePack(id) },
                )
            }
        }
    }
}

@Composable
private fun ThemePackRow(
    pack: ThemePack,
    applied: Boolean,
    onApply: () -> Unit,
    onRemove: () -> Unit,
) {
    val shape = RoundedCornerShape(pack.shape.cardRadius.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(themeColor(pack.colors.background), shape)
            .padding(start = 12.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = pack.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = themeColor(pack.colors.text),
            )
            Text(
                text = listOfNotNull(pack.author.takeIf { it.isNotBlank() }, "v${pack.version}").joinToString(" · "),
                fontSize = 10.sp,
                color = themeColor(pack.colors.textSecondary),
            )
            Spacer(Modifier.height(6.dp))
            // A live preview in the pack's own colors, not a separate styling system.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(themeColor(pack.colors.accent), RoundedCornerShape(pack.shape.buttonRadius.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("Aa", fontSize = 11.sp, color = themeColor(pack.colors.onAccent))
                }
                Spacer(Modifier.size(8.dp))
                Text(
                    text = pack.name,
                    fontSize = 11.sp,
                    color = themeColor(pack.colors.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (applied) {
            Text("Applied", fontSize = 11.sp, color = themeColor(pack.colors.textSecondary))
        } else {
            TextButton(onClick = onApply) { Text("Apply", color = themeColor(pack.colors.accent)) }
        }
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Default.Delete,
                contentDescription = "Remove ${pack.name}",
                tint = themeColor(pack.colors.textSecondary),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RefreshRateEntry(page: SettingsPage) {
    val modes = page.displayModes
    val options = remember(modes) { RefreshRates.options(modes) }
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Refresh rate", fontSize = 14.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            text = if (modes.isEmpty()) {
                "This device did not report any display modes, so Hub leaves the system setting alone."
            } else {
                "Hub asks the screen to run at this rate. Only rates this device reports are shown."
            },
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { mode ->
                FilterChip(
                    selected = mode == page.settings.refreshRate,
                    // A rate the panel cannot do is still selectable: it falls back to the closest
                    // supported mode instead of being a dead button.
                    onClick = { page.actions.refreshRate(mode) },
                    label = { Text(RefreshRates.label(mode, modes)) },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Saved choice: ${RefreshRates.label(page.settings.refreshRate, modes)}",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CachedListEntry(page: SettingsPage) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cached extensions", fontSize = 14.sp)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = page.actions.clearCached, enabled = page.cached.isNotEmpty()) {
                Text("Clear all")
            }
        }
        if (page.cached.isEmpty()) {
            Text(
                "Nothing is cached. An extension kept in cache stays loaded but paused.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "Sizes are measured when an extension is cached, so they are approximate.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp),
            )
            page.cached.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(entry.icon, fontSize = 20.sp)
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(entry.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "approx. ${formatBytes(entry.approxBytes)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(
                        onClick = { page.actions.removeCached(entry.id, entry.name) },
                        contentPadding = PaddingValues(horizontal = 8.dp),
                    ) {
                        Text("Remove from cache", fontSize = 12.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun CacheBehaviorEntry(page: SettingsPage) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Cache behavior per extension", fontSize = 14.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            "Ask shows the keep-or-close question when you leave. Always keeps it loaded, " +
                "Never closes it completely.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (page.extensions.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Nothing installed.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        page.extensions.forEach { extension ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(extension.icon, fontSize = 18.sp)
                Spacer(Modifier.size(8.dp))
                Text(extension.name, fontSize = 13.sp)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chosen = page.settings.cacheChoices[extension.id] ?: CacheBehavior.ASK
                CacheBehavior.entries.forEach { behavior ->
                    FilterChip(
                        selected = chosen == behavior,
                        onClick = { page.actions.cacheChoice(extension.id, behavior) },
                        label = { Text(behavior.label) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionOverviewEntry(page: SettingsPage) {
    Column {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text("Extension permissions", fontSize = 14.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                "Tap an extension to allow or deny each permission. Changes apply immediately: no reinstall.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (page.extensions.isEmpty()) {
            SettingRow(title = "Nothing installed", subtitle = "Add extensions from the home screen.") {}
        } else {
            page.extensions.forEach { extension ->
                val allowed = extension.permissions.mapNotNull { HubPermission.fromId(it) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { page.actions.managePermissions(extension) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(extension.icon, fontSize = 22.sp)
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(extension.name, fontSize = 14.sp)
                        Text(
                            text = if (allowed.isEmpty()) {
                                "No permissions allowed"
                            } else {
                                allowed.joinToString { it.title }
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (allowed.isEmpty()) "0" else "${allowed.size}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(
                        Icons.Default.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InstalledListEntry(page: SettingsPage) {
    Column {
        if (page.extensions.isEmpty()) {
            SettingRow(title = "Nothing installed", subtitle = "Add extensions from the home screen.") {}
        } else {
            page.extensions.forEach { extension ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(extension.icon, fontSize = 22.sp)
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(extension.name, fontSize = 14.sp)
                        Text(
                            text = "v${extension.version} · ${if (extension.enabled) "enabled" else "disabled"}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { page.actions.open(extension) }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Open ${extension.name}")
                    }
                    IconButton(onClick = { page.onAskUninstall(extension) }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Uninstall ${extension.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Disk used per extension, with one button for its cache and one for its saved data. The totals
 * come from the view model's last reading; the page refreshes them when it opens and after every
 * clear.
 */
@Composable
private fun StorageUsageEntry(page: SettingsPage) {
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Storage used", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Text(
                    text = "Installed code and data: ${formatBytes(page.installedBytes)} in total.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = page.actions.clearCache) { Text("Clear caches") }
        }
        if (page.extensions.isEmpty()) {
            Text(
                "Nothing installed",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp),
            )
            return@Column
        }
        val records = page.extensions.associateBy { it.id }
        val rows = storageRows(
            page.extensions.associate { it.id to (page.storageUsage[it.id] ?: StorageUsage()) },
        )
        rows.forEach { (id, usage) ->
            val extension = records[id] ?: return@forEach
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(extension.icon, fontSize = 20.sp)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(extension.name, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "data ${formatBytes(usage.dataBytes)} · cache ${formatBytes(usage.cacheBytes)}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { page.actions.clearExtensionCache(extension) },
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) { Text("Clear cache", fontSize = 11.sp) }
                TextButton(
                    onClick = { page.actions.clearExtensionData(extension) },
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) { Text("Clear data", fontSize = 11.sp) }
            }
        }
    }
}

// -------------------------------------------------------------------------------------------
// Small shared rows
// -------------------------------------------------------------------------------------------

@Composable
private fun RootStatusEntry(page: SettingsPage) {
    val check = page.rootCheck
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Root status", fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Text(
            text = check?.state?.headline() ?: "Not checked yet",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = if (check?.state == RootState.ALLOWED) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        check?.reason?.takeIf { it.isNotBlank() }?.let { reason ->
            Spacer(Modifier.height(2.dp))
            Text(reason, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        check?.state?.followUp()?.let { hint ->
            Spacer(Modifier.height(4.dp))
            Text(hint, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        if (page.rootChecking) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text("Waiting for your answer…", fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = page.actions.cancelRootCheck) { Text("Cancel") }
            }
        } else {
            Button(onClick = page.actions.checkRoot) {
                Text(if (check == null || check.state.canAskAgain()) "Check root" else "Check again")
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "This runs one harmless command (id) through su so your superuser app can show its " +
                    "request. It never turns on the switch above for you.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        RootManagerHint(page)
        RootCheckDetailsEntry(check)
    }
}

/**
 * Names the root manager Hub found and explains what to do next, because KernelSU, KernelSU
 * Next, SukiSU and APatch usually show no popup at all.
 */
@Composable
private fun RootManagerHint(page: SettingsPage) {
    val context = LocalContext.current
    val manager = page.rootManager ?: page.rootCheck?.details?.manager ?: return
    Spacer(Modifier.height(8.dp))
    Text(
        text = "Root manager: ${manager.name}",
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(2.dp))
    Text(
        text = if (manager.prompts) {
            "${manager.name} should show a popup when you tap Check root. If it does not, open " +
                "${manager.name}, go to Superuser and allow Hub."
        } else {
            "${manager.name} usually shows no popup. Open ${manager.name}, go to Superuser and " +
                "allow Hub with the button below."
        },
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val intent = remember(manager.packageName) {
        runCatching { context.packageManager.getLaunchIntentForPackage(manager.packageName) }.getOrNull()
    }
    if (intent != null) {
        Spacer(Modifier.height(4.dp))
        TextButton(
            onClick = {
                val opened = runCatching { context.startActivity(intent) }.isSuccess
                if (!opened) {
                    Toast.makeText(context, "Could not open ${manager.name}.", Toast.LENGTH_SHORT).show()
                }
            },
        ) {
            Text("Open ${manager.name}")
        }
    }
}

/** The collapsed Details section: what really ran, and Copy details for support. */
@Composable
private fun RootCheckDetailsEntry(check: RootCheck?) {
    val details = check?.details ?: return
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf(false) }
    Spacer(Modifier.height(4.dp))
    TextButton(onClick = { open = !open }) {
        Text(if (open) "Hide details" else "Details")
    }
    if (open) {
        // The error is already redacted in RootManager; max 500 chars keeps it readable.
        Text(
            text = rootCheckDetailsText(details),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = {
                val clipboard = context.getSystemService(ClipboardManager::class.java)
                clipboard?.setPrimaryClip(
                    ClipData.newPlainText("Hub root check", rootCheckDetailsText(details)),
                )
                Toast.makeText(context, "Details copied", Toast.LENGTH_SHORT).show()
            },
        ) {
            Text("Copy details")
        }
    }
}

@Composable
private fun AppUpdateNotificationEntry(page: SettingsPage) {
    val context = LocalContext.current
    // The switch has to show Android's answer, not just the saved preference: with notifications
    // blocked, a switch that reads ON promises something Hub cannot do.
    var allowed by remember { mutableStateOf(notificationsAllowed(context)) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        allowed = notificationsAllowed(context)
        page.actions.appUpdateNotifications(granted && allowed)
        if (!granted) {
            Toast.makeText(
                context,
                "Notifications are blocked for Hub in system settings.",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        // Coming back from the system page: only refresh what Android says now, don't save
        // the switch on. The switch reflects the user's choice, but Android's answer is the
        // ground truth for whether notifications can be posted.
        allowed = notificationsAllowed(context)
    }

    val wantsNotifications = page.settings.appUpdateNotifications && allowed
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Enable update notifications", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (allowed) {
                        "Shows one notification for each new Hub version, never repeated."
                    } else {
                        "Android has not allowed Hub to post notifications yet."
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = wantsNotifications,
                onCheckedChange = { enabled ->
                    if (!enabled) {
                        allowed = notificationsAllowed(context)
                        page.actions.appUpdateNotifications(false)
                    } else if (notificationsAllowed(context)) {
                        allowed = true
                        page.actions.appUpdateNotifications(true)
                    } else if (
                        Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        // Android 13+ asks once; a denial leaves the switch off (bug fix).
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        // Permission granted but the channel or app is blocked: only Android can fix it.
                        settingsLauncher.launch(notificationSettingsIntent(context))
                    }
                },
            )
        }
        if (!wantsNotifications) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { settingsLauncher.launch(notificationSettingsIntent(context)) }) {
                Text("Open system settings")
            }
        }
    }
}

@Composable
private fun UpdateDownloadControls(page: SettingsPage, update: AppUpdate) {
    val download = page.appDownload
    when {
        download.downloading -> {
            // The server's size wins when it sent one; the release asset size is the fallback.
            val total = if (download.total > 0) download.total else update.apkBytes
            val fraction = if (total > 0) {
                (download.downloaded.toFloat() / total).coerceIn(0f, 1f)
            } else {
                0f
            }
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildString {
                        append((fraction * 100).toInt())
                        append("% · ")
                        append(formatBytes(download.downloaded))
                        if (total > 0) {
                            append(" of ")
                            append(formatBytes(total))
                        }
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = page.actions.cancelAppDownload) { Text("Cancel") }
            }
        }

        download.ready -> {
            Button(onClick = page.actions.installAppUpdate) { Text("Install update") }
            Spacer(Modifier.height(4.dp))
            Text(
                "Checked against ${apkChecksSummary(update.apkDigest != null, update.apkBytes > 0)}. " +
                    "Android shows its own confirmation screen before anything is installed: " +
                    "tap Install update there to finish, and Hub never installs silently. If " +
                    "Android asks, allow Hub to install unknown apps and tap Install again.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        download.error != null -> {
            Text(download.error, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(6.dp))
            Button(onClick = page.actions.downloadAppUpdate, enabled = update.apkUrl != null) {
                Text("Try again")
            }
        }

        update.apkUrl != null -> {
            Button(onClick = page.actions.downloadAppUpdate) {
                Text(if (update.apkBytes > 0) "Download update (${formatBytes(update.apkBytes)})" else "Download update")
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Downloads the APK to Hub's cache, then opens Android's installer so you can approve it.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> Text(
            "That release has no APK attached. Open the release page to download it yourself.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppUpdateCheckEntry(page: SettingsPage) {
    val context = LocalContext.current
    val state = page.appUpdate
    val update = state.available
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Check for updates", fontSize = 14.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            "Hub compares this build with the latest GitHub release. Nothing is downloaded or installed automatically.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        when {
            state.checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.size(8.dp))
                Text("Checking GitHub…", fontSize = 13.sp)
            }

            update != null -> {
                Text(
                    "Version ${update.version} is available.",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
                if (update.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        update.notes,
                        fontSize = 11.sp,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(8.dp))
                UpdateDownloadControls(page = page, update = update)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { openRelease(context, update.releaseUrl) }) {
                        Text("Release page")
                    }
                    TextButton(onClick = page.actions.checkAppUpdate) { Text("Check again") }
                }
            }

            state.error != null -> {
                Text(
                    state.error,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = page.actions.checkAppUpdate) { Text("Try again") }
            }

            state.upToDate -> {
                Text("You are on the latest version.", fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = page.actions.checkAppUpdate) { Text("Check again") }
            }

            else -> Button(onClick = page.actions.checkAppUpdate) { Text("Check for updates") }
        }
    }
}

/** Android's own answer about whether Hub may post notifications, not the saved preference. */
private fun notificationsAllowed(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

private fun notificationSettingsIntent(context: Context): Intent =
    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)

/** Opens the release page; a device with no browser gets a message instead of a crash. */
private fun openRelease(context: android.content.Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
        Toast.makeText(context, "No app can open that link", Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun DiagnosticsEntry(page: SettingsPage) {
    val context = LocalContext.current
    val report = remember(page.extensions, page.rootLog) {
        DiagnosticsReport.build(
            environment = DiagnosticsReport.Environment(
                hubVersion = BuildConfig.VERSION_NAME,
                androidVersion = Build.VERSION.RELEASE,
                sdkInt = Build.VERSION.SDK_INT,
                abis = Build.SUPPORTED_ABIS.toList(),
            ),
            extensions = page.extensions,
            rootLog = page.rootLog,
        )
    }
    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Share diagnostics", fontSize = 14.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            "Creates a redacted text file and opens the system share/save dialog. Nothing is sent automatically.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            // Keep each export under its own name so a still-open share of an earlier report
            // cannot be overwritten by a later one. Clean up only files older than a week so a
            // recipient that still holds a URI keeps working.
            context.cacheDir.listFiles()
                ?.filter { it.name.startsWith("hub-diagnostics-") && it.name.endsWith(".txt") }
                ?.filter { it.lastModified() < System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000 }
                ?.forEach { it.delete() }
            val file = java.io.File(context.cacheDir, "hub-diagnostics-${System.currentTimeMillis()}.txt")
            if (runCatching { file.writeText(report) }.isFailure) {
                file.delete()
                Toast.makeText(context, "Could not export diagnostics", Toast.LENGTH_SHORT).show()
            } else {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file,
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Share diagnostics"))
            }
        }) { Text("Share diagnostics") }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String? = null,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        content()
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp)
            Spacer(Modifier.height(2.dp))
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private val CacheBehavior.label: String
    get() = when (this) {
        CacheBehavior.ASK -> "Ask"
        CacheBehavior.ALWAYS -> "Always cache"
        CacheBehavior.NEVER -> "Never cache"
    }

private val ThemeMode.label: String
    get() = when (this) {
        ThemeMode.SYSTEM -> "System"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }

private val HubPalette.label: String
    get() = when (this) {
        HubPalette.AURORA -> "Aurora"
        HubPalette.SUNSET -> "Sunset"
        HubPalette.VIOLET -> "Violet"
        HubPalette.OCEAN -> "Ocean"
    }

/** The color shown in the picker, matching each palette's primary accent. */
private val HubPalette.preview: Color
    get() = when (this) {
        HubPalette.AURORA -> Color(0xFF7CE7C4)
        HubPalette.SUNSET -> Color(0xFFFFB59B)
        HubPalette.VIOLET -> Color(0xFFD3BBFF)
        HubPalette.OCEAN -> Color(0xFF8FD0FF)
    }

/** One core icon per category; material-icons-core has no palette icon, so pencil/refresh stand in. */
private fun SettingsCategory.icon(): ImageVector = when (this) {
    SettingsCategory.APPEARANCE -> Icons.Default.Create
    SettingsCategory.DISPLAY -> Icons.Default.Refresh
    SettingsCategory.CACHE -> Icons.Default.List
    SettingsCategory.NETWORK -> Icons.Default.Lock
    SettingsCategory.EXTENSIONS -> Icons.Default.Warning
    SettingsCategory.PERMISSIONS -> Icons.Default.CheckCircle
    SettingsCategory.SECURITY -> Icons.Default.Lock
    SettingsCategory.ADVANCED -> Icons.Default.List
    SettingsCategory.UPDATER -> Icons.Default.Refresh
    SettingsCategory.ABOUT -> Icons.Default.Info
}

@Composable
private fun TextEditDialog(
    title: String,
    initial: String,
    label: String,
    secret: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(label) },
                    singleLine = true,
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Leave empty to use the default.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { Button(onClick = { onSave(value) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
