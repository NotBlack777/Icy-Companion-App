package dev.hub.app.ui

import dev.hub.app.ui.theme.*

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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import dev.hub.app.data.LockTimeout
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
import dev.hub.app.theme.ButtonTokens
import dev.hub.app.theme.CardTokens
import dev.hub.app.theme.EffectSpec
import dev.hub.app.theme.EffectTypes
import dev.hub.app.theme.RadiusTokens
import dev.hub.app.theme.SpacingTokens
import dev.hub.app.theme.ThemeBorder
import dev.hub.app.theme.ThemeColors
import dev.hub.app.theme.ThemePack
import dev.hub.app.theme.ThemeShape
import dev.hub.app.theme.ThemeTokens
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
                    // Advanced switches live on the Advanced page only, so a search hit opens
                    // that page instead of a category page that no longer shows them.
                    openCategoryId = if (entry.advanced) SettingsCategory.ADVANCED.name else entry.category.name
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
        HubDialog(
            onDismissRequest = { logDialog = false },
            title = { Text("Root commands") },
            text = {
                if (rootLog.isEmpty()) {
                    Text("No extension has run a root command.", fontSize = hubSp(13))
                } else {
                    LazyColumn(Modifier.heightIn(max = hubDp(380))) {
                        items(rootLog, key = { "${it.timestamp}:${it.extensionId}:${it.exitCode}" }) { entry ->
                            Column(Modifier.padding(vertical = hubDp(6))) {
                                Text(
                                    text = "${entry.extensionName} · exit ${entry.exitCode}",
                                    fontSize = hubSp(12),
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = entry.argv.joinToString(" "),
                                    fontSize = hubSp(11),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = formatTime(entry.timestamp),
                                    fontSize = hubSp(10),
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
                        HubTextButton(onClick = {
                            actions.clearRootLog()
                            logDialog = false
                        }) { Text("Clear") }
                    }
                    HubTextButton(onClick = { logDialog = false }) { Text("Close") }
                }
            },
        )
    }

    uninstallFor?.let { extension ->
        HubDialog(
            onDismissRequest = { uninstallFor = null },
            title = { Text("Uninstall ${extension.name}?") },
            text = { Text("The plugin code and its private storage are deleted.") },
            confirmButton = {
                HubTextButton(onClick = {
                    uninstallFor = null
                    actions.uninstall(extension)
                }) { Text("Uninstall", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                HubTextButton(onClick = { uninstallFor = null }) { Text("Cancel") }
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

    Column(Modifier.fillMaxSize().padding(horizontal = hubDp(16))) {
        Spacer(Modifier.height(hubDp(10)))
        Text("Settings", fontSize = hubSp(30), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(hubDp(10)))
        HubTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search settings") },
            leadingIcon = { HubIcon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    HubIconButton(onClick = { onQueryChange("") }) {
                        HubIcon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(hubDp(14)),
        )
        Spacer(Modifier.height(hubDp(12)))

        when {
            query.isBlank() -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = hubDp(120)),
                verticalArrangement = Arrangement.spacedBy(hubDp(8)),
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
                fontSize = hubSp(13),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = hubDp(20)),
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = hubDp(120)),
                verticalArrangement = Arrangement.spacedBy(hubDp(8)),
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
    HubCard(
        modifier = Modifier.fillMaxWidth().clickable(
            role = Role.Button,
            onClickLabel = "Open ${category.title}",
            onClick = onClick,
        ),
        shape = RoundedCornerShape(hubDp(16)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            // Explicit: a container color with alpha would otherwise leave the text uncoloured.
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = hubDp(14), vertical = hubDp(12)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(hubDp(40))
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                HubIcon(
                    imageVector = category.icon(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(hubDp(20)),
                )
            }
            Spacer(Modifier.size(hubDp(12)))
            Column(Modifier.weight(1f)) {
                Text(category.title, fontSize = hubSp(15), fontWeight = FontWeight.SemiBold)
                Text(
                    text = category.subtitle,
                    fontSize = hubSp(11),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HubIcon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(hubDp(20)),
            )
        }
    }
}

@Composable
private fun SearchResultRow(entry: SettingEntry, onClick: () -> Unit) {
    HubCard(
        modifier = Modifier.fillMaxWidth().clickable(
            role = Role.Button,
            onClickLabel = "Open ${entry.title}",
            onClick = onClick,
        ),
        shape = RoundedCornerShape(hubDp(16)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = hubDp(14), vertical = hubDp(12)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(entry.title, fontSize = hubSp(14), fontWeight = FontWeight.Medium)
                Text(
                    text = entry.category.title,
                    fontSize = hubSp(11),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            HubIcon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(hubDp(20)),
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
    val rows = remember(category, page.settings.advancedMode) {
        SettingsCatalog.rows(category, page.settings.advancedMode)
    }
    val listState = rememberLazyListState()

    // A search result jumps here: scroll to the card, let the tint fade, then forget the focus so
    // coming back to this page later does not scroll again.
    LaunchedEffect(focusId) {
        if (focusId.isBlank()) return@LaunchedEffect
        val index = rows.indexOfFirst { it.entry.id == focusId }
        if (index >= 0) listState.scrollToItem(index)
        delay(1_500)
        onFocusShown()
    }

    Column(Modifier.fillMaxSize()) {
        // The same top bar as Add extension and the benchmark screen, so the back arrow and title
        // line up on every pushed page instead of being hand-placed.
        HubTopBar(
            title = category.title,
            onBack = onBack,
            modifier = Modifier.fillMaxWidth(),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = hubDp(16), end = hubDp(16), top = hubDp(2), bottom = hubDp(120)),
            verticalArrangement = Arrangement.spacedBy(hubDp(8)),
        ) {
            itemsIndexed(rows, key = { _, row -> row.entry.id }, contentType = { _, row ->
                if (row.heading != null) "group+setting" else "setting"
            }) { _, row ->
                Column(Modifier.fillMaxWidth()) {
                    row.heading?.let { heading ->
                        Text(
                            text = heading,
                            fontSize = hubSp(12),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = hubDp(4), top = hubDp(10), bottom = hubDp(6)),
                        )
                    }
                    SettingsCard(highlighted = row.entry.id == focusId) {
                        EntryContent(entry = row.entry, page = page)
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(highlighted: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val shape = LocalHubCardShape.current
    HubCard(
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
        "appearance.custom" -> ThemeCustomizerEntry(page)
        "appearance.backdrop" -> SwitchRow(
            title = "Ambient background",
            subtitle = "Slow glows or theme-pack effects behind the screens. Turn off to save battery.",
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
            HubTextButton(onClick = page.onEditStoreUrl) { Text("Edit") }
        }

        "network.token" -> SettingRow(
            title = "GitHub token",
            subtitle = if (page.settings.githubToken.isBlank()) {
                "not set (60 requests/hour)"
            } else {
                "saved (5000 requests/hour)"
            },
        ) {
            HubTextButton(onClick = page.onEditToken) { Text("Edit") }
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
            subtitle = "Reinstall the 10 built-in extensions (Compass, 2048, Calculator, Notes and more) if you removed some.",
        ) {
            HubTextButton(onClick = page.actions.restoreSamples) { Text("Restore") }
        }

        // Off / whole app / only root extensions. Android's own lock screen does the checking.
        "security.lock" -> Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
            Text("Lock Hub", fontSize = hubSp(14), fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(hubDp(2)))
            Text(
                text = page.settings.appLock.description,
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(hubDp(8)))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
                AppLockScope.entries.forEach { scope ->
                    HubFilterChip(
                        selected = page.settings.appLock == scope,
                        onClick = { page.actions.appLock(scope) },
                        label = { Text(scope.label) },
                    )
                }
            }
            if (page.settings.appLock != AppLockScope.OFF) {
                Spacer(Modifier.height(hubDp(6)))
                Text(
                    text = "Hub uses your phone's own lock screen, so no PIN is stored in Hub.",
                    fontSize = hubSp(10),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        "security.lock-timeout" -> Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
            Text("Lock again after leaving", fontSize = hubSp(14), fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(hubDp(2)))
            Text(
                text = if (page.settings.appLock == AppLockScope.OFF) {
                    "Turn on Lock Hub above to choose when the lock comes back."
                } else {
                    "Hub asks for your phone's lock again ${page.settings.appLockTimeout.description}."
                },
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (page.settings.appLock != AppLockScope.OFF) {
                Spacer(Modifier.height(hubDp(8)))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
                    LockTimeout.entries.forEach { timeout ->
                        HubFilterChip(
                            selected = page.settings.appLockTimeout == timeout,
                            onClick = { page.actions.lockTimeout(timeout) },
                            label = { Text(timeout.label) },
                        )
                    }
                }
            }
        }

        "security.backup" -> BackupEntry(page)

        // One tap that closes and denies everything, without uninstalling a thing.
        "security.panic" -> SettingRow(
            title = "Disable all permissions & drop cache",
            subtitle = "Closes every cached extension, revokes every extension permission and turns off " +
                "Allow root. Nothing is uninstalled.",
        ) {
            HubTextButton(onClick = page.actions.panicSwitch) {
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
            HubTextButton(onClick = page.onShowRootLog) { Text("View") }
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

        "updater.beta" -> SwitchRow(
            title = "Include beta and debug builds",
            subtitle = "When on, Check for updates also looks at GitHub pre-releases (beta and debug builds) and picks the newest one above this version.",
            checked = page.settings.appUpdateBeta,
            onCheckedChange = page.actions.appUpdateBeta,
        )

        "updater.check" -> AppUpdateCheckEntry(page)

        "permissions.manage" -> PermissionOverviewEntry(page)

        "security.developer" -> SwitchRow(
            title = "Developer mode: allow unsigned local installs",
            subtitle = "Lets you install a release without extension.sig while testing. An installed " +
                "extension stays pinned to its publisher key.",
            checked = page.settings.developerMode,
            onCheckedChange = page.actions.developerMode,
        )

        "security.rust-mode" -> SwitchRow(
            title = "Rust mode",
            subtitle = if (dev.hub.app.rust.RustBridge.loaded) {
                "Uses Rust for file hashing, store search and effect simulation. Off keeps the Kotlin paths."
            } else {
                "The native library is not available in this build; Kotlin is used."
            },
            checked = page.settings.rustMode,
            onCheckedChange = page.actions.rustMode,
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

        "about.uicheck" -> SettingRow(
            title = "Check UI",
            subtitle = "Checks screen size, font size, contrast, effects and app lock for this device. Creates a report you can share. Run benchmarks from the same screen.",
        ) {
            HubTextButton(onClick = page.actions.openUiCheck) { Text("Open") }
        }

        "about.diagnostics" -> DiagnosticsEntry(page)
        "about.benchmarks" -> SettingRow(
            title = "Run benchmarks",
            subtitle = "Startup, frame time, store search, file hashing and effect simulation.",
        ) {
            HubTextButton(onClick = page.actions.openBenchmark) { Text("Open") }
        }

        "about.plugins" -> Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
            Text("How plugins run", fontSize = hubSp(14))
            Spacer(Modifier.height(hubDp(2)))
            Text(
                text = "Extensions are native code loaded from app-private storage with " +
                    "DexClassLoader. Hub keeps no WebView and no sandbox.",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // A card with no matching content can only appear if the catalog and this list disagree;
        // the title keeps the page readable instead of leaving a blank card.
        else -> Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
            Text(entry.title, fontSize = hubSp(14))
        }
    }
}

// -------------------------------------------------------------------------------------------
// Individual settings
// -------------------------------------------------------------------------------------------

@Composable
private fun ThemeEntry(page: SettingsPage) {
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Text("Theme", fontSize = hubSp(14))
        Spacer(Modifier.height(hubDp(2)))
        Text(
            "Follow the system, or force light or dark.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(hubDp(8)))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
            ThemeMode.entries.forEach { mode ->
                HubFilterChip(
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
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Text("Palette", fontSize = hubSp(14))
        Spacer(Modifier.height(hubDp(2)))
        Text(
            "Accent colors used across Hub and its extensions.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(hubDp(8)))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
            HubPalette.entries.forEach { palette ->
                HubFilterChip(
                    selected = palette == page.settings.palette,
                    onClick = { page.actions.palette(palette) },
                    label = { Text(palette.label) },
                    leadingIcon = {
                        Box(Modifier.size(hubDp(12)).background(palette.preview, CircleShape))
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
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Theme packs", fontSize = hubSp(14))
            Spacer(Modifier.weight(1f))
            HubTextButton(onClick = { page.actions.resetTheme() }) {
                Text("Reset to default")
            }
        }
        Spacer(Modifier.height(hubDp(2)))
        Text(
            "Installed from the Store. A theme pack overrides the palette while it is applied.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(hubDp(8)))
        if (packs.isEmpty()) {
            Text(
                "No theme packs installed. Open the Store tab and choose Themes.",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@Column
        }
        Column(verticalArrangement = Arrangement.spacedBy(hubDp(8))) {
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
            .padding(start = hubDp(12), top = hubDp(10), end = hubDp(4), bottom = hubDp(10)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = pack.name,
                fontSize = hubSp(14),
                fontWeight = FontWeight.SemiBold,
                color = themeColor(pack.colors.text),
            )
            Text(
                text = listOfNotNull(pack.author.takeIf { it.isNotBlank() }, "v${pack.version}").joinToString(" · "),
                fontSize = hubSp(10),
                color = themeColor(pack.colors.textSecondary),
            )
            Spacer(Modifier.height(hubDp(6)))
            // A live preview in the pack's own colors, not a separate styling system.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(themeColor(pack.colors.accent), RoundedCornerShape(pack.shape.buttonRadius.dp))
                        .padding(horizontal = hubDp(10), vertical = hubDp(4)),
                ) {
                    Text("Aa", fontSize = hubSp(11), color = themeColor(pack.colors.onAccent))
                }
                Spacer(Modifier.size(hubDp(8)))
                Text(
                    text = pack.name,
                    fontSize = hubSp(11),
                    color = themeColor(pack.colors.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Same button footprint for both states so the row height and the delete icon line up.
        if (applied) {
            HubOutlinedButton(onClick = {}, enabled = false) { Text("Applied") }
        } else {
            HubOutlinedButton(onClick = onApply) { Text("Apply", color = themeColor(pack.colors.accent)) }
        }
        HubIconButton(onClick = onRemove) {
            HubIcon(
                Icons.Default.Delete,
                contentDescription = "Remove ${pack.name}",
                tint = themeColor(pack.colors.textSecondary),
                modifier = Modifier.size(hubDp(20)),
            )
        }
    }
}

private fun initialThemeDraft(settings: HubSettings): ThemePack {
    val active = settings.activeThemePack
    if (active != null) {
        // Keep the chosen look, but let colors derive from the base colors again so editing one
        // color cannot collide with old derived token colors that were saved with the pack.
        return ThemePack(
            name = "Custom",
            author = "You",
            version = "1.0.0",
            dark = active.dark,
            format = 2,
            colors = active.colors,
            shape = active.shape,
            border = active.border,
            tokens = ThemeTokens(
                typography = active.tokens.typography,
                spacing = SpacingTokens(scale = active.tokens.spacing.scale),
                card = CardTokens(radius = active.shape.cardRadius, borderWidth = active.border.width),
                button = ButtonTokens(radius = active.shape.buttonRadius),
                radius = RadiusTokens(card = active.shape.cardRadius, button = active.shape.buttonRadius),
            ),
            effects = active.effects,
        )
    }
    return ThemePack(
        name = "Custom",
        author = "You",
        version = "1.0.0",
        dark = true,
        format = 2,
        colors = ThemeColors(
            background = "#0A1020",
            surface = "#111A2E",
            card = "#16213A",
            text = "#E6ECF7",
            textSecondary = "#A3B2CC",
            accent = "#6FA8FF",
            onAccent = "#06121F",
        ),
        shape = ThemeShape(cardRadius = 16, buttonRadius = 12),
        border = ThemeBorder(width = 1),
        tokens = ThemeTokens(
            card = CardTokens(radius = 16, borderWidth = 1),
            button = ButtonTokens(radius = 12),
            radius = RadiusTokens(card = 16, button = 12),
        ),
    )
}

/**
 * The in-app theme builder: colors, corners, border, font, text and spacing size, plus up to three
 * background effect layers. Saving runs the same validator as Store packs, so a bad color or a
 * low-contrast pair is refused with a plain reason instead of breaking the screens.
 */
@Composable
private fun ThemeCustomizerEntry(page: SettingsPage) {
    var draft by remember(page.settings.activeThemePackId) {
        mutableStateOf(initialThemeDraft(page.settings))
    }

    fun setCardRadius(radius: Int) {
        draft = draft.copy(
            shape = draft.shape.copy(cardRadius = radius),
            tokens = draft.tokens.copy(
                card = draft.tokens.card.copy(radius = radius),
                radius = draft.tokens.radius.copy(card = radius),
            ),
        )
    }
    fun setButtonRadius(radius: Int) {
        draft = draft.copy(
            shape = draft.shape.copy(buttonRadius = radius),
            tokens = draft.tokens.copy(
                button = draft.tokens.button.copy(radius = radius),
                radius = draft.tokens.radius.copy(button = radius),
            ),
        )
    }
    fun setBorderWidth(width: Int) {
        draft = draft.copy(
            border = draft.border.copy(width = width),
            tokens = draft.tokens.copy(card = draft.tokens.card.copy(borderWidth = width)),
        )
    }
    fun setEffect(index: Int, updated: EffectSpec) {
        draft = draft.copy(
            effects = draft.effects.mapIndexed { i, effect -> if (i == index) updated else effect },
        )
    }

    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Customize theme", fontSize = hubSp(14), fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            HubTextButton(onClick = { page.actions.resetTheme() }) { Text("Reset to default") }
        }
        Spacer(Modifier.height(hubDp(2)))
        Text(
            "Build your own theme: colors, corners, border, font, text and spacing size, and up to 3 background effects. Save to apply it everywhere; extensions follow it too.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text("Base", fontSize = hubSp(12), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = hubDp(12)))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
            listOf(true to "Dark", false to "Light").forEach { (dark, label) ->
                HubFilterChip(
                    selected = draft.dark == dark,
                    onClick = { draft = draft.copy(dark = dark) },
                    label = { Text(label) },
                )
            }
        }

        Text("Colors", fontSize = hubSp(12), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = hubDp(12)))
        ColorField("Background", draft.colors.background) { value ->
            draft = draft.copy(colors = draft.colors.copy(background = value))
        }
        ColorField("Surface", draft.colors.surface) { value ->
            draft = draft.copy(colors = draft.colors.copy(surface = value))
        }
        ColorField("Card", draft.colors.card) { value ->
            draft = draft.copy(colors = draft.colors.copy(card = value))
        }
        ColorField("Text", draft.colors.text) { value ->
            draft = draft.copy(colors = draft.colors.copy(text = value))
        }
        ColorField("Secondary text", draft.colors.textSecondary) { value ->
            draft = draft.copy(colors = draft.colors.copy(textSecondary = value))
        }
        ColorField("Accent", draft.colors.accent) { value ->
            draft = draft.copy(colors = draft.colors.copy(accent = value))
        }
        ColorField("Text on accent", draft.colors.onAccent) { value ->
            draft = draft.copy(colors = draft.colors.copy(onAccent = value))
        }

        Text("Shape", fontSize = hubSp(12), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = hubDp(12)))
        SliderRow("Card corners", "${draft.shape.cardRadius} dp", draft.shape.cardRadius.toFloat(), 0f..32f, steps = 31) { value ->
            setCardRadius(value.toInt())
        }
        SliderRow("Button corners", "${draft.shape.buttonRadius} dp", draft.shape.buttonRadius.toFloat(), 0f..32f, steps = 31) { value ->
            setButtonRadius(value.toInt())
        }
        SliderRow("Card border", "${draft.border.width} dp", draft.border.width.toFloat(), 0f..4f, steps = 3) { value ->
            setBorderWidth(value.toInt())
        }

        Text("Font and sizes", fontSize = hubSp(12), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = hubDp(12)))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
            listOf("default", "sans", "serif", "mono", "cursive").forEach { font ->
                HubFilterChip(
                    selected = draft.tokens.typography.font.equals(font, ignoreCase = true),
                    onClick = {
                        draft = draft.copy(
                            tokens = draft.tokens.copy(
                                typography = draft.tokens.typography.copy(font = font),
                            ),
                        )
                    },
                    label = { Text(font) },
                )
            }
        }
        SliderRow("Text size", "%.2f×".format(draft.tokens.typography.scale), draft.tokens.typography.scale, 0.7f..1.6f, steps = 8) { value ->
            draft = draft.copy(
                tokens = draft.tokens.copy(
                    typography = draft.tokens.typography.copy(scale = value),
                ),
            )
        }
        SliderRow("Spacing", "%.2f×".format(draft.tokens.spacing.scale), draft.tokens.spacing.scale, 0.7f..1.5f, steps = 7) { value ->
            draft = draft.copy(
                tokens = draft.tokens.copy(
                    spacing = draft.tokens.spacing.copy(scale = value),
                ),
            )
        }

        Text("Background effects", fontSize = hubSp(12), fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = hubDp(12)))
        Text(
            "Up to ${EffectTypes.MAX_LAYERS} layers, drawn by Hub behind every screen. The Ambient background switch turns them off.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        draft.effects.forEachIndexed { index, effect ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = hubDp(10))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(hubDp(12)))
                    .padding(hubDp(10)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Layer ${index + 1}: ${effect.type}",
                        fontSize = hubSp(12),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    HubTextButton(
                        onClick = {
                            draft = draft.copy(effects = draft.effects.filterIndexed { i, _ -> i != index })
                        },
                    ) { Text("Remove") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(6))) {
                    EffectTypes.ALL.sorted().forEach { type ->
                        HubFilterChip(
                            selected = effect.type == type,
                            onClick = { setEffect(index, effect.copy(type = type)) },
                            label = { Text(type) },
                        )
                    }
                }
                ColorField("Effect color (empty = accent)", effect.color) { value ->
                    setEffect(index, effect.copy(color = value))
                }
                SliderRow("Speed", "%.1f".format(effect.speed), effect.speed, 0f..EffectTypes.SPEED_MAX, steps = 5) { value ->
                    setEffect(index, effect.copy(speed = value))
                }
                SliderRow("Density", "%.2f".format(effect.density), effect.density, 0f..EffectTypes.DENSITY_MAX) { value ->
                    setEffect(index, effect.copy(density = value))
                }
                SliderRow("Opacity", "%.2f".format(effect.opacity), effect.opacity, 0f..EffectTypes.OPACITY_MAX) { value ->
                    setEffect(index, effect.copy(opacity = value))
                }
            }
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(hubDp(8)),
            modifier = Modifier.padding(top = hubDp(10)),
        ) {
            HubOutlinedButton(
                onClick = {
                    draft = draft.copy(
                        effects = draft.effects + EffectSpec(type = EffectTypes.AURORA, opacity = 0.35f),
                    )
                },
                enabled = draft.effects.size < EffectTypes.MAX_LAYERS,
            ) { Text("Add effect") }
            HubButton(onClick = { page.actions.saveCustomTheme(draft) }) { Text("Save and apply") }
        }
    }
}

@Composable
private fun ColorField(label: String, value: String, onChange: (String) -> Unit) {
    HubTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().padding(top = hubDp(6)),
        label = { Text(label) },
        singleLine = true,
    )
}

@Composable
private fun SliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(top = hubDp(8))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = hubSp(12), modifier = Modifier.weight(1f))
            Text(valueLabel, fontSize = hubSp(11), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        HubSlider(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            valueRange = range,
            steps = steps,
        )
    }
}

@Composable
private fun RefreshRateEntry(page: SettingsPage) {
    val modes = page.displayModes
    val options = remember(modes) { RefreshRates.options(modes) }
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Text("Refresh rate", fontSize = hubSp(14))
        Spacer(Modifier.height(hubDp(2)))
        Text(
            text = if (modes.isEmpty()) {
                "This device did not report any display modes, so Hub leaves the system setting alone."
            } else {
                "Hub asks the screen to run at this rate. Only rates this device reports are shown."
            },
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(hubDp(8)))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
            options.forEach { mode ->
                HubFilterChip(
                    selected = mode == page.settings.refreshRate,
                    // A rate the panel cannot do is still selectable: it falls back to the closest
                    // supported mode instead of being a dead button.
                    onClick = { page.actions.refreshRate(mode) },
                    label = { Text(RefreshRates.label(mode, modes)) },
                )
            }
        }
        Spacer(Modifier.height(hubDp(6)))
        Text(
            text = "Saved choice: ${RefreshRates.label(page.settings.refreshRate, modes)}",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CachedListEntry(page: SettingsPage) {
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cached extensions", fontSize = hubSp(14))
            Spacer(Modifier.weight(1f))
            HubTextButton(onClick = page.actions.clearCached, enabled = page.cached.isNotEmpty()) {
                Text("Clear all")
            }
        }
        if (page.cached.isEmpty()) {
            Text(
                "Nothing is cached. An extension kept in cache stays loaded but paused.",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "Sizes are measured when an extension is cached, so they are approximate.",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = hubDp(2)),
            )
            page.cached.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = hubDp(6)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(entry.icon, fontSize = hubSp(20))
                    Spacer(Modifier.size(hubDp(10)))
                    Column(Modifier.weight(1f)) {
                        Text(entry.name, fontSize = hubSp(13), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "approx. ${formatBytes(entry.approxBytes)}",
                            fontSize = hubSp(11),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HubTextButton(
                        onClick = { page.actions.removeCached(entry.id, entry.name) },
                        contentPadding = PaddingValues(horizontal = hubDp(8)),
                    ) {
                        Text("Remove from cache", fontSize = hubSp(12), maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun CacheBehaviorEntry(page: SettingsPage) {
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Text("Cache behavior per extension", fontSize = hubSp(14))
        Spacer(Modifier.height(hubDp(2)))
        Text(
            "Ask shows the keep-or-close question when you leave. Always keeps it loaded, " +
                "Never closes it completely.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (page.extensions.isEmpty()) {
            Spacer(Modifier.height(hubDp(6)))
            Text(
                "Nothing installed.",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        page.extensions.forEach { extension ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = hubDp(10)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(extension.icon, fontSize = hubSp(18))
                Spacer(Modifier.size(hubDp(8)))
                Text(extension.name, fontSize = hubSp(13))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
                val chosen = page.settings.cacheChoices[extension.id] ?: CacheBehavior.ASK
                CacheBehavior.entries.forEach { behavior ->
                    HubFilterChip(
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
        Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
            Text("Extension permissions", fontSize = hubSp(14))
            Spacer(Modifier.height(hubDp(2)))
            Text(
                "Tap an extension to allow or deny each permission. Changes apply immediately: no reinstall.",
                fontSize = hubSp(11),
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
                        .clickable(
                            role = Role.Button,
                            onClickLabel = "Manage permissions for ${extension.name}",
                            onClick = { page.actions.managePermissions(extension) },
                        )
                        .padding(horizontal = hubDp(14), vertical = hubDp(10)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(extension.icon, fontSize = hubSp(22))
                    Spacer(Modifier.size(hubDp(10)))
                    Column(Modifier.weight(1f)) {
                        Text(extension.name, fontSize = hubSp(14))
                        Text(
                            text = if (allowed.isEmpty()) {
                                "No permissions allowed"
                            } else {
                                allowed.joinToString { it.title }
                            },
                            fontSize = hubSp(11),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (allowed.isEmpty()) "0" else "${allowed.size}",
                        fontSize = hubSp(11),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HubIcon(
                        Icons.Default.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(hubDp(20)),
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
                    modifier = Modifier.fillMaxWidth().padding(horizontal = hubDp(14), vertical = hubDp(10)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(extension.icon, fontSize = hubSp(22))
                    Spacer(Modifier.size(hubDp(10)))
                    Column(Modifier.weight(1f)) {
                        Text(extension.name, fontSize = hubSp(14))
                        Text(
                            text = "v${extension.version} · ${if (extension.enabled) "enabled" else "disabled"}",
                            fontSize = hubSp(11),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HubIconButton(onClick = { page.actions.open(extension) }) {
                        HubIcon(Icons.Default.PlayArrow, contentDescription = "Open ${extension.name}")
                    }
                    HubIconButton(onClick = { page.onAskUninstall(extension) }) {
                        HubIcon(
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
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Storage used", fontSize = hubSp(14), fontWeight = FontWeight.Medium)
                Text(
                    text = "Installed code and data: ${formatBytes(page.installedBytes)} in total.",
                    fontSize = hubSp(11),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HubTextButton(onClick = page.actions.clearCache) { Text("Clear caches") }
        }
        if (page.extensions.isEmpty()) {
            Text(
                "Nothing installed",
                fontSize = hubSp(12),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = hubDp(6)),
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
                modifier = Modifier.fillMaxWidth().padding(top = hubDp(8)),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(extension.icon, fontSize = hubSp(20))
                Spacer(Modifier.size(hubDp(10)))
                Column(Modifier.weight(1f)) {
                    Text(extension.name, fontSize = hubSp(13), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "data ${formatBytes(usage.dataBytes)} · cache ${formatBytes(usage.cacheBytes)}",
                        fontSize = hubSp(10),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HubTextButton(
                    onClick = { page.actions.clearExtensionCache(extension) },
                    contentPadding = PaddingValues(horizontal = hubDp(6)),
                ) { Text("Clear cache", fontSize = hubSp(11)) }
                HubTextButton(
                    onClick = { page.actions.clearExtensionData(extension) },
                    contentPadding = PaddingValues(horizontal = hubDp(6)),
                ) { Text("Clear data", fontSize = hubSp(11)) }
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
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Text("Root status", fontSize = hubSp(14), fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(hubDp(2)))
        Text(
            text = check?.state?.headline() ?: "Not checked yet",
            fontSize = hubSp(13),
            fontWeight = FontWeight.Medium,
            color = if (check?.state == RootState.ALLOWED) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        check?.reason?.takeIf { it.isNotBlank() }?.let { reason ->
            Spacer(Modifier.height(hubDp(2)))
            Text(reason, fontSize = hubSp(11), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        check?.state?.followUp()?.let { hint ->
            Spacer(Modifier.height(hubDp(4)))
            Text(hint, fontSize = hubSp(11), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(hubDp(8)))
        if (page.rootChecking) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HubCircularProgress(modifier = Modifier.size(hubDp(16)), strokeWidth = hubDp(2))
                Spacer(Modifier.size(hubDp(8)))
                Text("Waiting for your answer…", fontSize = hubSp(12), modifier = Modifier.weight(1f))
                HubTextButton(onClick = page.actions.cancelRootCheck) { Text("Cancel") }
            }
        } else {
            HubButton(onClick = page.actions.checkRoot) {
                Text(if (check == null || check.state.canAskAgain()) "Check root" else "Check again")
            }
            Spacer(Modifier.height(hubDp(4)))
            Text(
                "This runs one harmless command (id) through su so your superuser app can show its " +
                    "request. It never turns on the switch above for you.",
                fontSize = hubSp(11),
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
    Spacer(Modifier.height(hubDp(8)))
    Text(
        text = "Root manager: ${manager.name}",
        fontSize = hubSp(12),
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurface,
    )
    Spacer(Modifier.height(hubDp(2)))
    Text(
        text = if (manager.prompts) {
            "${manager.name} should show a popup when you tap Check root. If it does not, open " +
                "${manager.name}, go to Superuser and allow Hub."
        } else {
            "${manager.name} usually shows no popup. Open ${manager.name}, go to Superuser and " +
                "allow Hub with the button below."
        },
        fontSize = hubSp(11),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val intent = remember(manager.packageName) {
        runCatching { context.packageManager.getLaunchIntentForPackage(manager.packageName) }.getOrNull()
    }
    if (intent != null) {
        Spacer(Modifier.height(hubDp(4)))
        HubTextButton(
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
    Spacer(Modifier.height(hubDp(4)))
    HubTextButton(onClick = { open = !open }) {
        Text(if (open) "Hide details" else "Details")
    }
    if (open) {
        // The error is already redacted in RootManager; max 500 chars keeps it readable.
        Text(
            text = rootCheckDetailsText(details),
            fontSize = hubSp(11),
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HubTextButton(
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
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Enable update notifications", fontSize = hubSp(14), fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(hubDp(2)))
                Text(
                    text = if (allowed) {
                        "Shows one notification for each new Hub version, never repeated."
                    } else {
                        "Android has not allowed Hub to post notifications yet."
                    },
                    fontSize = hubSp(11),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HubSwitch(
                checked = wantsNotifications,
                modifier = Modifier.semantics { contentDescription = "Update notifications" },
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
            Spacer(Modifier.height(hubDp(4)))
            HubTextButton(onClick = { settingsLauncher.launch(notificationSettingsIntent(context)) }) {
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
            HubLinearProgress(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(hubDp(4)))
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
                    fontSize = hubSp(11),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                HubTextButton(onClick = page.actions.cancelAppDownload) { Text("Cancel") }
            }
        }

        download.ready -> {
            HubButton(onClick = page.actions.installAppUpdate) { Text("Install update") }
            Spacer(Modifier.height(hubDp(4)))
            Text(
                "Checked against ${apkChecksSummary(update.apkDigest != null, update.apkBytes > 0)}. " +
                    "Android shows its own confirmation screen before anything is installed: " +
                    "tap Install update there to finish, and Hub never installs silently. If " +
                    "Android asks, allow Hub to install unknown apps and tap Install again.",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        download.error != null -> {
            Text(download.error, fontSize = hubSp(12), color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(hubDp(6)))
            HubButton(onClick = page.actions.downloadAppUpdate, enabled = update.apkUrl != null) {
                Text("Try again")
            }
        }

        update.apkUrl != null -> {
            HubButton(onClick = page.actions.downloadAppUpdate) {
                Text(if (update.apkBytes > 0) "Download update (${formatBytes(update.apkBytes)})" else "Download update")
            }
            Spacer(Modifier.height(hubDp(4)))
            Text(
                "Downloads the APK to Hub's cache, then opens Android's installer so you can approve it.",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> Text(
            "That release has no APK attached. Open the release page to download it yourself.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppUpdateCheckEntry(page: SettingsPage) {
    val context = LocalContext.current
    val state = page.appUpdate
    val update = state.available
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Text("Check for updates", fontSize = hubSp(14))
        Spacer(Modifier.height(hubDp(2)))
        Text(
            if (page.settings.appUpdateBeta) {
                "Hub compares this build with the newest stable, beta or debug GitHub release. Nothing is downloaded or installed automatically."
            } else {
                "Hub compares this build with the latest stable GitHub release. Nothing is downloaded or installed automatically. Turn on Include beta and debug builds to see pre-releases too."
            },
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(hubDp(8)))
        when {
            state.checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                HubCircularProgress(modifier = Modifier.size(hubDp(18)), strokeWidth = hubDp(2))
                Spacer(Modifier.size(hubDp(8)))
                Text("Checking GitHub…", fontSize = hubSp(13))
            }

            update != null -> {
                Text(
                    "Version ${update.version} is available." + if (update.beta) " (beta)" else "",
                    fontSize = hubSp(13),
                    fontWeight = FontWeight.Medium,
                )
                if (update.notes.isNotBlank()) {
                    Spacer(Modifier.height(hubDp(4)))
                    Text(
                        update.notes,
                        fontSize = hubSp(11),
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(hubDp(8)))
                UpdateDownloadControls(page = page, update = update)
                Spacer(Modifier.height(hubDp(6)))
                Row(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
                    HubTextButton(onClick = { openRelease(context, update.releaseUrl) }) {
                        Text("Release page")
                    }
                    HubTextButton(onClick = page.actions.checkAppUpdate) { Text("Check again") }
                }
            }

            state.error != null -> {
                Text(
                    state.error,
                    fontSize = hubSp(12),
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(hubDp(6)))
                HubTextButton(onClick = page.actions.checkAppUpdate) { Text("Try again") }
            }

            state.upToDate -> {
                Text("You are on the latest version.", fontSize = hubSp(13))
                Spacer(Modifier.height(hubDp(6)))
                HubTextButton(onClick = page.actions.checkAppUpdate) { Text("Check again") }
            }

            else -> HubButton(onClick = page.actions.checkAppUpdate) { Text("Check for updates") }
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

/**
 * Encrypted settings-only backup and restore. The passphrase is used once in memory and is
 * never saved; the file is written or read through Android's own document picker.
 */
@Composable
private fun BackupEntry(page: SettingsPage) {
    val context = LocalContext.current
    var pendingExport by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<String?>(null) }
    var askExportPass by remember { mutableStateOf(false) }
    var askRestorePass by remember { mutableStateOf(false) }

    val createLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val text = pendingExport
        pendingExport = null
        if (uri != null && text != null) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
            Toast.makeText(
                context,
                if (saved) "Backup saved" else "Could not save the backup",
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    val openLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readNBytes(512 * 1024 + 1)
                    if (bytes.size > 512 * 1024) null else String(bytes, Charsets.UTF_8)
                }
            }.getOrNull()
            if (text == null) {
                Toast.makeText(context, "Could not read that file", Toast.LENGTH_SHORT).show()
            } else {
                pendingRestore = text
                askRestorePass = true
            }
        }
    }

    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Text("Backup and restore", fontSize = hubSp(14), fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(hubDp(2)))
        Text(
            "Saves your settings and themes in one file, locked with a passphrase you choose. " +
                "The GitHub token, installed extensions and logs are never included.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(hubDp(8)))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
            HubButton(onClick = { askExportPass = true }) { Text("Back up settings") }
            HubOutlinedButton(onClick = {
                openLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }) { Text("Restore settings") }
        }
    }

    if (askExportPass) {
        PassphraseDialog(
            title = "Protect the backup",
            hint = "Choose a passphrase. You need it to restore this backup.",
            onDismiss = { askExportPass = false },
            onConfirm = { passphrase, setError ->
                page.actions.createBackup(passphrase) { result ->
                    result.onSuccess { text ->
                        pendingExport = text
                        askExportPass = false
                        val day = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                            .format(java.util.Date())
                        createLauncher.launch("hub-backup-$day.json")
                    }.onFailure { setError(it.message ?: "Could not make the backup.") }
                }
            },
        )
    }

    if (askRestorePass && pendingRestore != null) {
        val text = pendingRestore.orEmpty()
        PassphraseDialog(
            title = "Open the backup",
            hint = "Enter the passphrase you used when you saved this backup.",
            onDismiss = {
                askRestorePass = false
                pendingRestore = null
            },
            onConfirm = { passphrase, setError ->
                page.actions.restoreBackup(text, passphrase) { ok ->
                    if (ok) {
                        askRestorePass = false
                        pendingRestore = null
                        Toast.makeText(context, "Settings restored", Toast.LENGTH_SHORT).show()
                    } else {
                        setError("Could not open the backup. Check the passphrase and try again.")
                    }
                }
            },
        )
    }
}

@Composable
private fun PassphraseDialog(
    title: String,
    hint: String,
    onDismiss: () -> Unit,
    onConfirm: (String, (String) -> Unit) -> Unit,
) {
    var value by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    HubDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(hint, fontSize = hubSp(11), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(hubDp(8)))
                HubTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Passphrase") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                error?.let {
                    Spacer(Modifier.height(hubDp(6)))
                    Text(it, fontSize = hubSp(11), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            HubButton(onClick = {
                if (value.isBlank()) {
                    error = "Enter a passphrase first."
                } else {
                    onConfirm(value) { message -> error = message }
                }
            }) { Text("Continue") }
        },
        dismissButton = { HubTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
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
    Column(Modifier.padding(horizontal = hubDp(14), vertical = hubDp(12))) {
        Text("Share diagnostics", fontSize = hubSp(14))
        Spacer(Modifier.height(hubDp(2)))
        Text(
            "Creates a redacted text file and opens the system share/save dialog. Nothing is sent automatically.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(hubDp(8)))
        HubButton(onClick = {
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = hubDp(14), vertical = hubDp(12)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = hubSp(14))
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(hubDp(2)))
                Text(subtitle, fontSize = hubSp(11), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = hubDp(14), vertical = hubDp(12)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = hubSp(14))
            Spacer(Modifier.height(hubDp(2)))
            Text(subtitle, fontSize = hubSp(11), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(hubDp(12)))
        HubSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = title },
        )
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
    get() = accents(this, dark = true).primary

/** One core icon per category; material-icons-core has no palette icon, so pencil/refresh stand in. */
private fun SettingsCategory.icon(): ImageVector = when (this) {
    SettingsCategory.APPEARANCE -> Icons.Default.Create
    SettingsCategory.DISPLAY -> Icons.Default.Refresh
    SettingsCategory.CACHE -> Icons.Default.List
    SettingsCategory.NETWORK -> Icons.Default.Lock
    SettingsCategory.EXTENSIONS -> Icons.Default.Warning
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
    HubDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                HubTextField(
                    value = value,
                    onValueChange = { value = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(label) },
                    singleLine = true,
                    visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
                )
                Spacer(Modifier.height(hubDp(6)))
                Text(
                    "Leave empty to use the default.",
                    fontSize = hubSp(11),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { HubButton(onClick = { onSave(value) }) { Text("Save") } },
        dismissButton = { HubTextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
