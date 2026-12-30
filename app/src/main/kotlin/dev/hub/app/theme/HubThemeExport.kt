package dev.hub.app.theme

import androidx.compose.ui.graphics.toArgb
import dev.hub.app.data.HubSettings
import dev.hub.app.data.ThemeMode
import dev.hub.sdk.HubTheme
import dev.hub.sdk.HubThemeColors
import dev.hub.sdk.HubThemeMotion
import dev.hub.sdk.HubThemeOpacity
import dev.hub.sdk.HubThemeShapes
import dev.hub.sdk.HubThemeSpacing
import dev.hub.sdk.HubThemeTypography

/**
 * The active tokens for [settings], resolved against the system light/dark mode. Shared by the
 * Compose theme and the theme snapshot handed to extensions through `HubContext.theme`.
 */
fun activeThemeTokens(settings: HubSettings, systemDark: Boolean): ThemeTokens {
    val pack = settings.activeThemePack
    if (pack != null) return pack.tokens
    val dark = when (settings.theme) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    return builtInThemeTokens(settings.palette, dark)
}

/** Converts Hub's active theme tokens into the plain-data snapshot exposed by `hub-sdk`. */
fun hubThemeFor(settings: HubSettings, systemDark: Boolean): HubTheme {
    val pack = settings.activeThemePack
    val dark = pack?.dark ?: when (settings.theme) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val name = pack?.name ?: builtInTheme(settings.palette, dark).name
    val t = activeThemeTokens(settings, systemDark)
    fun argb(hex: String): Int = themeColor(hex).toArgb()
    return HubTheme(
        name = name,
        dark = dark,
        colors = HubThemeColors(
            background = argb(if (pack != null) pack.colors.background else t.list.background),
            surface = argb(t.topBar.color),
            card = argb(t.card.color),
            onCard = argb(t.card.content),
            text = argb(if (pack != null) pack.colors.text else t.card.content),
            textSecondary = argb(if (pack != null) pack.colors.textSecondary else t.chip.content),
            accent = argb(t.button.color),
            onAccent = argb(t.button.content),
            topBar = argb(t.topBar.color),
            onTopBar = argb(t.topBar.content),
            bottomBar = argb(t.bottomBar.color),
            onBottomBar = argb(t.bottomBar.content),
            bottomBarSelected = argb(t.bottomBar.selected),
            button = argb(t.button.color),
            onButton = argb(t.button.content),
            fab = argb(t.fab.color),
            onFab = argb(t.fab.content),
            chip = argb(t.chip.color),
            onChip = argb(t.chip.content),
            selectedChip = argb(t.chip.selectedColor),
            onSelectedChip = argb(t.chip.selectedContent),
            switchOn = argb(t.switch.on),
            switchOff = argb(t.switch.off),
            switchThumb = argb(t.switch.thumb),
            checkbox = argb(t.checkbox.checked),
            onCheckbox = argb(t.checkbox.check),
            sliderActive = argb(t.slider.active),
            sliderInactive = argb(t.slider.inactive),
            sliderThumb = argb(t.slider.thumb),
            textField = argb(t.textField.background),
            onTextField = argb(t.textField.content),
            textFieldPlaceholder = argb(t.textField.placeholder),
            textFieldBorder = argb(t.textField.border),
            textFieldFocusedBorder = argb(t.textField.focusedBorder),
            dialog = argb(t.dialog.background),
            onDialog = argb(t.dialog.content),
            bottomSheet = argb(t.bottomSheet.background),
            onBottomSheet = argb(t.bottomSheet.content),
            menu = argb(t.menu.background),
            onMenu = argb(t.menu.content),
            snackbar = argb(t.snackbar.background),
            onSnackbar = argb(t.snackbar.content),
            progress = argb(t.progress.color),
            progressTrack = argb(t.progress.track),
            list = argb(t.list.background),
            divider = argb(t.divider.color),
            icon = argb(t.icon.color),
            badge = argb(t.badge.background),
            onBadge = argb(t.badge.content),
            error = argb(t.error.color),
            onError = argb(t.error.onColor),
            errorContainer = argb(t.error.containerColor),
            onErrorContainer = argb(t.error.onContainerColor),
            scrim = argb(t.scrim),
        ),
        shapes = HubThemeShapes(
            cardRadius = t.radius.card,
            buttonRadius = t.radius.button,
            chipRadius = t.radius.chip,
            fieldRadius = t.radius.field,
            dialogRadius = t.radius.dialog,
            sheetRadius = t.radius.sheet,
            fabRadius = t.radius.fab,
            badgeRadius = t.radius.badge,
            borderWidth = t.border.width,
            focusBorderWidth = t.border.focusWidth,
        ),
        typography = HubThemeTypography(
            font = t.typography.font,
            scale = t.typography.scale,
            displaySize = t.typography.displaySize,
            headlineSize = t.typography.headlineSize,
            titleSize = t.typography.titleSize,
            bodySize = t.typography.bodySize,
            labelSize = t.typography.labelSize,
            captionSize = t.typography.captionSize,
        ),
        spacing = HubThemeSpacing(
            xs = t.spacing.xs,
            small = t.spacing.small,
            medium = t.spacing.medium,
            large = t.spacing.large,
            xLarge = t.spacing.xLarge,
            screen = t.spacing.screen,
            scale = t.spacing.scale,
        ),
        opacity = HubThemeOpacity(
            disabled = t.opacity.disabled,
            pressed = t.opacity.pressed,
            scrim = t.opacity.scrim,
            surface = t.opacity.surface,
        ),
        motion = HubThemeMotion(
            pressScale = t.motion.pressScale,
            pressMs = t.motion.pressMs,
            transitionMs = t.motion.transitionMs,
            enabled = t.motion.enabled,
        ),
    )
}
