package dev.hub.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.hub.app.data.HubPalette
import dev.hub.app.data.ThemeMode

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
    val scheme = hubColorScheme(palette, dark)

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

    // Compose's default content color is black, so a Text without its own color used to render
    // black on a dark background (the extension names on the home cards, for one). The screens sit
    // on the background, so this is the color they inherit.
    CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Walks out of any Compose context wrappers to the activity that owns the window. */
private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
