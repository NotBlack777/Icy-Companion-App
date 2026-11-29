package dev.hub.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.hub.app.data.HubPalette
import dev.hub.app.data.ThemeMode

/** Accent colors for one palette. Neutrals are shared so contrast stays predictable. */
private data class Accents(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
)

private val DarkBackground = Color(0xFF0B0F12)
private val DarkSurface = Color(0xFF121A1F)
private val DarkSurfaceVariant = Color(0xFF1C262D)
private val DarkOnSurface = Color(0xFFE6EDF1)
private val DarkOnSurfaceVariant = Color(0xFFA9B6BF)

private val LightBackground = Color(0xFFF5F8F7)
private val LightSurface = Color(0xFFFFFFFF)
private val LightSurfaceVariant = Color(0xFFE2EAE7)
private val LightOnSurface = Color(0xFF171C1F)
private val LightOnSurfaceVariant = Color(0xFF4A5559)

private fun accents(palette: HubPalette, dark: Boolean): Accents = when (palette) {
    HubPalette.AURORA -> if (dark) {
        Accents(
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
        )
    } else {
        Accents(
            primary = Color(0xFF0E7C67),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFA6F2DE),
            onPrimaryContainer = Color(0xFF00201A),
            secondary = Color(0xFF3E6087),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD3E4FF),
            onSecondaryContainer = Color(0xFF001C37),
            tertiary = Color(0xFF7A5900),
            onTertiary = Color.White,
        )
    }

    HubPalette.SUNSET -> if (dark) {
        Accents(
            primary = Color(0xFFFFB59B),
            onPrimary = Color(0xFF5A1B00),
            primaryContainer = Color(0xFF7A2D10),
            onPrimaryContainer = Color(0xFFFFDBCF),
            secondary = Color(0xFFFFD27A),
            onSecondary = Color(0xFF2A1D00),
            secondaryContainer = Color(0xFF5C4300),
            onSecondaryContainer = Color(0xFFFFE9B8),
            tertiary = Color(0xFF9EC7FF),
            onTertiary = Color(0xFF00203C),
        )
    } else {
        Accents(
            primary = Color(0xFFA63D12),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFDBCF),
            onPrimaryContainer = Color(0xFF390C00),
            secondary = Color(0xFF7A5900),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFE9B8),
            onSecondaryContainer = Color(0xFF261A00),
            tertiary = Color(0xFF3E6087),
            onTertiary = Color.White,
        )
    }

    HubPalette.VIOLET -> if (dark) {
        Accents(
            primary = Color(0xFFD3BBFF),
            onPrimary = Color(0xFF35165B),
            primaryContainer = Color(0xFF4C2B77),
            onPrimaryContainer = Color(0xFFEADDFF),
            secondary = Color(0xFFF0B8D8),
            onSecondary = Color(0xFF4A1F3C),
            secondaryContainer = Color(0xFF663050),
            onSecondaryContainer = Color(0xFFFFD9EC),
            tertiary = Color(0xFF9EE7D5),
            onTertiary = Color(0xFF00382E),
        )
    } else {
        Accents(
            primary = Color(0xFF6A3FB5),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFEADDFF),
            onPrimaryContainer = Color(0xFF25005A),
            secondary = Color(0xFF8A4A70),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFFFD9EC),
            onSecondaryContainer = Color(0xFF3A0E2A),
            tertiary = Color(0xFF00695C),
            onTertiary = Color.White,
        )
    }

    HubPalette.OCEAN -> if (dark) {
        Accents(
            primary = Color(0xFF8FD0FF),
            onPrimary = Color(0xFF00344F),
            primaryContainer = Color(0xFF004E70),
            onPrimaryContainer = Color(0xFFCDE8FF),
            secondary = Color(0xFF9EE7D5),
            onSecondary = Color(0xFF00382E),
            secondaryContainer = Color(0xFF005143),
            onSecondaryContainer = Color(0xFFB9F2E4),
            tertiary = Color(0xFFFFD27A),
            onTertiary = Color(0xFF2A1D00),
        )
    } else {
        Accents(
            primary = Color(0xFF00628E),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFCDE8FF),
            onPrimaryContainer = Color(0xFF001E2E),
            secondary = Color(0xFF00695C),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFB9F2E4),
            onSecondaryContainer = Color(0xFF002019),
            tertiary = Color(0xFF7A5900),
            onTertiary = Color.White,
        )
    }
}

private fun hubColorScheme(palette: HubPalette, dark: Boolean): ColorScheme {
    val a = accents(palette, dark)
    return if (dark) {
        darkColorScheme(
            primary = a.primary,
            onPrimary = a.onPrimary,
            primaryContainer = a.primaryContainer,
            onPrimaryContainer = a.onPrimaryContainer,
            secondary = a.secondary,
            onSecondary = a.onSecondary,
            secondaryContainer = a.secondaryContainer,
            onSecondaryContainer = a.onSecondaryContainer,
            tertiary = a.tertiary,
            onTertiary = a.onTertiary,
            background = DarkBackground,
            onBackground = DarkOnSurface,
            surface = DarkSurface,
            onSurface = DarkOnSurface,
            surfaceVariant = DarkSurfaceVariant,
            onSurfaceVariant = DarkOnSurfaceVariant,
            outline = Color(0xFF3A4750),
            outlineVariant = Color(0xFF26313A),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF3B0907),
            errorContainer = Color(0xFF5C1713),
            onErrorContainer = Color(0xFFFFDAD6),
        )
    } else {
        lightColorScheme(
            primary = a.primary,
            onPrimary = a.onPrimary,
            primaryContainer = a.primaryContainer,
            onPrimaryContainer = a.onPrimaryContainer,
            secondary = a.secondary,
            onSecondary = a.onSecondary,
            secondaryContainer = a.secondaryContainer,
            onSecondaryContainer = a.onSecondaryContainer,
            tertiary = a.tertiary,
            onTertiary = a.onTertiary,
            background = LightBackground,
            onBackground = LightOnSurface,
            surface = LightSurface,
            onSurface = LightOnSurface,
            surfaceVariant = LightSurfaceVariant,
            onSurfaceVariant = LightOnSurfaceVariant,
            outline = Color(0xFF7A868B),
            outlineVariant = Color(0xFFD3DDD9),
            error = Color(0xFFBA1A1A),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
        )
    }
}

/** True when the current mode resolves to dark, which the backdrop and bars need to know. */
@Composable
fun isHubDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun HubTheme(mode: ThemeMode, palette: HubPalette, content: @Composable () -> Unit) {
    val dark = isHubDarkTheme(mode)

    // enableEdgeToEdge() only picks the bar icons once. Re-apply them from the resolved theme so
    // switching light/dark (or palette) in Settings keeps the icons readable.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    MaterialTheme(colorScheme = hubColorScheme(palette, dark), content = content)
}

/** Walks out of any Compose context wrappers to the activity that owns the window. */
private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
