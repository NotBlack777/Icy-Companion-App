package dev.hub.app.ui

import dev.hub.app.ui.theme.*

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.app.data.InstalledExtension
import dev.hub.app.github.HubException
import dev.hub.app.github.RepoRef
import dev.hub.sdk.HubPermission

/**
 * The plain-language warning on every install and update preview. It names what a plugin can
 * really reach: no sandbox, Hub's saved GitHub token, every permission Hub was granted, and root
 * when Hub has root approval.
 */
internal fun installWarningText(needsRoot: Boolean): String = buildString {
    append("Hub does not sandbox extensions: a plugin runs inside Hub's process. ")
    append("It can read the GitHub token saved in Hub, use every permission you granted to Hub, ")
    append("and use root if you approved root for Hub. ")
    if (needsRoot) {
        append("This one also asks for superuser, which means full control of your device. ")
    }
    append("Only install repositories you trust.")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddExtensionScreen(
    state: InstallState,
    developerMode: Boolean,
    onFetch: (String) -> Unit,
    onPrepareLocal: (Uri, String?, Uri, String?) -> Unit,
    onInstall: () -> Unit,
    onDismiss: () -> Unit,
    onOpenInstalled: (InstalledExtension) -> Unit,
    onBack: () -> Unit,
) {
    var url by rememberSaveable { mutableStateOf("") }
    var acknowledged by rememberSaveable(state.pending?.manifest?.id) { mutableStateOf(false) }

    Scaffold(
        containerColor = Color.Transparent,
        // HubApp's outer Scaffold already consumed the system bar insets.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            HubTopBar(
                title = if (state.pending?.updating != null) "Update extension" else "Add extension",
                onBack = onBack,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hubDp(16), vertical = hubDp(8)),
        ) {
            // One phase at a time, drawn straight into the scrolling column. A Crossfade here
            // measured its two panes inside the unbounded scroll height and collapsed them on top
            // of each other, which is what made the Add extension screen unreadable.
            when (state.phase) {
                InstallState.Phase.IDLE -> Intro(
                    url = url,
                    developerMode = developerMode,
                    onUrlChange = { url = it },
                    onFetch = { onFetch(url) },
                    onPrepareLocal = onPrepareLocal,
                )

                InstallState.Phase.LOADING -> LoadingCard("Fetching the latest release…")

                InstallState.Phase.PREVIEW -> state.pending?.let { pending ->
                    PreviewCard(
                        pending = pending,
                        acknowledged = acknowledged,
                        onAcknowledgedChange = { acknowledged = it },
                        onInstall = onInstall,
                        onCancel = onDismiss,
                    )
                }

                InstallState.Phase.INSTALLING -> LoadingCard("Installing ${state.pending?.manifest?.name ?: "extension"}…")

                InstallState.Phase.DONE -> state.installed?.let { extension ->
                    SuccessCard(
                        extension = extension,
                        onOpen = { onOpenInstalled(extension) },
                        onDone = onDismiss,
                    )
                }

                InstallState.Phase.ERROR -> ErrorCard(
                    message = state.error ?: "Something went wrong.",
                    onRetry = { if (url.isNotBlank()) onFetch(url) },
                    onDismiss = onDismiss,
                    canRetry = url.isNotBlank(),
                )
            }
        }
    }
}

