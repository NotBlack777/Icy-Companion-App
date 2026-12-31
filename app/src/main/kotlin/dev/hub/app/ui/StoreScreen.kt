package dev.hub.app.ui

import dev.hub.app.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.ShareLinks
import dev.hub.app.data.StoreCatalog
import dev.hub.app.data.StoreEntry
import dev.hub.app.data.StoreInstallMatch
import dev.hub.app.data.StoreSort
import dev.hub.app.store.StoreTrust
import dev.hub.app.store.keyDiffersFromPinned
import dev.hub.app.store.shortReleaseDate
import dev.hub.app.theme.ThemePack
import dev.hub.app.theme.ThemePacks
import dev.hub.app.theme.themeColor
import dev.hub.app.ui.theme.LocalHubCardShape
import dev.hub.sdk.HubPermission

/** Which cards the Store shows. Extensions stay the default, so old behaviour is unchanged. */
private enum class StoreFilter(val label: String) {
    ALL("All"),
    EXTENSIONS("Extensions"),
    THEMES("Themes"),
}

@Composable
fun StoreScreen(
    state: StoreState,
    extensions: List<InstalledExtension>,
    installedThemes: Map<String, ThemePack>,
    activeThemeId: String,
    onLoad: () -> Unit,
    onRefresh: () -> Unit,
    onInstall: (StoreEntry) -> Unit,
    onInstallTheme: (StoreEntry) -> Unit,
    onApplyTheme: (String) -> Unit,
) {
    LaunchedEffect(Unit) { onLoad() }
    var filter by rememberSaveable { mutableStateOf(StoreFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var sortId by rememberSaveable { mutableStateOf(StoreSort.NAME.name) }
    val sort = StoreSort.fromId(sortId)

    val entries = state.index?.extensions.orEmpty()
    val releaseDates = state.trust.mapValues { it.value.publishedAt }
    // The type chips pick the cards; the search box and the sort order arrange the same list.
    val matched = remember(entries, filter) {
        when (filter) {
            StoreFilter.ALL -> entries
            StoreFilter.EXTENSIONS -> entries.filter { !it.themeEntry }
            StoreFilter.THEMES -> entries.filter { it.themeEntry }
        }
    }
    val visible = remember(matched, query, sort, releaseDates) {
        StoreCatalog.arrange(matched, query, sort, releaseDates)
    }

    // The whole Store is one list with the header as its first item, so on a small screen in
    // landscape or with a large system font the cards stay reachable instead of being squeezed
    // under a fixed header.
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = hubDp(16)),
        verticalArrangement = Arrangement.spacedBy(hubDp(10)),
        contentPadding = PaddingValues(bottom = hubDp(110)),
    ) {
        item(key = "store-header") {
            Column(Modifier.fillMaxWidth().padding(top = hubDp(10))) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(state.index?.title ?: "Store", fontSize = hubSp(30), fontWeight = FontWeight.Bold)
                        Text(
                            text = "Curated extensions and themes, installed from their sources",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = hubSp(13),
                        )
                    }
                    HubIconButton(onClick = onRefresh, enabled = !state.loading) {
                        HubIcon(Icons.Default.Refresh, contentDescription = "Refresh store")
                    }
                }

                Spacer(Modifier.height(hubDp(10)))

                FlowRow(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
                    StoreFilter.entries.forEach { option ->
                        HubFilterChip(
                            selected = option == filter,
                            onClick = { filter = option },
                            label = { Text(option.label) },
                        )
                    }
                }

                Spacer(Modifier.height(hubDp(10)))

                HubTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search the store") },
                    leadingIcon = { HubIcon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            HubIconButton(onClick = { query = "" }) {
                                HubIcon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(hubDp(14)),
                )

                if (state.fromCache) {
                    Spacer(Modifier.height(hubDp(6)))
                    Text(
                        text = "Showing the last saved store list. Tap Refresh to try the network again.",
                        fontSize = hubSp(11),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(hubDp(8)))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(hubDp(8)),
                ) {
                    StoreSort.entries.forEach { option ->
                        HubFilterChip(
                            selected = sort == option,
                            onClick = { sortId = option.name },
                            label = { Text(option.label, fontSize = hubSp(12)) },
                        )
                    }
                }
            }
        }

        when {
            state.loading -> item(key = "store-loading") {
                // A small card with a word of context, so a slow connection looks busy instead of
                // like a blank page.
                HubCard(
                    modifier = Modifier.fillMaxWidth().padding(top = hubDp(8)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(hubDp(16)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(hubDp(18)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        HubCircularProgress(strokeWidth = hubDp(2), modifier = Modifier.size(hubDp(22)))
                        Spacer(Modifier.size(hubDp(12)))
                        Text("Loading the store…", fontSize = hubSp(13), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            state.error != null -> item(key = "store-error") {
                HubCard(
                    modifier = Modifier.fillMaxWidth().padding(top = hubDp(8)),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(hubDp(16)),
                ) {
                    Column(Modifier.padding(hubDp(16))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HubIcon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.size(hubDp(8)))
                            Text("Store unavailable", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        Spacer(Modifier.height(hubDp(6)))
                        Text(state.error, fontSize = hubSp(13), color = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(Modifier.height(hubDp(12)))
                        HubOutlinedButton(onClick = onRefresh) { Text("Try again") }
                    }
                }
            }

            visible.isEmpty() -> item(key = "store-empty") {
                Box(Modifier.fillMaxWidth().padding(top = hubDp(40), start = hubDp(12), end = hubDp(12)), contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            entries.isEmpty() -> "The store is empty. Add entries to store/store.json and refresh."
                            query.isNotBlank() -> "Nothing in the store matches \"${query.trim()}\"."
                            filter == StoreFilter.EXTENSIONS -> "No extensions in the store yet."
                            else -> "No themes in the store yet."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = hubSp(13),
                    )
                }
            }

            else -> itemsIndexed(visible, key = { index, entry -> "$index:${entry.repo}:${entry.url}" }) { _, entry ->
                    if (entry.themeEntry) {
                        ThemeCard(
                            entry = entry,
                            preview = state.themes[entry.url.trim()] ?: installedThemes[ThemePacks.id(entry.name, entry.id)],
                            installedThemes = installedThemes,
                            activeThemeId = activeThemeId,
                            error = state.themeErrors[entry.url.trim()],
                            busy = state.themeBusy == entry.url.trim(),
                            onInstall = { onInstallTheme(entry) },
                            onApply = onApplyTheme,
                        )
                    } else {
                        val installed = StoreInstallMatch.installedFor(entry, extensions)
                        StoreCard(
                            entry = entry,
                            installed = installed,
                            trust = state.trust[entry.repo.trim()],
                            checking = entry.repo.trim() in state.trustLoading,
                            onInstall = { onInstall(entry) },
                        )
                    }
                }
        }
    }
}

@Composable
private fun ThemeCard(
    entry: StoreEntry,
    preview: ThemePack?,
    installedThemes: Map<String, ThemePack>,
    activeThemeId: String,
    error: String?,
    busy: Boolean,
    onInstall: () -> Unit,
    onApply: (String) -> Unit,
) {
    val id = ThemePacks.id(preview?.name ?: entry.name, entry.id)
    val installed = installedThemes[id]
    val version = installed?.version ?: preview?.version
    val author = listOfNotNull(
        entry.author.takeIf { it.isNotBlank() } ?: preview?.author?.takeIf { it.isNotBlank() },
        "Theme",
        version?.takeIf { it.isNotBlank() }?.let { "v$it" },
    ).joinToString(" · ")

    val cardShape = LocalHubCardShape.current
    HubCard(
        modifier = Modifier
            .fillMaxWidth()
            .hubCardBorder(cardShape),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = cardShape,
    ) {
        Column(Modifier.padding(hubDp(14))) {
            ThemeStrip(preview ?: installed)
            Spacer(Modifier.height(hubDp(10)))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.name, fontWeight = FontWeight.SemiBold, fontSize = hubSp(15))
                    Text(
                        text = author,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = hubSp(11),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(hubDp(8)))
                when {
                    busy -> HubCircularProgress(strokeWidth = hubDp(2), modifier = Modifier.size(hubDp(20)))
                    installed == null -> HubButton(onClick = onInstall) { Text("Install") }
                    id == activeThemeId -> HubOutlinedButton(onClick = {}, enabled = false) {
                        Text("Installed")
                    }
                    else -> HubButton(onClick = { onApply(id) }) { Text("Apply") }
                }
            }

            if (entry.description.isNotBlank()) {
                Spacer(Modifier.height(hubDp(6)))
                Text(entry.description, fontSize = hubSp(12), color = MaterialTheme.colorScheme.onSurface)
            }

            Spacer(Modifier.height(hubDp(6)))
            Text(
                text = when {
                    error != null -> "Theme unavailable: $error"
                    preview == null -> "Reading the theme…"
                    else -> "Colors and shapes only. No code, images or fonts."
                },
                fontSize = hubSp(10),
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The pack's own colors as a quick strip, so a theme is recognisable before installing. */
@Composable
private fun ThemeStrip(pack: ThemePack?) {
    val colors = pack?.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(hubDp(26))
            .clip(RoundedCornerShape(hubDp(8))),
    ) {
        if (colors == null) {
            Box(Modifier.fillMaxWidth().fillMaxHeight().background(MaterialTheme.colorScheme.surfaceVariant))
        } else {
            listOf(
                colors.background,
                colors.surface,
                colors.card,
                colors.accent,
                colors.onAccent,
                colors.text,
                colors.textSecondary,
            ).forEach { hex ->
                Box(Modifier.weight(1f).fillMaxHeight().background(themeColor(hex)))
            }
        }
    }
}

@Composable
private fun StoreCard(
    entry: StoreEntry,
    installed: InstalledExtension?,
    trust: StoreTrust?,
    checking: Boolean,
    onInstall: () -> Unit,
) {
    val permissions = trust?.permissions.orEmpty()
        .map { HubPermission.fromId(it)?.title ?: it }
    val keyMismatch = keyDiffersFromPinned(trust?.publicKey, installed?.publisherKey)

    val cardShape = LocalHubCardShape.current
    HubCard(
        modifier = Modifier
            .fillMaxWidth()
            .hubCardBorder(cardShape),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = cardShape,
    ) {
        Column(Modifier.padding(hubDp(14))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExtensionGlyph(entry.icon, size = hubDp(44), fontSize = 22)
                Spacer(Modifier.size(hubDp(12)))
                Column(Modifier.weight(1f)) {
                    Text(entry.name, fontWeight = FontWeight.SemiBold, fontSize = hubSp(15))
                    Text(
                        text = listOfNotNull(entry.author.takeIf { it.isNotBlank() }, entry.repo).joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = hubSp(11),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(hubDp(8)))
                val context = LocalContext.current
                val shareText = ShareLinks.shareText(entry.name, entry.repo)
                if (shareText != null) {
                    HubIconButton(onClick = { shareLink(context, shareText, entry.name) }) {
                        HubIcon(
                            Icons.Default.Share,
                            contentDescription = "Share ${entry.name}",
                            modifier = Modifier.size(hubDp(18)),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val label = StoreInstallMatch.actionLabel(installed)
                if (label == "Install") {
                    HubButton(onClick = onInstall) { Text(label) }
                } else {
                    HubOutlinedButton(onClick = onInstall) { Text(label) }
                }
            }

            StoreInstallMatch.sourceNote(installed)?.let { note ->
                Spacer(Modifier.height(hubDp(4)))
                Text(
                    text = note,
                    fontSize = hubSp(10),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (entry.description.isNotBlank()) {
                Spacer(Modifier.height(hubDp(6)))
                Text(entry.description, fontSize = hubSp(12), color = MaterialTheme.colorScheme.onSurface)
            }

            // The release notes GitHub holds, collapsed until asked for.
            val changelog = trust?.changelog
            if (changelog != null) {
                var showChangelog by remember { mutableStateOf(false) }
                Spacer(Modifier.height(hubDp(2)))
                HubTextButton(
                    onClick = { showChangelog = !showChangelog },
                    contentPadding = PaddingValues(horizontal = hubDp(0), vertical = hubDp(2)),
                ) {
                    Text(if (showChangelog) "Hide what's new" else "What's new", fontSize = hubSp(11))
                }
                if (showChangelog) {
                    Text(
                        text = changelog,
                        fontSize = hubSp(11),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(hubDp(8)))
            when {
                checking -> Text(
                    "Checking the release signature…",
                    fontSize = hubSp(10),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                trust?.error != null -> Text(
                    "Release details unavailable: ${trust.error}",
                    fontSize = hubSp(10),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                trust != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrustBadge(text = trust.signatureState.name, signed = trust.signed)
                        Spacer(Modifier.size(hubDp(8)))
                        val released = shortReleaseDate(trust.publishedAt)
                        if (released.isNotBlank()) {
                            Text(
                                "Released $released",
                                fontSize = hubSp(10),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (trust.signed && trust.fingerprint != null) {
                        Spacer(Modifier.height(hubDp(4)))
                        Text(
                            text = "Key ${shortFingerprint(trust.fingerprint)}",
                            fontSize = hubSp(10),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(hubDp(4)))
                    Text(
                        text = if (permissions.isEmpty()) {
                            "Asks for no permissions"
                        } else {
                            "Asks for ${permissions.joinToString(" · ")}"
                        },
                        fontSize = hubSp(10),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (keyMismatch) {
                        Spacer(Modifier.height(hubDp(4)))
                        Text(
                            text = "Signed by a different key than the installed version. Hub will refuse this " +
                                "release until the extension is uninstalled and installed again.",
                            fontSize = hubSp(10),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrustBadge(text: String, signed: Boolean) {
    Surface(
        color = if (signed) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.errorContainer
        },
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = text,
            fontSize = hubSp(9),
            fontWeight = FontWeight.Bold,
            color = if (signed) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            },
            modifier = Modifier.padding(horizontal = hubDp(8), vertical = hubDp(3)),
        )
    }
}

/** `3A5F 91C2 0E44 …`: enough to compare with the details dialog without filling the card. */
private fun shortFingerprint(fingerprint: String): String =
    fingerprint.split(' ').filter { it.isNotBlank() }.take(3).joinToString(" ") + " …"
