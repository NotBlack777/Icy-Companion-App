package dev.hub.app.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import dev.hub.app.data.HubPalette
import dev.hub.app.ui.theme.hubColorScheme

/** A built-in palette resolved to the same [ThemeTokens] shape a theme pack uses. */
data class BuiltInTheme(
    val name: String,
    val dark: Boolean,
    val tokens: ThemeTokens,
)

internal fun colorToHex(color: Color): String =
    "#%06X".format(color.toArgb() and 0xFFFFFF)

/**
 * Hub's own tokens for [palette] in light or dark. Everything a theme pack can tune has a sane
 * default here, so built-in palettes and packs go through the same component path.
 */
fun builtInThemeTokens(palette: HubPalette, dark: Boolean): ThemeTokens {
    val scheme = hubColorScheme(palette, dark)
    val base = ThemeColors(
        background = colorToHex(scheme.background),
        surface = colorToHex(scheme.surface),
        card = colorToHex(scheme.surface),
        text = colorToHex(scheme.onBackground),
        textSecondary = colorToHex(scheme.onSurfaceVariant),
        accent = colorToHex(scheme.primary),
        onAccent = colorToHex(scheme.onPrimary),
    )
    val raw = ThemeTokens(
        chip = ChipTokens(
            color = colorToHex(scheme.surfaceVariant),
            content = colorToHex(scheme.onSurfaceVariant),
            selectedColor = colorToHex(scheme.primary),
            selectedContent = colorToHex(scheme.onPrimary),
        ),
        switch = SwitchTokens(
            on = colorToHex(scheme.primary),
            off = colorToHex(scheme.surfaceVariant),
            thumb = colorToHex(scheme.outline),
        ),
        slider = SliderTokens(
            active = colorToHex(scheme.primary),
            inactive = colorToHex(scheme.surfaceVariant),
            thumb = colorToHex(scheme.primary),
        ),
        textField = TextFieldTokens(
            background = colorToHex(scheme.surface),
            content = colorToHex(scheme.onSurface),
            placeholder = colorToHex(scheme.onSurfaceVariant),
            border = colorToHex(scheme.outline),
            focusedBorder = colorToHex(scheme.primary),
        ),
        card = CardTokens(
            color = colorToHex(scheme.surface),
            content = colorToHex(scheme.onSurface),
            borderColor = colorToHex(scheme.outlineVariant),
        ),
        bottomSheet = BottomSheetTokens(
            background = colorToHex(scheme.surface),
            content = colorToHex(scheme.onSurface),
            handleColor = colorToHex(scheme.outline),
        ),
        menu = MenuTokens(
            background = colorToHex(scheme.surface),
            content = colorToHex(scheme.onSurface),
        ),
        snackbar = SnackbarTokens(
            background = colorToHex(scheme.surfaceVariant),
            content = colorToHex(scheme.onSurface),
        ),
        dialog = DialogTokens(
            background = colorToHex(scheme.surface),
            content = colorToHex(scheme.onSurface),
        ),
        divider = DividerTokens(color = colorToHex(scheme.outlineVariant)),
        border = BorderTokens(color = colorToHex(scheme.outline)),
        error = ErrorTokens(
            color = colorToHex(scheme.error),
            onColor = colorToHex(scheme.onError),
            containerColor = colorToHex(scheme.errorContainer),
            onContainerColor = colorToHex(scheme.onErrorContainer),
        ),
    )
    return normalizeTokens(
        raw = raw,
        base = base,
        shape = ThemeShape(),
        border = ThemeBorder(),
        dark = dark,
        tokensSupplied = true,
    )
}

/** Built-in tokens plus the label shown on Settings and to extensions. */
fun builtInTheme(palette: HubPalette, dark: Boolean): BuiltInTheme = BuiltInTheme(
    name = paletteLabel(palette) + if (dark) " Dark" else " Light",
    dark = dark,
    tokens = builtInThemeTokens(palette, dark),
)

private fun paletteLabel(palette: HubPalette): String = when (palette) {
    HubPalette.AURORA -> "Aurora"
    HubPalette.SUNSET -> "Sunset"
    HubPalette.VIOLET -> "Violet"
    HubPalette.OCEAN -> "Ocean"
}