@Composable
private fun Intro(
    url: String,
    developerMode: Boolean,
    onUrlChange: (String) -> Unit,
    onFetch: () -> Unit,
    onPrepareLocal: (Uri, String?, Uri, String?) -> Unit,
) {
    val context = LocalContext.current
    var apkPick by remember { mutableStateOf<PickedFile?>(null) }
    var manifestPick by remember { mutableStateOf<PickedFile?>(null) }
    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) apkPick = PickedFile(uri, pickedName(context, uri))
    }
    val manifestPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) manifestPick = PickedFile(uri, pickedName(context, uri))
    }

    Text("Add from GitHub", fontWeight = FontWeight.SemiBold, fontSize = hubSp(20))
    Spacer(Modifier.height(hubDp(6)))
    Text(
        text = "Paste the repository, or a Hub share link, for this extension. Hub downloads the latest release.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = hubSp(13),
    )
    Spacer(Modifier.height(hubDp(14)))
    // The label sits above the field instead of floating inside it, so it never collides with the
    // Paste button or a long link at a large font size.
    Text(
        text = "Repository or Hub link",
        fontSize = hubSp(12),
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(hubDp(6)))
    HubTextField(
        value = url,
        onValueChange = onUrlChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("https://github.com/owner/hub-extension") },
        singleLine = true,
        shape = RoundedCornerShape(hubDp(14)),
        trailingIcon = {
            val clipboard = LocalClipboardManager.current
            HubTextButton(
                onClick = {
                    clipboard.getText()?.text?.trim()?.takeIf { it.isNotEmpty() }?.let(onUrlChange)
                },
                contentPadding = PaddingValues(horizontal = hubDp(8), vertical = hubDp(4)),
            ) { Text("Paste", fontSize = hubSp(12), maxLines = 1) }
        },
    )
    Spacer(Modifier.height(hubDp(16)))
    HubButton(
        onClick = onFetch,
        modifier = Modifier.fillMaxWidth(),
        enabled = url.isNotBlank(),
    ) { Text("Fetch plugin") }

    Spacer(Modifier.height(hubDp(28)))
    HubDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(hubDp(16)))
    Text("Install a local APK", fontWeight = FontWeight.SemiBold, fontSize = hubSp(20))
    Spacer(Modifier.height(hubDp(6)))
    if (!developerMode) {
        Text(
            text = "Local builds have no signature, so this needs Developer mode. Turn on " +
                "Settings → Extensions → Developer mode, then come back.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = hubSp(13),
        )
    } else {
        Text(
            text = "Testing a build from your phone? Pick the compiled plugin .apk and its " +
                "manifest.json. Nothing is downloaded, and Hub still checks the manifest, " +
                "permissions, Android version and entry class.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = hubSp(13),
        )
        Spacer(Modifier.height(hubDp(12)))
        HubOutlinedButton(onClick = { apkPicker.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
            Text(if (apkPick == null) "Choose APK file" else "APK: ${apkPick?.name ?: "chosen file"}")
        }
        Spacer(Modifier.height(hubDp(8)))
        HubOutlinedButton(onClick = { manifestPicker.launch("*/*") }, modifier = Modifier.fillMaxWidth()) {
            Text(
                if (manifestPick == null) "Choose manifest.json"
                else "Manifest: ${manifestPick?.name ?: "chosen file"}",
            )
        }
        Spacer(Modifier.height(hubDp(12)))
        HubButton(
            onClick = {
                val apk = apkPick
                val manifest = manifestPick
                if (apk != null && manifest != null) {
                    onPrepareLocal(apk.uri, apk.name, manifest.uri, manifest.name)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = apkPick != null && manifestPick != null,
        ) { Text("Review local install") }
    }

    Spacer(Modifier.height(hubDp(28)))
    HubDivider(color = MaterialTheme.colorScheme.outlineVariant)
    Spacer(Modifier.height(hubDp(16)))
    Text("What Hub checks before installing", fontWeight = FontWeight.SemiBold, fontSize = hubSp(14))
    Spacer(Modifier.height(hubDp(8)))
    listOf(
        "The repository has a published release with manifest.json and a compiled .apk",
        "The manifest fields are valid and the entry class really exists in the plugin",
        "The release is signed, and the manifest and APK are the exact files that were signed",
        "The extension's minHubVersion is not newer than this Hub",
        "You see every permission it asks for before anything is written to disk",
    ).forEach { line ->
        Row(Modifier.padding(vertical = hubDp(3))) {
            Text("•", color = MaterialTheme.colorScheme.primary, fontSize = hubSp(13))
            Spacer(Modifier.size(hubDp(8)))
            Text(line, fontSize = hubSp(13), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LoadingCard(message: String) {
    HubCard(
        modifier = Modifier.fillMaxWidth().padding(top = hubDp(12)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(hubDp(16)),
    ) {
        Row(
            modifier = Modifier.padding(hubDp(20)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(hubDp(16)),
        ) {
            HubCircularProgress(modifier = Modifier.size(hubDp(22)), strokeWidth = hubDp(2))
            Text(message, fontSize = hubSp(14))
        }
    }
}

@Composable
private fun PreviewCard(
    pending: dev.hub.app.install.PendingInstall,
    acknowledged: Boolean,
    onAcknowledgedChange: (Boolean) -> Unit,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
) {
    val manifest = pending.manifest
    val permissions = manifest.permissionIds.mapNotNull { HubPermission.fromId(it) }
    val needsRoot = permissions.any { it == HubPermission.ROOT }

    HubCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(hubDp(18)),
    ) {
        Column(Modifier.padding(hubDp(18))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(manifest.icon.ifBlank { "🧩" }, fontSize = hubSp(42))
                Spacer(Modifier.size(hubDp(14)))
                Column(Modifier.weight(1f)) {
                    Text(manifest.name, fontWeight = FontWeight.Bold, fontSize = hubSp(20))
                    Text(
                        text = "v${manifest.version} · ${manifest.author.ifBlank { "unknown author" }}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = hubSp(12),
                    )
                }
            }

            if (manifest.description.isNotBlank()) {
                Spacer(Modifier.height(hubDp(12)))
                Text(manifest.description, fontSize = hubSp(13), color = MaterialTheme.colorScheme.onSurface)
            }

            Spacer(Modifier.height(hubDp(12)))
            HubDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(hubDp(12)))

            DetailLine("Repository", pending.repo?.slug ?: "Local file")
            DetailLine(if (pending.local) "Build" else "Release", pending.releaseTag)
            DetailLine("Extension id", manifest.id)
            DetailLine("Entry class", manifest.entryClass)
            DetailLine("Minimum Hub", manifest.minHubVersion)
            if (pending.updating != null) {
                DetailLine("Installed version", pending.updating.version)
            }

            val publisher = pending.publisher
            if (publisher != null) {
                FingerprintLine(publisher.fingerprint)
                if (publisher.newPublisher) {
                    Spacer(Modifier.height(hubDp(8)))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(hubDp(12)),
                    ) {
                        Text(
                            text = if (pending.updating != null) {
                                "This update is the first signed release from this publisher. " +
                                    "Approving pins this key: Hub will refuse any future update that is " +
                                    "signed by a different one."
                            } else {
                                "First install from this publisher. Approving pins this key: Hub will " +
                                    "refuse any future update that is signed by a different one."
                            },
                            fontSize = hubSp(12),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(hubDp(12)),
                        )
                    }
                }
            } else {
                Spacer(Modifier.height(hubDp(8)))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(hubDp(12)),
                ) {
                    Text(
                        text = "Unsigned build allowed by Developer mode. Hub cannot prove who made " +
                            "it, and it cannot be updated over a signed install.",
                        fontSize = hubSp(12),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(hubDp(12)),
                    )
                }
            }

            Spacer(Modifier.height(hubDp(14)))
            Text("Permissions requested", fontWeight = FontWeight.SemiBold, fontSize = hubSp(13))
            Spacer(Modifier.height(hubDp(6)))
            if (permissions.isEmpty()) {
                Text("None. This extension runs without special access.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = hubSp(13))
            } else {
                permissions.forEach { permission ->
                    val dangerous = permission == HubPermission.ROOT
                    Row(Modifier.padding(vertical = hubDp(4))) {
                        HubIcon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = if (dangerous) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(hubDp(16)),
                        )
                        Spacer(Modifier.size(hubDp(8)))
                        Column {
                            Text(permission.title, fontSize = hubSp(13), fontWeight = FontWeight.Medium)
                            Text(permission.description, fontSize = hubSp(11), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (pending.updating != null) {
                val newPermissions = manifest.permissionIds.filter { it !in pending.updating.permissions }
                if (newPermissions.isNotEmpty()) {
                    Spacer(Modifier.height(hubDp(8)))
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(hubDp(12)),
                    ) {
                        Column(Modifier.padding(hubDp(12))) {
                            Text(
                                "New permissions in this update",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = hubSp(12),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                            Spacer(Modifier.height(hubDp(4)))
                            newPermissions.forEach { id ->
                                Text("• $id", fontSize = hubSp(12), color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(hubDp(14)))
            Surface(
                color = if (needsRoot) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(hubDp(12)),
            ) {
                Column(Modifier.padding(hubDp(12))) {
                    Text(
                        text = if (needsRoot) "This extension can run as root" else "Extensions run native code",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = hubSp(12),
                        color = if (needsRoot) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(hubDp(4)))
                    Text(
                        text = installWarningText(needsRoot),
                        fontSize = hubSp(12),
                        color = if (needsRoot) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(hubDp(12)))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = acknowledged,
                        onValueChange = onAcknowledgedChange,
                        role = Role.Checkbox,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HubCheckbox(checked = acknowledged, onCheckedChange = null)
                Spacer(Modifier.size(hubDp(4)))
                Text(
                    text = if (pending.updating != null) "I trust this publisher and want to update" else "I understand and want to install",
                    fontSize = hubSp(13),
                )
            }

            Spacer(Modifier.height(hubDp(10)))
            Row(horizontalArrangement = Arrangement.spacedBy(hubDp(10))) {
                HubOutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                HubButton(
                    onClick = onInstall,
                    modifier = Modifier.weight(1f),
                    enabled = acknowledged,
                ) {
                    Text(if (pending.updating != null) "Update" else "Install")
                }
            }
        }
    }
}

@Composable
private fun SuccessCard(extension: InstalledExtension, onOpen: () -> Unit, onDone: () -> Unit) {
    HubCard(
        modifier = Modifier.fillMaxWidth().padding(top = hubDp(12)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(hubDp(18)),
    ) {
        Column(Modifier.padding(hubDp(20)), horizontalAlignment = Alignment.CenterHorizontally) {
            HubIcon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(hubDp(44)),
            )
            Spacer(Modifier.height(hubDp(10)))
            Text("${extension.name} is installed", fontWeight = FontWeight.SemiBold, fontSize = hubSp(18))
            Text(
                "v${extension.version} · added to your home screen",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = hubSp(13),
            )
            Spacer(Modifier.height(hubDp(18)))
            Row(horizontalArrangement = Arrangement.spacedBy(hubDp(10))) {
                HubOutlinedButton(onClick = onDone, modifier = Modifier.weight(1f)) { Text("Done") }
                HubButton(onClick = onOpen, modifier = Modifier.weight(1f)) { Text("Open") }
            }
        }
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit, onDismiss: () -> Unit, canRetry: Boolean) {
    HubCard(
        modifier = Modifier.fillMaxWidth().padding(top = hubDp(12)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        shape = RoundedCornerShape(hubDp(16)),
    ) {
        Column(Modifier.padding(hubDp(18))) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HubIcon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Spacer(Modifier.size(hubDp(10)))
                Text(
                    "Install failed",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Spacer(Modifier.height(hubDp(8)))
            Text(message, fontSize = hubSp(13), color = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.height(hubDp(12)))
            Row(horizontalArrangement = Arrangement.spacedBy(hubDp(10))) {
                HubTextButton(onClick = onDismiss) { Text("Dismiss") }
                if (canRetry) {
                    HubButton(onClick = onRetry) { Text("Try again") }
                }
            }
        }
    }
}

@Composable
private fun FingerprintLine(fingerprint: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = hubDp(6))) {
        Text(
            "Publisher key fingerprint (SHA-256)",
            fontSize = hubSp(12),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(fingerprint, fontSize = hubSp(12), fontFamily = FontFamily.Monospace)
    }
}

private data class PickedFile(val uri: Uri, val name: String?)

/** The name the file picker shows, used for the checks and the button label. */
private fun pickedName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
}.getOrNull()

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = hubDp(2))) {
        Text(
            label,
            fontSize = hubSp(12),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            // No fixed height: with a large system font size the label was cut in half.
            modifier = Modifier.width(hubDp(108)),
        )
        Text(value, fontSize = hubSp(12), modifier = Modifier.weight(1f))
    }
}
