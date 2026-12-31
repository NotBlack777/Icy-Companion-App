package dev.hub.app.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.accessibility.AccessibilityManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.FileProvider
import dev.hub.app.BuildConfig
import dev.hub.app.data.HubSettings
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.UiAudit
import dev.hub.app.data.UiAuditInput
import dev.hub.app.data.UiCheck
import dev.hub.app.data.UiCheckStatus
import dev.hub.app.data.UiColorPair
import dev.hub.app.ui.theme.*
import java.io.File

/**
 * "Check UI": reads the real screen, font scale, theme and settings, runs the pure UiAudit checks
 * and builds a shareable report. The owner taps this on the phone; no PC or adb is needed.
 */
@Composable
fun UiCheckScreen(
    settings: HubSettings,
    extensions: List<InstalledExtension>,
    onBack: () -> Unit,
    onOpenBenchmark: () -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current.density
    val scheme = MaterialTheme.colorScheme
    val tokens = hubTokens()
    val input = remember(
        settings.theme, settings.palette, settings.activeThemePackId, settings.backgroundEffects,
        settings.appLock, settings.appLockTimeout, settings.advancedMode, extensions,
        configuration.screenWidthDp, configuration.screenHeightDp, configuration.fontScale,
        configuration.orientation, density, scheme, tokens.typography.captionSize,
    ) {
        val pack = settings.activeThemePack
        val layers = pack?.effects.orEmpty()
        val reducedMotion = runCatching {
            AndroidSettings.Global.getFloat(context.contentResolver, AndroidSettings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
        val batterySaver = (context.getSystemService(PowerManager::class.java))?.isPowerSaveMode ?: false
        val screenReaderOn = (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)
            ?.let { it.isEnabled && it.isTouchExplorationEnabled } ?: false
        UiAuditInput(
            widthDp = configuration.screenWidthDp,
            heightDp = configuration.screenHeightDp,
            fontScale = configuration.fontScale,
            density = density,
            landscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE,
            sdkInt = Build.VERSION.SDK_INT,
            themeName = pack?.name ?: settings.palette.name.lowercase().replaceFirstChar { it.uppercase() },
            isThemePack = pack != null,
            colors = listOf(
                UiColorPair("text on background", scheme.onBackground.toArgb().toLong(), scheme.background.toArgb().toLong()),
                UiColorPair("text on surface", scheme.onSurface.toArgb().toLong(), scheme.surface.toArgb().toLong()),
                UiColorPair("secondary text on surface", scheme.onSurfaceVariant.toArgb().toLong(), scheme.surface.toArgb().toLong()),
                UiColorPair("icons on surface", scheme.onSurfaceVariant.toArgb().toLong(), scheme.surface.toArgb().toLong()),
                UiColorPair("accent text on primary", scheme.onPrimary.toArgb().toLong(), scheme.primary.toArgb().toLong()),
                UiColorPair("error text on error", scheme.onError.toArgb().toLong(), scheme.error.toArgb().toLong()),
            ),
            effectsEnabled = settings.backgroundEffects,
            effectLayers = layers.size,
            effectDensity = layers.sumOf { it.density.toDouble() }.toFloat(),
            reducedMotion = reducedMotion,
            batterySaver = batterySaver,
            appLock = settings.appLock,
            appLockTimeout = settings.appLockTimeout,
            advancedMode = settings.advancedMode,
            installed = extensions.size,
            disabled = extensions.count { !it.enabled },
            updatesWaiting = extensions.count { it.updateAvailable },
            screenReaderOn = screenReaderOn,
            touchTargetDp = 48,
            smallestTextSp = tokens.typography.captionSize.value,
        )
    }
    val checks = remember(input) { UiAudit.checks(input) }
    val report = remember(input, checks) { UiAudit.report(input, BuildConfig.VERSION_NAME, checks) }
    val summary = remember(checks) { UiAudit.summary(checks) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = hubDp(16)),
        verticalArrangement = Arrangement.spacedBy(hubDp(10)),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = hubDp(40)),
    ) {
        item(key = "uicheck-top") {
            HubTopBar(
                title = "Check UI",
                onBack = onBack,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(hubDp(8)))
            HubCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(hubDp(14))) {
                    Text("UI report", fontWeight = FontWeight.SemiBold, fontSize = hubSp(16))
                    Spacer(Modifier.height(hubDp(4)))
                    Text(
                        text = summary,
                        fontSize = hubSp(13),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.height(hubDp(4)))
                    Text(
                        text = "${input.widthDp} × ${input.heightDp} dp · font ${"%.2f".format(input.fontScale)}× · ${input.themeName}",
                        fontSize = hubSp(11),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(hubDp(10)))
                    Row(horizontalArrangement = Arrangement.spacedBy(hubDp(8))) {
                        HubButton(onClick = { shareUiReport(context, report) }) { Text("Share report") }
                        HubOutlinedButton(onClick = onOpenBenchmark) { Text("Run benchmarks") }
                    }
                }
            }
        }
        items(checks, key = { it.title }) { check ->
            HubCard(modifier = Modifier.fillMaxWidth()) {
                UiCheckRow(check)
            }
        }
        item(key = "uicheck-foot") {
            Text(
                text = "Open Home, Store, Add extension and each Settings page in portrait and landscape. " +
                    "Look for cut text, overlapping boxes and small tap targets. Use Share report to " +
                    "send the result.",
                fontSize = hubSp(11),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = hubDp(4), vertical = hubDp(6)),
            )
        }
    }
}

@Composable
private fun UiCheckRow(check: UiCheck) {
    val color = when (check.status) {
        UiCheckStatus.PASS -> MaterialTheme.colorScheme.primary
        UiCheckStatus.WARN -> MaterialTheme.colorScheme.error
        UiCheckStatus.FAIL -> MaterialTheme.colorScheme.error
    }
    val tag = when (check.status) {
        UiCheckStatus.PASS -> "PASS"
        UiCheckStatus.WARN -> "WARN"
        UiCheckStatus.FAIL -> "FAIL"
    }
    Column(Modifier.fillMaxWidth().padding(hubDp(14))) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(tag, fontSize = hubSp(10), fontWeight = FontWeight.Bold, color = color)
            Spacer(Modifier.height(hubDp(0)))
            Text(
                text = "  ${check.title}",
                fontSize = hubSp(13),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(hubDp(2)))
        Text(check.detail, fontSize = hubSp(11), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun shareUiReport(context: android.content.Context, report: String) {
    runCatching {
        context.cacheDir.listFiles()
            ?.filter { it.name.startsWith("hub-uicheck-") && it.name.endsWith(".txt") }
            ?.filter { it.lastModified() < System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000 }
            ?.forEach { it.delete() }
        val file = File(context.cacheDir, "hub-uicheck-${System.currentTimeMillis()}.txt")
        file.writeText(report)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share UI report"))
    }.onFailure {
        Toast.makeText(context, "Could not create the report", Toast.LENGTH_SHORT).show()
    }
}
