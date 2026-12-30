package dev.hub.app.ui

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
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 110.dp),
    ) {
        item(key = "store-header") {
            Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(state.index?.title ?: "Store", fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Curated extensions and themes, installed from their sources",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = !state.loading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh store")
                    }
                }

                Spacer(Modifier.height(10.dp))

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StoreFilter.entries.forEach { option ->
                        FilterChip(
                            selected = option == filter,
                            onClick = { filter = option },
                            label = { Text(option.label) },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search the store") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )

                Spacer(Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StoreSort.entries.forEach { option ->
                        FilterChip(
                            selected = sort == option,
                            onClick = { sortId = option.name },
                            label = { Text(option.label, fontSize = 12.sp) },
                        )
                    }
                }
            }
        }

        when {
            state.loading -> item(key = "store-loading") {
                Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                }
            }

            state.error != null -> item(key = "store-error") {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                            Spacer(Modifier.size(8.dp))
                            Text("Store unavailable", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(state.error, fontSize = 13.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = onRefresh) { Text("Try again") }
                    }
                }
            }

            visible.isEmpty() -> item(key = "store-empty") {
                Box(Modifier.fillMaxWidth().padding(top = 40.dp, start = 12.dp, end = 12.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = when {
                            entries.isEmpty() -> "The store is empty. Add entries to store/store.json and refresh."
                            query.isNotBlank() -> "Nothing in the store matches \"${query.trim()}\"."
                            filter == StoreFilter.EXTENSIONS -> "No extensions in the store yet."
                            else -> "No themes in the store yet."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .hubCardBorder(cardShape),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = cardShape,
    ) {
        Column(Modifier.padding(14.dp)) {
            ThemeStrip(preview ?: installed)
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(
                        text = author,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(8.dp))
                when {
                    busy -> CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    installed == null -> Button(onClick = onInstall) { Text("Install") }
                    id == activeThemeId -> OutlinedButton(onClick = {}, enabled = false) {
                        Text("Installed")
                    }
                    else -> Button(onClick = { onApply(id) }) { Text("Apply") }
                }
            }

            if (entry.description.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(entry.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = when {
                    error != null -> "Theme unavailable: $error"
                    preview == null -> "Reading the theme…"
                    else -> "Colors and shapes only. No code, images or fonts."
                },
                fontSize = 10.sp,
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
            .height(26.dp)
            .clip(RoundedCornerShape(8.dp)),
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
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .hubCardBorder(cardShape),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = cardShape,
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ExtensionGlyph(entry.icon, size = 44.dp, fontSize = 22)
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(
                        text = listOfNotNull(entry.author.takeIf { it.isNotBlank() }, entry.repo).joinToString(" · "),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.size(8.dp))
                val context = LocalContext.current
                val shareText = ShareLinks.shareText(entry.name, entry.repo)
                if (shareText != null) {
                    IconButton(onClick = { shareLink(context, shareText, entry.name) }) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = "Share ${entry.name}",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (installed != null) {
                    OutlinedButton(onClick = onInstall) { Text("Reinstall") }
                } else {
                    Button(onClick = onInstall) { Text("Install") }
                }
            }

            if (entry.description.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(entry.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
            }

            // The release notes GitHub holds, collapsed until asked for.
            val changelog = trust?.changelog
            if (changelog != null) {
                var showChangelog by remember { mutableStateOf(false) }
                Spacer(Modifier.height(2.dp))
                TextButton(
                    onClick = { showChangelog = !showChangelog },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                ) {
                    Text(if (showChangelog) "Hide what's new" else "What's new", fontSize = 11.sp)
                }
                if (showChangelog) {
                    Text(
                        text = changelog,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            when {
                checking -> Text(
                    "Checking the release signature…",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                trust?.error != null -> Text(
                    "Release details unavailable: ${trust.error}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                trust != null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TrustBadge(text = trust.signatureState.name, signed = trust.signed)
                        Spacer(Modifier.size(8.dp))
                        val released = shortReleaseDate(trust.publishedAt)
                        if (released.isNotBlank()) {
                            Text(
                                "Released $released",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (trust.signed && trust.fingerprint != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Key ${shortFingerprint(trust.fingerprint)}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (permissions.isEmpty()) {
                            "Asks for no permissions"
                        } else {
                            "Asks for ${permissions.joinToString(" · ")}"
                        },
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (keyMismatch) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Signed by a different key than the installed version. Hub will refuse this " +
                                "release until the extension is uninstalled and installed again.",
                            fontSize = 10.sp,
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
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (signed) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onErrorContainer
            },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

/** `3A5F 91C2 0E44 …`: enough to compare with the details dialog without filling the card. */
private fun shortFingerprint(fingerprint: String): String =
    fingerprint.split(' ').filter { it.isNotBlank() }.take(3).joinToString(" ") + " …"
