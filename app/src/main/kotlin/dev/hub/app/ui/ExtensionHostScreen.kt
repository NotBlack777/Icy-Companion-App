package dev.hub.app.ui

import dev.hub.app.ui.theme.*

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import dev.hub.app.AppContainer
import dev.hub.app.data.InstalledExtension
import dev.hub.app.plugin.PluginRuntime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Hosts one plugin fullscreen.
 *
 * Every call into plugin code is guarded: a throw from onCreate, from composition or from a
 * lifecycle method shows an error screen instead of taking Hub down. A hard process crash is
 * caught on the next launch by the session marker.
 */
@Composable
fun ExtensionHostScreen(
    container: AppContainer,
    record: InstalledExtension,
    safeMode: Boolean,
    onClose: () -> Unit,
    onUninstall: () -> Unit,
    onCrash: (dev.hub.app.data.CrashInfo?, Boolean) -> Unit,
) {
    var attempt by remember(record.id) { mutableIntStateOf(0) }
    // Loading a plugin the first time reads the APK and runs onCreate. That happens on the IO
    // dispatcher so a slow plugin cannot freeze the screen; a cached session still returns fast.
    var opened by remember(record.id) { mutableStateOf<PluginRuntime.OpenResult?>(null) }
    var loading by remember(record.id) { mutableStateOf(!(safeMode || !record.enabled)) }

    LaunchedEffect(record.id, attempt, safeMode) {
        if (safeMode || !record.enabled) {
            opened = null
            loading = false
            return@LaunchedEffect
        }
        loading = true
        opened = null
        val result = withContext(Dispatchers.IO) {
            // Mark the launch before any plugin code runs: if loading or onCreate kills the
            // process, the next start still counts a strike against this extension.
            container.sessionMarker.mark(record.id)
            // A cached extension comes back instantly; otherwise the APK is loaded here.
            val open = container.cache.open(record, onClose)
            if (open is PluginRuntime.OpenResult.Failed) container.sessionMarker.clear()
            open
        }
        opened = result
        loading = false
    }
    val session = (opened as? PluginRuntime.OpenResult.Ready)?.session
    val openError = (opened as? PluginRuntime.OpenResult.Failed)?.message

    LaunchedEffect(opened) {
        val result = opened
        if (result is PluginRuntime.OpenResult.Failed) onCrash(result.crash, result.countsAsCrash)
    }

    // The marker stays on disk for as long as the plugin is on screen. If the process dies here,
    // the next launch counts a strike against the extension instead of blaming Hub. The cache
    // owns the session now, so leaving normally only clears the marker: the leave flow already
    // parked or closed the session. A screen that disappears some other way (the activity was
    // recreated) closes its still-active session so no plugin keeps running undrawn.
    DisposableEffect(session) {
        onDispose {
            container.sessionMarker.clear()
            if (session != null) container.cache.closeIfActive(session)
        }
    }

    LaunchedEffect(session) {
        if (session != null) {
            container.sessionMarker.mark(record.id)
            session.resume()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        session?.let {
            container.sessionMarker.mark(record.id)
            it.resume()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        container.sessionMarker.clear()
        session?.pause()
    }

    when {
        safeMode -> BlockedScreen(
            title = "Safe mode is on",
            message = "Extensions are paused. Turn safe mode off in Settings to open ${record.name}.",
            onClose = onClose,
            onUninstall = null,
        )

        !record.enabled -> BlockedScreen(
            title = "${record.name} is disabled",
            message = "It crashed while launching ${record.launchCrashes} time(s), so Hub turned it off. " +
                "You can re-enable it from its info sheet on the home screen, or uninstall it.",
            onClose = onClose,
            onUninstall = onUninstall,
        )

        loading -> Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                HubCircularProgress()
                Spacer(Modifier.height(hubDp(12)))
                Text("Opening ${record.name}…", fontSize = hubSp(13), color = MaterialTheme.colorScheme.onBackground)
            }
        }

        session == null -> CrashScreen(
            name = record.name,
            message = openError ?: "The plugin did not start.",
            canRetry = !safeMode,
            onRetry = { attempt++ },
            onClose = onClose,
            onUninstall = onUninstall,
        )

        else -> Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            session.instance.Content()
            Surface(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(hubDp(10))
                    .size(hubDp(48))
                    .clickable(role = Role.Button, onClickLabel = "Close ${record.name}", onClick = onClose),
                shape = CircleShape,
                color = hubTokens().colors.topBar.copy(alpha = hubTokens().opacity.surface),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    HubIcon(
                        Icons.Default.Close,
                        contentDescription = "Close ${record.name}",
                        tint = hubTokens().colors.onTopBar,
                        modifier = Modifier.size(hubDp(18)),
                    )
                }
            }
        }
    }
}

@Composable
private fun CrashScreen(
    name: String,
    message: String,
    canRetry: Boolean,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onUninstall: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(hubDp(24)),
        contentAlignment = Alignment.Center,
    ) {
        HubCard(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(hubDp(18)),
        ) {
            Column(
                modifier = Modifier.padding(hubDp(20)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HubIcon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(hubDp(36)),
                )
                Spacer(Modifier.height(hubDp(10)))
                Text("$name crashed", fontWeight = FontWeight.SemiBold, fontSize = hubSp(18))
                Spacer(Modifier.height(hubDp(8)))
                Text(
                    text = message,
                    fontSize = hubSp(12),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(hubDp(8)))
                Text(
                    text = "Hub caught this. One more launch crash disables the extension automatically.",
                    fontSize = hubSp(11),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(hubDp(18)))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(hubDp(10)),
                ) {
                    HubOutlinedButton(onClick = onClose, modifier = Modifier.weight(1f)) { Text("Close") }
                    if (canRetry) {
                        HubButton(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("Retry") }
                    } else {
                        HubButton(onClick = onUninstall, modifier = Modifier.weight(1f)) { Text("Uninstall") }
                    }
                }
                if (canRetry) {
                    Spacer(Modifier.height(hubDp(8)))
                    Text(
                        text = "Uninstall ${name}",
                        fontSize = hubSp(12),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button, onClickLabel = "Uninstall ${name}", onClick = onUninstall)
                            .padding(vertical = hubDp(6)),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun BlockedScreen(
    title: String,
    message: String,
    onClose: () -> Unit,
    onUninstall: (() -> Unit)?,
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(hubDp(24)),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = hubSp(18))
            Spacer(Modifier.height(hubDp(8)))
            Text(
                text = message,
                fontSize = hubSp(13),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(hubDp(18)))
            Row(horizontalArrangement = Arrangement.spacedBy(hubDp(10))) {
                HubButton(onClick = onClose) { Text("Back to Hub") }
                if (onUninstall != null) {
                    HubOutlinedButton(onClick = onUninstall) { Text("Uninstall") }
                }
            }
        }
    }
}
