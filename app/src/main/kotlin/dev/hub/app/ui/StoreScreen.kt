package dev.hub.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.StoreCatalog
import dev.hub.app.data.StoreEntry
import dev.hub.app.data.StoreInstallMatch
import dev.hub.app.data.StoreSort
import dev.hub.app.store.StoreTrust
import dev.hub.app.store.keyDiffersFromPinned
import dev.hub.app.store.shortReleaseDate
import dev.hub.sdk.HubPermission

@Composable
fun StoreScreen(
    state: StoreState,
    extensions: List<InstalledExtension>,
    onLoad: () -> Unit,
    onRefresh: () -> Unit,
    onInstall: (StoreEntry) -> Unit,
) {
    LaunchedEffect(Unit) { onLoad() }
    var query by rememberSaveable { mutableStateOf("") }
    var sortId by rememberSaveable { mutableStateOf(StoreSort.NAME.name) }
    val sort = StoreSort.fromId(sortId)
    val entries = state.index?.extensions.orEmpty()
    val releaseDates = state.trust.mapValues { it.value.publishedAt }
    val visible = remember(entries, query, sort, releaseDates) {
        StoreCatalog.arrange(entries, query, sort, releaseDates)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(state.index?.title ?: "Store", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "Curated extensions, installed from their GitHub releases",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }
            IconButton(onClick = onRefresh, enabled = !state.loading) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh store")
            }
        }

        Spacer(Modifier.height(12.dp))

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

        when {
            state.loading -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
            }

            state.error != null -> Card(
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

            state.index?.extensions.isNullOrEmpty() -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                Text(
                    "The store is empty. Add entries to store/store.json and refresh.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }

            visible.isEmpty() -> Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "Nothing in the store matches \"${query.trim()}\".",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                )
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 110.dp),
            ) {
                // The key includes the position because `store.json` is edited by hand: a
                // repository listed twice used to crash the list with "key was already used".
                itemsIndexed(visible, key = { index, entry -> "$index:${entry.repo}" }) { _, entry ->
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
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
