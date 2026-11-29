package dev.hub.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.hub.app.data.ThemeMode

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7CE7C4),
    onPrimary = Color(0xFF04261D),
    primaryContainer = Color(0xFF123F34),
    onPrimaryContainer = Color(0xFFADF3DE),
    secondary = Color(0xFF9EC7FF),
    onSecondary = Color(0xFF00203C),
    secondaryContainer = Color(0xFF1B2F44),
    onSecondaryContainer = Color(0xFFD0E4FF),
    tertiary = Color(0xFFFFD27A),
    onTertiary = Color(0xFF2A1D00),
    background = Color(0xFF0B0F12),
    onBackground = Color(0xFFE6EDF1),
    surface = Color(0xFF121A1F),
    onSurface = Color(0xFFE6EDF1),
    surfaceVariant = Color(0xFF1C262D),
    onSurfaceVariant = Color(0xFFA9B6BF),
    outline = Color(0xFF3A4750),
    outlineVariant = Color(0xFF26313A),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF3B0907),
    errorContainer = Color(0xFF5C1713),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF0E7C67),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFA6F2DE),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Color(0xFF3E6087),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3E4FF),
    onSecondaryContainer = Color(0xFF001C37),
    background = Color(0xFFF5F8F7),
    onBackground = Color(0xFF171C1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF171C1F),
    surfaceVariant = Color(0xFFE2EAE7),
    onSurfaceVariant = Color(0xFF4A5559),
    outline = Color(0xFF7A868B),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

@Composable
fun HubTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // enableEdgeToEdge() only picks the bar icons once. Re-apply them from the resolved theme so
    // switching light/dark in Settings keeps the status and navigation icons readable.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}

/** Walks out of any Compose context wrappers to the activity that owns the window. */
private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
