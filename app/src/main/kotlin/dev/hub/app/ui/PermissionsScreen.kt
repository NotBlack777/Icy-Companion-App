package dev.hub.app.ui

import dev.hub.app.ui.theme.*

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.app.data.InstalledExtension
import dev.hub.sdk.HubPermission

/**
 * One extension's permissions, in the shape of Android's own app-permissions page: everything
 * allowed on top, everything not allowed below, one switch per permission.
 *
 * The point of the page is speed: flipping a switch writes the grant straight into the registry
 * and into a live session, so an extension never has to be reinstalled to get access back.
 */
@Composable
fun PermissionsScreen(
    extension: InstalledExtension,
    state: PermissionEditorState?,
    onLoad: (InstalledExtension) -> Unit,
    onBack: () -> Unit,
    onSetPermission: (InstalledExtension, HubPermission, Boolean) -> Unit,
    onAllowAll: (InstalledExtension) -> Unit,
    onDenyAll: (InstalledExtension) -> Unit,
    onClearUsage: () -> Unit,
) {
    // Key the load on both the extension id and its release tag, so a reinstall (different
    // release) triggers a fresh load instead of reusing a stale result.
    LaunchedEffect(extension.id, extension.releaseTag) { onLoad(extension) }
    // Registered after Hub's root back handler, so Back leaves this page before it leaves the tab.
    BackHandler(onBack = onBack)

    var confirmRoot by remember(extension.id) { mutableStateOf(false) }

    val loaded = state?.takeIf { it.extensionId == extension.id }
    val requested = loaded?.requested.orEmpty()
    val approved = remember(extension.permissions) {
        extension.permissions.mapNotNull { HubPermission.fromId(it) }.toSet()
    }
    val allowed = requested.filter { it in approved }
    val denied = requested.filter { it !in approved }
    val hasRoot = requested.any { it == HubPermission.ROOT }
    val usage = loaded?.usage.orEmpty()
    val usedInBackground = usage.any { !it.foreground }

    fun toggle(permission: HubPermission, granted: Boolean) {
        // Root stays behind one confirmation: it is the one grant that hands over the device.
        if (granted && permission == HubPermission.ROOT) confirmRoot = true
        else onSetPermission(extension, permission, granted)
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = hubDp(6), end = hubDp(16), top = hubDp(6)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HubIconButton(onClick = onBack) {
                HubIcon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "App permissions",
                fontSize = hubSp(22),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hubDp(16)),
        ) {
            Spacer(Modifier.height(hubDp(8)))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ExtensionGlyph(extension.icon, size = hubDp(72), fontSize = 34)
                Spacer(Modifier.height(hubDp(10)))
                Text(
                    text = extension.name,
                    fontSize = hubSp(22),
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(hubDp(2)))
                Text(
                    text = "v${extension.version} · ${extension.source}",
                    fontSize = hubSp(12),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (usedInBackground) {
                    Spacer(Modifier.height(hubDp(8)))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "ACTIVITY IN THE BACKGROUND",
                            fontSize = hubSp(9),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = hubDp(8), vertical = hubDp(3)),
                        )
                    }
                }
                Spacer(Modifier.height(hubDp(10)))
                Text(
                    text = if (requested.isEmpty()) "No permissions declared" else "${allowed.size} of ${requested.size} allowed",
                    fontSize = hubSp(12),
                    fontWeight = FontWeight.Medium,
                    color = if (denied.isEmpty() && requested.isNotEmpty()) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            Spacer(Modifier.height(hubDp(16)))

            when {
                loaded == null || loaded.loading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = hubDp(40)),
                    contentAlignment = Alignment.Center,
                ) { HubCircularProgress() }

                loaded.error != null -> Text(
                    text = loaded.error,
                    fontSize = hubSp(13),
                    color = MaterialTheme.colorScheme.error,
                )

                requested.isEmpty() -> Text(
                    text = "This extension does not ask for any permission, so there is nothing to grant.",
                    fontSize = hubSp(13),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
                        HubButton(
                            onClick = { onAllowAll(extension) },
                            enabled = denied.isNotEmpty(),
                        ) { Text("Allow all") }
                        HubTextButton(
                            onClick = { onDenyAll(extension) },
                            enabled = allowed.isNotEmpty(),
                        ) { Text("Deny all") }
                    }

                    if (allowed.isNotEmpty()) {
                        Spacer(Modifier.height(hubDp(16)))
                        PermissionSection(
                            title = "Allowed",
                            permissions = allowed,
                            approved = approved,
                            androidGranted = loaded.androidGranted,
                            onToggle = ::toggle,
                        )
                    }

                    if (denied.isNotEmpty()) {
                        Spacer(Modifier.height(hubDp(16)))
                        PermissionSection(
                            title = "Not allowed",
                            permissions = denied,
                            approved = approved,
                            androidGranted = loaded.androidGranted,
                            onToggle = ::toggle,
                        )
                    }
                }
            }

            // Always render the activity section and Clear log, even when no permissions
            // are declared, so the page is not empty for an extension with no manifest
            // permission requests.
            Spacer(Modifier.height(hubDp(18)))
            UsageSection(usage = usage, onClear = onClearUsage)
            Spacer(Modifier.height(hubDp(18)))
            Text(
                text = "Changes take effect immediately: an open extension gets the new access " +
                    "without reinstalling. Hub can only offer what the extension declares in " +
                    "its manifest." +
                    if (hasRoot) " Root access is off unless you turn it on here." else "",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(Modifier.height(hubDp(32)))
        }
    }

    if (confirmRoot) {
        HubDialog(
            onDismissRequest = { confirmRoot = false },
            title = { Text("Allow root access?") },
            text = {
                Text(
                    "This gives ${extension.name} total control of the device: it can read and " +
                        "change anything, including other apps' data and system files. Only allow " +
                        "it for code you trust.",
                )
            },
            confirmButton = {
                HubTextButton(onClick = {
                    confirmRoot = false
                    onSetPermission(extension, HubPermission.ROOT, true)
                }) { Text("Allow root", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                HubTextButton(onClick = { confirmRoot = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun PermissionSection(
    title: String,
    permissions: List<HubPermission>,
    approved: Set<HubPermission>,
    androidGranted: Set<HubPermission>,
    onToggle: (HubPermission, Boolean) -> Unit,
) {
    Text(
        text = "$title (${permissions.size})",
        fontSize = hubSp(12),
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = hubDp(2), bottom = hubDp(6)),
    )
    HubCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(hubDp(16)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column {
            permissions.forEach { permission ->
                PermissionRow(
                    permission = permission,
                    checked = permission in approved,
                    needsAndroidApproval = permission.androidPermissions.isNotEmpty() &&
                        permission !in androidGranted,
                    onCheckedChange = { onToggle(permission, it) },
                )
            }
        }
    }
}

@Composable
private fun PermissionRow(
    permission: HubPermission,
    checked: Boolean,
    needsAndroidApproval: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val danger = permission == HubPermission.ROOT
    // One toggle target per row, with role and checked state for TalkBack. When Android still
    // has to approve the permission, the explicit Enable button below is the only action.
    val rowAction = if (needsAndroidApproval && !checked) {
        Modifier
    } else {
        Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(rowAction)
            .padding(horizontal = hubDp(14), vertical = hubDp(12)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(hubDp(38))
                .background(
                    when {
                        danger -> MaterialTheme.colorScheme.errorContainer
                        checked -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(permission.glyph, fontSize = hubSp(18))
        }
        Spacer(Modifier.size(hubDp(12)))
        Column(Modifier.weight(1f)) {
            Text(
                text = permission.title,
                fontSize = hubSp(14),
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    danger -> MaterialTheme.colorScheme.error
                    checked -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Spacer(Modifier.height(hubDp(2)))
            Text(
                text = permission.description,
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (needsAndroidApproval) {
                Spacer(Modifier.height(hubDp(2)))
                Text(
                    text = "Also needs Android's permission; turning it on asks once.",
                    fontSize = hubSp(10),
                    color = MaterialTheme.colorScheme.tertiary,
                )
            } else if (!checked && permission.androidPermissions.isNotEmpty()) {
                // The permission needs Android approval but is currently off. Show a brief
                // explanation so the user knows why it is denied and how to enable it.
                Spacer(Modifier.height(hubDp(2)))
                Text(
                    text = "Denied: Android has not allowed this permission for Hub.",
                    fontSize = hubSp(10),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        Spacer(Modifier.size(hubDp(12)))
        if (needsAndroidApproval && !checked) {
            // This permission needs Android approval and is currently off. Use a button that
            // requests the Android permission directly, rather than toggling the grant switch.
            // This never revokes a saved grant (there is none to revoke).
            HubTextButton(onClick = { onCheckedChange(true) }) {
                Text("Enable", color = MaterialTheme.colorScheme.primary)
            }
        } else {
            // The row is the single toggle target; the switch only draws the state.
            HubSwitch(checked = checked, onCheckedChange = null)
        }
    }
}

/**
 * The last capability uses, newest first. This is a bounded history from the registry: it never
 * contains arguments, values or anything a plugin handled, only the capability and the time.
 */
@Composable
private fun UsageSection(usage: List<dev.hub.app.data.PermissionUsageEvent>, onClear: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "Permission requests and activity (${usage.size})",
            fontSize = hubSp(12),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (usage.isNotEmpty()) {
            HubTextButton(onClick = onClear) { Text("Clear log") }
        }
    }
    if (usage.isEmpty()) {
        Text(
            text = "No permission requests or recorded activity yet.",
            fontSize = hubSp(11),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    HubCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(hubDp(16)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
    ) {
        Column {
            usage.takeLast(10).reversed().forEach { event ->
                val permission = HubPermission.fromId(event.capability)
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = hubDp(14), vertical = hubDp(8)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(permission?.glyph ?: "•", fontSize = hubSp(14))
                    Spacer(Modifier.size(hubDp(10)))
                    Text(
                        text = "${permission?.title ?: event.capability} · " + when (event.kind) {
                            "request" -> "permission request"
                            "use" -> "use"
                            "granted" -> "allowed"
                            "revoked" -> "turned off"
                            "allowed" -> "root allowed at open"
                            "denied" -> "root denied at open"
                            else -> "permission request or use"
                        },
                        fontSize = hubSp(12),
                        modifier = Modifier.weight(1f),
                    )
                    if (!event.foreground) {
                        Text(
                            text = "background",
                            fontSize = hubSp(10),
                            color = MaterialTheme.colorScheme.error,
                        )
                        Spacer(Modifier.size(hubDp(8)))
                    }
                    Text(
                        text = formatTime(event.timestamp),
                        fontSize = hubSp(10),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** One glyph per permission, matching the emoji style the extension icons already use. */
private val HubPermission.glyph: String
    get() = when (this) {
        HubPermission.CAMERA -> "📷"
        HubPermission.LOCATION -> "📍"
        HubPermission.MICROPHONE -> "🎙️"
        HubPermission.VIBRATE -> "📳"
        HubPermission.SENSORS -> "🧭"
        HubPermission.NOTIFICATIONS -> "🔔"
        HubPermission.WAKE_LOCK -> "☀️"
        HubPermission.ROOT -> "⚡"
    }
