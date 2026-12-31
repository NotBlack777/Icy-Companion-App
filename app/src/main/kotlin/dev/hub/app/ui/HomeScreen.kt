package dev.hub.app.ui

import dev.hub.app.ui.theme.*

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import dev.hub.app.R
import dev.hub.app.data.CacheBehavior
import dev.hub.app.data.ExtensionFilter
import dev.hub.app.data.HomeOrder
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.RefreshRateMode
import dev.hub.app.data.RefreshRates
import dev.hub.app.data.ShareLinks
import dev.hub.app.plugin.CrashDetails
import dev.hub.sdk.HubPermission

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    extensions: List<InstalledExtension>,
    busyIds: Set<String>,
    safeMode: Boolean,
    cachedBytes: Map<String, Long>,
    cacheChoices: Map<String, CacheBehavior>,
    onOpen: (InstalledExtension) -> Unit,
    onAdd: () -> Unit,
    onCheckUpdate: (InstalledExtension) -> Unit,
    onUninstall: (InstalledExtension) -> Unit,
    onSetEnabled: (InstalledExtension, Boolean) -> Unit,
    onRevokePermission: (InstalledExtension, String) -> Unit,
    onManagePermissions: (InstalledExtension) -> Unit,
    previousVersions: Map<String, String>,
    onRollback: (InstalledExtension, String) -> Unit,
    onSetAutoUpdate: (InstalledExtension, Boolean) -> Unit,
    onRemoveFromCache: (String, String) -> Unit,
    onCacheChoice: (String, CacheBehavior) -> Unit,
    updatingAll: Boolean = false,
    onUpdateAll: () -> Unit = {},
    pinnedIds: List<String> = emptyList(),
    homeOrder: List<String> = emptyList(),
    onSetPinned: (InstalledExtension, Boolean) -> Unit = { _, _ -> },
    onSetHomeOrder: (List<String>) -> Unit = {},
    refreshRates: Map<String, RefreshRateMode> = emptyMap(),
    onSetRefreshRate: (InstalledExtension, RefreshRateMode?) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var filterId by rememberSaveable { mutableStateOf(ExtensionFilter.ALL.name) }
    var actionsFor by remember { mutableStateOf<InstalledExtension?>(null) }
    var infoForId by remember { mutableStateOf<String?>(null) }
    var uninstallFor by remember { mutableStateOf<InstalledExtension?>(null) }
    var rollbackFor by remember { mutableStateOf<Pair<InstalledExtension, String>?>(null) }

    val filter = ExtensionFilter.fromId(filterId)
    val cachedIds = cachedBytes.keys
    // One tap updates everything the badges already advertise.
    val updatesAvailable = extensions.count { it.updateAvailable }
    val gridState = rememberLazyGridState()
    // Live order while a tile is being dragged; null means "use the saved order".
    var dragOrder by remember { mutableStateOf<List<String>?>(null) }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val dragShadowPx = with(androidx.compose.ui.platform.LocalDensity.current) { hubDp(12).toPx() }
    LaunchedEffect(homeOrder) { dragOrder = null }

    // Pinned first, then the dragged order, then names. Search and filter are applied on top, so
    // the grid, the empty message and the counts always agree.
    val arranged = remember(extensions, pinnedIds, homeOrder, dragOrder) {
        HomeOrder.arrange(extensions, pinnedIds, dragOrder ?: homeOrder)
    }
    val filtered = remember(arranged, query, filter, cachedIds) {
        ExtensionFilter.apply(arranged, query, filter, cachedIds)
    }
    val pinnedSet = pinnedIds.toHashSet()
    // Dragging needs a stable list: only with no search, no filter and more than one tile. The
    // pointer handler reads the newest list through this state instead of restarting mid-drag.
    val canDrag = query.isBlank() && filter == ExtensionFilter.ALL && filtered.size > 1
    val visibleState = rememberUpdatedState(filtered)
    val pinnedState = rememberUpdatedState(pinnedSet)
    val finishDrag = {
        dragOrder?.let(onSetHomeOrder)
        draggingId = null
        dragOffset = Offset.Zero
        dragOrder = null
    }

    // The whole screen is one grid, with the header as a full-width item. On a small screen
    // in landscape or with a large system font the old fixed header took more height than the
    // screen and left the tiles clipped; now the header scrolls away with the grid.
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = hubDp(16), end = hubDp(16), bottom = hubDp(120)),
        horizontalArrangement = Arrangement.spacedBy(hubDp(12)),
        verticalArrangement = Arrangement.spacedBy(hubDp(12)),
    ) {
        item(key = "home-header", span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(hubDp(10)))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.app_name),
                            fontSize = hubSp(26),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = when {
                                extensions.isEmpty() -> "No extensions yet"
                                filtered.size != extensions.size -> "${filtered.size} of ${extensions.size} shown"
                                else -> "${extensions.size} installed"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = hubSp(13),
                        )
                    }
                    if (safeMode) {
                        HubAssistChip(
                            onClick = {},
                            label = { Text("Safe mode") },
                            leadingIcon = { HubIcon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(hubDp(16))) },
                        )
                    }
                }

                if (updatesAvailable > 0) {
                    Spacer(Modifier.height(hubDp(10)))
                    HubButton(
                        onClick = onUpdateAll,
                        enabled = !updatingAll,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(hubDp(14)),
                    ) {
                        HubIcon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(hubDp(18)))
                        Spacer(Modifier.width(hubDp(8)))
                        Text(if (updatingAll) "Updating…" else "Update all ($updatesAvailable)")
                    }
                }

                Spacer(Modifier.height(hubDp(12)))

                HubTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search extensions") },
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

                Spacer(Modifier.height(hubDp(10)))

                // Filter chips: one tap narrows the grid, and each chip carries the number it will show.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(hubDp(8)),
                ) {
                    ExtensionFilter.entries.forEach { option ->
                        val count = ExtensionFilter.count(extensions, option, cachedIds)
                        HubFilterChip(
                            selected = filter == option,
                            onClick = { filterId = option.name },
                            label = {
                                Text(
                                    text = if (option == ExtensionFilter.ALL) option.label else "${option.label} $count",
                                    fontSize = hubSp(12),
                                )
                            },
                        )
                    }
                }

                if (canDrag && draggingId == null) {
                    Spacer(Modifier.height(hubDp(8)))
                    Text(
                        text = "Long-press a tile to drag it into your order.",
                        fontSize = hubSp(11),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(hubDp(14)))
            }
        }

        when {
            extensions.isEmpty() -> item(key = "home-empty", span = { GridItemSpan(maxLineSpan) }) {
                EmptyHub(onAdd = onAdd)
            }
            filtered.isEmpty() -> item(key = "home-no-match", span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = hubDp(20), start = hubDp(12), end = hubDp(12)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = when {
                            query.isNotBlank() && filter != ExtensionFilter.ALL ->
                                "No ${filter.label.lowercase()} extension matches \"${query.trim()}\"."
                            query.isNotBlank() -> "No extension matches \"${query.trim()}\"."
                            else -> filter.emptyMessage
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = hubSp(13),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(hubDp(10)))
                    HubTextButton(onClick = {
                        query = ""
                        filterId = ExtensionFilter.ALL.name
                    }) { Text("Show all") }
                }
            }
            else -> items(filtered, key = { it.id }) { extension ->
                    val dragging = draggingId == extension.id
                    ExtensionTile(
                        extension = extension,
                        pinned = extension.id in pinnedSet,
                        busy = extension.id in busyIds,
                        cached = extension.id in cachedBytes,
                        modifier = if (canDrag) {
                            Modifier
                                .zIndex(if (dragging) 1f else 0f)
                                .graphicsLayer {
                                    if (dragging) {
                                        translationX = dragOffset.x
                                        translationY = dragOffset.y
                                        scaleX = 1.04f
                                        scaleY = 1.04f
                                        shadowElevation = dragShadowPx
                                    }
                                }
                                .pointerInput(extension.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            draggingId = extension.id
                                            dragOffset = Offset.Zero
                                            dragOrder = visibleState.value.map { it.id }
                                        },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragOffset += amount
                                            // The tile's centre decides which tile it is over. Both
                                            // must sit in the same section: pinned with pinned, the
                                            // rest with the rest.
                                            val info = gridState.layoutInfo.visibleItemsInfo
                                                .firstOrNull { it.key == extension.id }
                                            if (info != null) {
                                                val center = Offset(
                                                    info.offset.x + info.size.width / 2f + dragOffset.x,
                                                    info.offset.y + info.size.height / 2f + dragOffset.y,
                                                )
                                                val target = gridState.layoutInfo.visibleItemsInfo
                                                    .firstOrNull { other ->
                                                        other.key != extension.id &&
                                                            center.x >= other.offset.x &&
                                                            center.x <= other.offset.x + other.size.width &&
                                                            center.y >= other.offset.y &&
                                                            center.y <= other.offset.y + other.size.height
                                                    }
                                                val targetId = target?.key as? String
                                                val targetPinned = targetId != null && targetId in pinnedState.value
                                                if (targetId != null && (extension.id in pinnedState.value) == targetPinned) {
                                                    val ids = dragOrder
                                                        ?: visibleState.value.map { it.id }
                                                    val moved = HomeOrder.move(
                                                        ids,
                                                        ids.indexOf(extension.id),
                                                        ids.indexOf(targetId),
                                                    )
                                                    if (moved != ids) {
                                                        // Compensate so the tile stays under the finger
                                                        // after it lands in the other tile's slot.
                                                        dragOffset += Offset(
                                                            (info.offset.x - target.offset.x).toFloat(),
                                                            (info.offset.y - target.offset.y).toFloat(),
                                                        )
                                                        dragOrder = moved
                                                    }
                                                }
                                            }
                                        },
                                        onDragEnd = { finishDrag() },
                                        onDragCancel = { finishDrag() },
                                    )
                                }
                        } else {
                            Modifier
                        },
                        onClick = { onOpen(extension) },
                        // With dragging on, a long press is a drag; the dots still open the sheet.
                        onLongClick = if (canDrag) null else ({ actionsFor = extension }),
                        onMenu = { actionsFor = extension },
                    )
                }
        }
    }

    actionsFor?.let { extension ->
        HubBottomSheet(
            onDismissRequest = { actionsFor = null },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(bottom = hubDp(24))) {
                Row(
                    modifier = Modifier.padding(horizontal = hubDp(20), vertical = hubDp(8)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(extension.icon, fontSize = hubSp(34))
                    Spacer(Modifier.size(hubDp(14)))
                    Column {
                        Text(extension.name, fontWeight = FontWeight.SemiBold, fontSize = hubSp(18))
                        Text(
                            "v${extension.version} · ${extension.source}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = hubSp(12),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                SheetAction("Open", Icons.Default.PlayArrow) {
                    actionsFor = null
                    onOpen(extension)
                }
                SheetAction("Info", Icons.Default.Info) {
                    actionsFor = null
                    infoForId = extension.id
                }
                val shareText = ShareLinks.shareText(extension.name, extension.repo)
                if (shareText != null) {
                    SheetAction("Share link", Icons.Default.Share) {
                        actionsFor = null
                        shareLink(context, shareText, extension.name)
                    }
                }
                val isPinned = extension.id in pinnedIds
                SheetAction(
                    if (isPinned) "Remove from top" else "Pin to top",
                    Icons.Default.Star,
                ) {
                    actionsFor = null
                    onSetPinned(extension, !isPinned)
                }
                if (extension.repo != null) {
                    SheetAction("Check for update", Icons.Default.Refresh) {
                        actionsFor = null
                        onCheckUpdate(extension)
                    }
                }
                val previous = previousVersions[extension.id]
                if (previous != null) {
                    SheetAction("Roll back to v$previous", Icons.Default.Refresh) {
                        actionsFor = null
                        rollbackFor = extension to previous
                    }
                }
                // Read the live record so the switch reflects the change immediately after a tap.
                val live = extensions.firstOrNull { it.id == extension.id } ?: extension
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = hubDp(20), vertical = hubDp(10)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Don't auto-update this extension", fontSize = hubSp(15))
                        Text(
                            text = if (live.autoUpdate) {
                                "Automatic updates on: Hub will replace this version when a new one is ready."
                            } else {
                                "Pinned: keep v${live.version} until you update by hand."
                            },
                            fontSize = hubSp(11),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.size(hubDp(12)))
                    HubSwitch(
                        checked = !live.autoUpdate,
                        onCheckedChange = { pinned -> onSetAutoUpdate(live, !pinned) },
                        modifier = Modifier.semantics {
                            contentDescription = "Pause automatic updates for ${live.name}"
                        },
                    )
                }
                SheetAction(
                    if (extension.enabled) "Disable" else "Enable",
                    Icons.Default.Warning,
                ) {
                    actionsFor = null
                    onSetEnabled(extension, !extension.enabled)
                }
                SheetAction("Uninstall", Icons.Default.Delete, danger = true) {
                    actionsFor = null
                    uninstallFor = extension
                }

                HubDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = hubDp(6)),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = hubDp(20), vertical = hubDp(4)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Cache status",
                        fontSize = hubSp(12),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.weight(1f))
                    val cachedBytesFor = cachedBytes[extension.id]
                    Text(
                        text = if (cachedBytesFor != null) {
                            "Cached · approx. ${formatBytes(cachedBytesFor)}"
                        } else {
                            "Not cached"
                        },
                        fontSize = hubSp(12),
                        fontWeight = FontWeight.Medium,
                    )
                }
                SheetAction(
                    "Remove from cache",
                    Icons.Default.Delete,
                    enabled = extension.id in cachedBytes,
                ) {
                    actionsFor = null
                    onRemoveFromCache(extension.id, extension.name)
                }
                Text(
                    text = "Cache behavior",
                    fontSize = hubSp(12),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = hubDp(20), top = hubDp(6), bottom = hubDp(2)),
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = hubDp(20)),
                    horizontalArrangement = Arrangement.spacedBy(hubDp(8)),
                ) {
                    val chosen = cacheChoices[extension.id] ?: CacheBehavior.ASK
                    CacheBehavior.entries.forEach { behavior ->
                        HubFilterChip(
                            selected = chosen == behavior,
                            onClick = { onCacheChoice(extension.id, behavior) },
                            label = { Text(behavior.label) },
                        )
                    }
                }
                Text(
                    text = "Refresh rate while open",
                    fontSize = hubSp(12),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = hubDp(20), top = hubDp(10), bottom = hubDp(2)),
                )
                FlowRow(
                    modifier = Modifier.padding(horizontal = hubDp(20)),
                    horizontalArrangement = Arrangement.spacedBy(hubDp(8)),
                ) {
                    val chosenRate = refreshRates[extension.id]
                    HubFilterChip(
                        selected = chosenRate == null,
                        onClick = { onSetRefreshRate(extension, null) },
                        label = { Text("Global") },
                    )
                    RefreshRateMode.entries.forEach { mode ->
                        HubFilterChip(
                            selected = chosenRate == mode,
                            onClick = { onSetRefreshRate(extension, mode) },
                            label = { Text(RefreshRates.label(mode, emptyList())) },
                        )
                    }
                }
            }
        }
    }

    // The dialog follows the current list, not the record captured when it opened: a revoked
    // permission disappears at once, and a record that is gone closes the dialog.
    val infoFor = infoForId?.let { id -> extensions.firstOrNull { it.id == id } }
    LaunchedEffect(infoForId, extensions) {
        if (infoForId != null && infoFor == null) infoForId = null
    }
    infoFor?.let { extension ->
        ExtensionInfoDialog(
            extension = extension,
            onDismiss = { infoForId = null },
            onRevokePermission = { permission -> onRevokePermission(extension, permission) },
            onManagePermissions = {
                infoForId = null
                onManagePermissions(extension)
            },
        )
    }

    rollbackFor?.let { (extension, version) ->
        HubDialog(
            onDismissRequest = { rollbackFor = null },
            title = { Text("Roll back ${extension.name} to v$version?") },
            text = {
                Text(
                    "Hub restores the copy it kept from before the last update. The extension's data " +
                        "is kept, permissions you turned off stay off, and the newer code is removed.",
                )
            },
            confirmButton = {
                HubTextButton(onClick = {
                    rollbackFor = null
                    onRollback(extension, version)
                }) { Text("Roll back") }
            },
            dismissButton = {
                HubTextButton(onClick = { rollbackFor = null }) { Text("Cancel") }
            },
        )
    }

    uninstallFor?.let { extension ->
        HubDialog(
            onDismissRequest = { uninstallFor = null },
            title = { Text("Uninstall ${extension.name}?") },
            text = {
                Text("The plugin code and its private storage are deleted. This cannot be undone.")
            },
            confirmButton = {
                HubTextButton(onClick = {
                    uninstallFor = null
                    onUninstall(extension)
                }) { Text("Uninstall", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                HubTextButton(onClick = { uninstallFor = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ExtensionTile(
    extension: InstalledExtension,
    pinned: Boolean,
    busy: Boolean,
    cached: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onMenu: () -> Unit,
) {
    HubCard(
        // A minimum height instead of a fixed aspect ratio: with a large system font the fixed
        // height was shorter than the name, version and menu button and clipped the bottom row.
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = hubDp(128))
            .combinedClickable(
                onClickLabel = "Open ${extension.name}",
                role = Role.Button,
                onLongClickLabel = if (onLongClick != null) "Show options" else null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = RoundedCornerShape(hubDp(18)),
        colors = CardDefaults.cardColors(
            // Translucent so the ambient backdrop warms the cards without hurting legibility.
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            // A translucent color has no automatic content color, which used to leave the names
            // black on dark cards. Pair it by hand.
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(
            width = hubDp(1),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(hubDp(14)),
            verticalArrangement = Arrangement.spacedBy(hubDp(10)),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                ExtensionGlyph(extension.icon)
                Spacer(Modifier.weight(1f))
                // Badges stack in the top-right corner, clear of the icon, the name and the dots.
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(hubDp(4)),
                ) {
                    if (pinned) {
                        HubIcon(
                            Icons.Default.Star,
                            contentDescription = "Pinned to the top",
                            modifier = Modifier.size(hubDp(14)),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    when {
                        busy -> Text(
                            "…",
                            fontSize = hubSp(12),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        extension.updateAvailable -> Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                text = "  UPDATE  ",
                                fontSize = hubSp(9),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(vertical = hubDp(3)),
                            )
                        }
                    }
                    if (cached) CachedBadge()
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = extension.name,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = hubSp(15),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (extension.enabled) "v${extension.version}" else "disabled",
                        fontSize = hubSp(11),
                        color = if (extension.enabled) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        maxLines = 1,
                    )
                }
                HubIconButton(onClick = onMenu) {
                    HubIcon(
                        Icons.Default.MoreVert,
                        contentDescription = "Options for ${extension.name}",
                        modifier = Modifier.size(hubDp(20)),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHub(onAdd: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = hubDp(24), bottom = hubDp(24)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ExtensionGlyph("🧩", size = hubDp(76), fontSize = 38)
            Spacer(Modifier.height(hubDp(14)))
            Text("Nothing installed yet", fontWeight = FontWeight.SemiBold, fontSize = hubSp(18))
            Spacer(Modifier.height(hubDp(6)))
            Text(
                text = "Add an extension from any GitHub repository that publishes a release with a manifest.json and a compiled plugin .apk.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = hubSp(13),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(hubDp(20)))
            HubButton(onClick = onAdd) { Text("Add extension") }
        }
    }
}

@Composable
private fun CachedBadge() {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = RoundedCornerShape(50),
    ) {
        Text(
            text = "CACHED",
            fontSize = hubSp(8),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = hubDp(6), vertical = hubDp(2)),
        )
    }
}

@Composable
private fun SheetAction(
    label: String,
    icon: ImageVector,
    danger: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val contentColor = when {
        danger -> MaterialTheme.colorScheme.error
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = label,
                onClick = onClick,
                onLongClick = onClick,
            )
            .padding(horizontal = hubDp(20), vertical = hubDp(14)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HubIcon(
            icon,
            contentDescription = null,
            tint = if (danger) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f)
            },
            modifier = Modifier.size(hubDp(20)),
        )
        Spacer(Modifier.size(hubDp(16)))
        Text(text = label, color = contentColor, fontSize = hubSp(15))
    }
}

private val CacheBehavior.label: String
    get() = when (this) {
        CacheBehavior.ASK -> "Ask"
        CacheBehavior.ALWAYS -> "Always cache"
        CacheBehavior.NEVER -> "Never cache"
    }

@Composable
private fun ExtensionInfoDialog(
    extension: InstalledExtension,
    onDismiss: () -> Unit,
    onRevokePermission: (String) -> Unit = {},
    onManagePermissions: () -> Unit = {},
) {
    val context = LocalContext.current
    HubDialog(
        onDismissRequest = onDismiss,
        title = { Text("${extension.icon} ${extension.name}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                InfoRow("Version", extension.version)
                InfoRow("Author", extension.author.ifBlank { "unknown" })
                InfoRow("Extension id", extension.id)
                InfoRow("Source", extension.source)
                InfoRow(
                    "Release",
                    extension.releaseTag ?: when {
                        extension.local -> "local file"
                        extension.repo == null -> "bundled"
                        else -> "not recorded"
                    },
                )
                InfoRow("Entry class", extension.entryClass)
                InfoRow("Installed", formatDate(extension.installedAt))
                if (extension.permissions.isEmpty()) {
                    InfoRow("Permissions", "none")
                } else {
                    Text("Permissions", fontSize = hubSp(12), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = hubDp(3)))
                    extension.permissions.forEach { permissionId ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = hubDp(3)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                HubPermission.fromId(permissionId)?.title ?: permissionId,
                                fontSize = hubSp(12),
                                modifier = Modifier.weight(1f),
                            )
                            HubTextButton(onClick = { onRevokePermission(permissionId) }) { Text("Revoke") }
                        }
                    }
                }
                Spacer(Modifier.height(hubDp(4)))
                HubTextButton(
                    onClick = onManagePermissions,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Manage permissions") }
                InfoRow("Launch crashes", "${extension.launchCrashes}")
                extension.lastCrash?.let { crash ->
                    Spacer(Modifier.height(hubDp(8)))
                    Text(
                        "Last crash",
                        fontSize = hubSp(12),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    InfoRow("When", formatDate(crash.timestamp))
                    InfoRow("Version", crash.version.ifBlank { "unknown" })
                    Text(
                        text = "${crash.exception}${if (crash.message.isBlank()) "" else ": ${crash.message}"}",
                        fontSize = hubSp(12),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(vertical = hubDp(3)),
                    )
                    crash.frames.forEach { frame ->
                        Text(
                            text = "at $frame",
                            fontSize = hubSp(10),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = hubDp(8), top = hubDp(1)),
                        )
                    }
                    HubTextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            ?: return@HubTextButton
                        clipboard.setPrimaryClip(
                            ClipData.newPlainText(
                                "Hub crash details",
                                CrashDetails.reportText(extension.name, crash),
                            ),
                        )
                    }) { Text("Copy crash details") }
                }
                if (extension.description.isNotBlank()) {
                    Spacer(Modifier.height(hubDp(10)))
                    Text(extension.description, fontSize = hubSp(13), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = { HubTextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = hubDp(3))) {
        Text(
            text = label,
            fontSize = hubSp(12),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // No fixed height: with a large system font size the label was cut in half.
            modifier = Modifier.width(hubDp(96)),
        )
        Text(value, fontSize = hubSp(12), modifier = Modifier.weight(1f))
    }
}
