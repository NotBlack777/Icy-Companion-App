package dev.hub.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import dev.hub.app.data.HubPalette
import dev.hub.app.data.ThemeMode
import dev.hub.app.display.findActivity
import dev.hub.app.theme.ThemePack

/** Card outline width from the active tokens; zero means no outline. */
val LocalHubBorderWidth = staticCompositionLocalOf { 0.dp }

/** Corner shape for Hub's cards, taken from the active token set. */
val LocalHubCardShape = staticCompositionLocalOf { RoundedCornerShape(16.dp) }

/** True when the current mode resolves to dark, which the backdrop and bars need to know. */
@Composable
fun isHubDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun HubTheme(
    mode: ThemeMode,
    palette: HubPalette,
    themePack: ThemePack? = null,
    content: @Composable () -> Unit,
) {
    // A theme pack declares its own light/dark base; without one the user's mode decides.
    val dark = themePack?.dark ?: isHubDarkTheme(mode)
    val tokens = if (themePack != null) {
        HubTokens.from(themePack)
    } else {
        HubTokens.builtIn(palette, dark)
    }
    val scheme = tokens.colorScheme
    val cardShape = RoundedCornerShape(tokens.radii.card)
    val buttonShape = RoundedCornerShape(tokens.radii.button)
    val shapes = if (themePack == null) {
        // Built-in palettes still use tokens for every shared component; Material's own shapes
        // follow the same radii so the two never disagree.
        Shapes(
            extraSmall = buttonShape,
            small = buttonShape,
            medium = cardShape,
            large = cardShape,
            extraLarge = cardShape,
        )
    } else {
        Shapes(
            extraSmall = buttonShape,
            small = buttonShape,
            medium = cardShape,
            large = cardShape,
            extraLarge = RoundedCornerShape(tokens.radii.dialog),
        )
    }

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
    // black on a dark background. Text without an explicit style inherits the token font family
    // from LocalTextStyle.
    CompositionLocalProvider(
        LocalContentColor provides scheme.onBackground,
        LocalTextStyle provides tokens.materialTypography.bodyLarge,
        LocalHubTokens provides tokens,
        LocalHubBorderWidth provides tokens.borders.width,
        LocalHubCardShape provides cardShape,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = shapes,
            typography = tokens.materialTypography,
            content = content,
        )
    }
}
