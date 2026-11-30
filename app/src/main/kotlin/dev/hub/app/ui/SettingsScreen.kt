package dev.hub.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.app.BuildConfig
import dev.hub.app.R
import dev.hub.app.data.CacheBehavior
import dev.hub.app.data.CacheLimits
import dev.hub.app.data.HubPalette
import dev.hub.app.data.HubSettings
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.ThemeMode
import dev.hub.app.plugin.CachedExtensionInfo
import dev.hub.app.root.RootAuditEntry
import dev.hub.app.root.RootManager
import dev.hub.sdk.HubSdk
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: HubSettings,
    extensions: List<InstalledExtension>,
    cachedExtensions: List<CachedExtensionInfo>,
    autoCacheLimitMb: Int,
    rootStatus: RootManager.Status,
    rootLog: List<RootAuditEntry>,
    installedBytes: Long,
    onTheme: (ThemeMode) -> Unit,
    onPalette: (HubPalette) -> Unit,
    onBackgroundEffects: (Boolean) -> Unit,
    onAutoUpdate: (Boolean) -> Unit,
    onSafeMode: (Boolean) -> Unit,
    onAllowRoot: (Boolean) -> Unit,
    onDeveloperMode: (Boolean) -> Unit,
    onCacheAuto: (Boolean) -> Unit,
    onCacheLimit: (Int) -> Unit,
    onCacheChoice: (String, CacheBehavior) -> Unit,
    onRemoveCached: (String, String) -> Unit,
    onClearCached: () -> Unit,
    onStoreUrl: (String) -> Unit,
    onGithubToken: (String) -> Unit,
    onClearCache: () -> Unit,
    onRestoreSamples: () -> Unit,
    onRefreshRoot: () -> Unit,
    onClearRootLog: () -> Unit,
    onUninstall: (InstalledExtension) -> Unit,
    onOpen: (InstalledExtension) -> Unit,
    onRefreshStorage: () -> Unit,
) {
    var storeUrlDialog by remember { mutableStateOf(false) }
    var tokenDialog by remember { mutableStateOf(false) }
    var logDialog by remember { mutableStateOf(false) }
    var uninstallFor by remember { mutableStateOf<InstalledExtension?>(null) }

    LaunchedEffect(Unit) {
        onRefreshStorage()
        onRefreshRoot()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        Text("Settings", fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))

        Section("Appearance") {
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
                    ThemeChip("System", ThemeMode.SYSTEM, settings.theme, onTheme)
                    ThemeChip("Light", ThemeMode.LIGHT, settings.theme, onTheme)
                    ThemeChip("Dark", ThemeMode.DARK, settings.theme, onTheme)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        PaletteChip(palette.label, palette, settings.palette, onPalette)
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                title = "Ambient background",
                subtitle = "Slow palette-colored glows behind the screens. Turn off to save battery.",
                checked = settings.backgroundEffects,
                onCheckedChange = onBackgroundEffects,
            )
        }

        Section("Security") {
            SwitchRow(
                title = "Safe mode",
                subtitle = "Extensions do not load. Use this when a plugin misbehaves.",
                checked = settings.safeMode,
                onCheckedChange = onSafeMode,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                title = "Allow extensions to use root",
                subtitle = "Off by default. Even with this on, an extension also needs its own superuser permission approved at install.",
                checked = settings.allowRoot,
                onCheckedChange = onAllowRoot,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SwitchRow(
                title = "Developer mode: allow unsigned local installs",
                subtitle = "Off by default. Lets you install a release without extension.sig while testing. " +
                    "An extension you already installed stays pinned to its publisher key, so this never " +
                    "lets an unsigned file replace signed code.",
                checked = settings.developerMode,
                onCheckedChange = onDeveloperMode,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow(
                title = "Root status",
                subtitle = when (rootStatus) {
                    RootManager.Status.GRANTED -> "superuser is available"
                    RootManager.Status.DENIED -> "su exists but access was denied"
                    RootManager.Status.UNAVAILABLE -> "no su binary found"
                    RootManager.Status.UNKNOWN -> "not checked yet"
                },
            ) {
                TextButton(onClick = onRefreshRoot) { Text("Recheck") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow(
                title = "Root audit log",
                subtitle = if (rootLog.isEmpty()) "no root commands yet" else "${rootLog.size} commands recorded",
            ) {
                TextButton(onClick = { logDialog = true }) { Text("View") }
            }
        }

        Section("Extensions") {
            SwitchRow(
                title = "Auto-update extensions",
                subtitle = "Checks GitHub when Hub starts and installs updates that ask for no new permission.",
                checked = settings.autoUpdate,
                onCheckedChange = onAutoUpdate,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (extensions.isEmpty()) {
                SettingRow(title = "Nothing installed", subtitle = "Add extensions from the home screen.") {}
            } else {
                extensions.forEachIndexed { index, extension ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                        IconButton(onClick = { onOpen(extension) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Open ${extension.name}")
                        }
                        IconButton(onClick = { uninstallFor = extension }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Uninstall ${extension.name}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow(
                title = "Restore bundled samples",
                subtitle = "Reinstall Compass and 2048 if you removed them.",
            ) {
                TextButton(onClick = onRestoreSamples) { Text("Restore") }
            }
        }

        Section("Cache") {
            SwitchRow(
                title = "Automatic cache limit",
                subtitle = if (settings.cacheAuto) {
                    "Hub picked $autoCacheLimitMb MB from this device's free memory."
                } else {
                    "Off, so you set the limit yourself below."
                },
                checked = settings.cacheAuto,
                onCheckedChange = onCacheAuto,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CacheLimitRow(
                enabled = !settings.cacheAuto,
                limitMb = if (settings.cacheAuto) autoCacheLimitMb else settings.cacheLimitMb,
                onLimit = onCacheLimit,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Cached extensions", fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onClearCached, enabled = cachedExtensions.isNotEmpty()) {
                        Text("Clear all")
                    }
                }
                if (cachedExtensions.isEmpty()) {
                    Text(
                        "Nothing is cached. An extension kept in cache stays loaded but paused.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    cachedExtensions.forEach { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(entry.icon, fontSize = 20.sp)
                            Spacer(Modifier.size(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(entry.name, fontSize = 13.sp)
                                Text(
                                    "approx. ${formatBytes(entry.approxBytes)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onRemoveCached(entry.id, entry.name) }) {
                                Text("Remove")
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text("Cache behavior per extension", fontSize = 14.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Ask shows the keep-or-close question when you leave. Always keeps it loaded, " +
                        "Never closes it completely.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                if (extensions.isEmpty()) {
                    Text(
                        "Nothing installed.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    extensions.forEach { extension ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(extension.icon, fontSize = 18.sp)
                            Spacer(Modifier.size(8.dp))
                            Text(extension.name, fontSize = 13.sp)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CacheBehavior.entries.forEach { behavior ->
                                val chosen = settings.cacheChoices[extension.id] ?: CacheBehavior.ASK
                                FilterChip(
                                    selected = chosen == behavior,
                                    onClick = { onCacheChoice(extension.id, behavior) },
                                    label = { Text(behavior.label) },
                                )
                            }
                        }
                    }
                }
            }
        }

        Section("Network and storage") {
            SettingRow(
                title = "Store URL",
                subtitle = settings.storeUrl,
            ) {
                TextButton(onClick = { storeUrlDialog = true }) { Text("Edit") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow(
                title = "GitHub token",
                subtitle = if (settings.githubToken.isBlank()) "not set (60 requests/hour)" else "saved (5000 requests/hour)",
            ) {
                TextButton(onClick = { tokenDialog = true }) { Text("Edit") }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow(
                title = "Storage used",
                subtitle = formatBytes(installedBytes),
            ) {
                TextButton(onClick = onClearCache) { Text("Clear cache") }
            }
        }

        Section("About") {
            SettingRow(
                title = "${stringResource(R.string.app_name)} ${BuildConfig.VERSION_NAME}",
                subtitle = "Plugin SDK ${HubSdk.VERSION} · API level ${HubSdk.API_LEVEL}",
            ) {}
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow(
                title = "How plugins run",
                subtitle = "Extensions are native code loaded from app-private storage with DexClassLoader. Hub keeps no WebView and no sandbox.",
            ) {}
        }

        Spacer(Modifier.height(120.dp))
    }

    if (storeUrlDialog) {
        TextEditDialog(
            title = "Store URL",
            initial = settings.storeUrl,
            label = "https://raw.githubusercontent.com/…/store.json",
            onDismiss = { storeUrlDialog = false },
            onSave = {
                storeUrlDialog = false
                onStoreUrl(it)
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
                onGithubToken(it)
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
                            onClearRootLog()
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
                    onUninstall(extension)
                }) { Text("Uninstall", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { uninstallFor = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(22.dp))
    Text(
        text = title.uppercase(),
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(8.dp))
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(content = content)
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

/** Slider and text box stay in sync; both clamp to [CacheLimits.MIN_MB]..[CacheLimits.MAX_MB]. */
@Composable
private fun CacheLimitRow(enabled: Boolean, limitMb: Int, onLimit: (Int) -> Unit) {
    var text by remember { mutableStateOf(limitMb.toString()) }
    LaunchedEffect(limitMb) { text = limitMb.toString() }
    val typed = text.toIntOrNull()
    val outOfRange = typed != null && typed !in CacheLimits.MIN_MB..CacheLimits.MAX_MB

    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text("Cache size limit", fontSize = 14.sp)
        Spacer(Modifier.height(2.dp))
        Text(
            if (enabled) {
                "${CacheLimits.MIN_MB} to ${CacheLimits.MAX_MB} MB. Drag the slider or type a number."
            } else {
                "Set automatically, so the slider and the box are locked."
            },
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = limitMb.toFloat(),
                onValueChange = { onLimit(it.roundToInt()) },
                valueRange = CacheLimits.MIN_MB.toFloat()..CacheLimits.MAX_MB.toFloat(),
                enabled = enabled,
                modifier = Modifier.weight(1f).padding(end = 10.dp),
            )
            OutlinedTextField(
                value = text,
                onValueChange = { raw ->
                    val digits = raw.filter { it.isDigit() }.take(4)
                    text = digits
                    digits.toIntOrNull()?.let { value ->
                        if (value in CacheLimits.MIN_MB..CacheLimits.MAX_MB) onLimit(value)
                    }
                },
                enabled = enabled,
                singleLine = true,
                isError = outOfRange,
                suffix = { Text("MB") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { text = limitMb.toString() }),
                modifier = Modifier
                    .width(104.dp)
                    // Leaving the field shows the value that is actually saved (clamped).
                    .onFocusChanged { if (!it.isFocused) text = limitMb.toString() },
            )
        }
        if (outOfRange) {
            Text(
                "Use a number between ${CacheLimits.MIN_MB} and ${CacheLimits.MAX_MB}.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

private val CacheBehavior.label: String
    get() = when (this) {
        CacheBehavior.ASK -> "Ask"
        CacheBehavior.ALWAYS -> "Always cache"
        CacheBehavior.NEVER -> "Never cache"
    }

@Composable
private fun ThemeChip(label: String, mode: ThemeMode, selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    FilterChip(
        selected = mode == selected,
        onClick = { onSelect(mode) },
        label = { Text(label) },
    )
}

@Composable
private fun PaletteChip(
    label: String,
    palette: HubPalette,
    selected: HubPalette,
    onSelect: (HubPalette) -> Unit,
) {
    FilterChip(
        selected = palette == selected,
        onClick = { onSelect(palette) },
        label = { Text(label) },
        leadingIcon = {
            Box(
                Modifier
                    .size(12.dp)
                    .background(palette.preview, CircleShape),
            )
        },
    )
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

