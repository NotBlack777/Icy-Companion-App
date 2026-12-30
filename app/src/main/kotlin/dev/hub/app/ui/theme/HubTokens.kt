package dev.hub.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.hub.app.theme.ThemePack
import dev.hub.app.theme.ThemeTokens
import dev.hub.app.theme.builtInTheme
import dev.hub.app.theme.themeColor
import dev.hub.app.theme.themeColorScheme
import dev.hub.app.data.HubPalette
import kotlin.math.roundToInt

/** Compose-ready colors for every Hub UI element. */
data class HubColors(
    val background: Color,
    val surface: Color,
    val card: Color,
    val onCard: Color,
    val text: Color,
    val textSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val topBar: Color,
    val onTopBar: Color,
    val bottomBar: Color,
    val onBottomBar: Color,
    val bottomBarSelected: Color,
    val button: Color,
    val onButton: Color,
    val fab: Color,
    val onFab: Color,
    val chip: Color,
    val onChip: Color,
    val selectedChip: Color,
    val onSelectedChip: Color,
    val switchOn: Color,
    val switchOff: Color,
    val switchThumb: Color,
    val checkbox: Color,
    val onCheckbox: Color,
    val sliderActive: Color,
    val sliderInactive: Color,
    val sliderThumb: Color,
    val textField: Color,
    val onTextField: Color,
    val textFieldPlaceholder: Color,
    val textFieldBorder: Color,
    val textFieldFocusedBorder: Color,
    val dialog: Color,
    val onDialog: Color,
    val bottomSheet: Color,
    val onBottomSheet: Color,
    val sheetHandle: Color,
    val menu: Color,
    val onMenu: Color,
    val snackbar: Color,
    val onSnackbar: Color,
    val progress: Color,
    val progressTrack: Color,
    val list: Color,
    val divider: Color,
    val icon: Color,
    val badge: Color,
    val onBadge: Color,
    val error: Color,
    val onError: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val scrim: Color,
)

/** Component dimensions for every Hub UI element, in dp. */
data class HubSizes(
    val topBarHeight: Dp,
    val topBarPadding: Dp,
    val topBarTitleSize: TextUnit,
    val bottomBarHeight: Dp,
    val bottomBarIconSize: Dp,
    val bottomBarLabelSize: TextUnit,
    val cardPadding: Dp,
    val cardGap: Dp,
    val buttonHeight: Dp,
    val buttonPaddingH: Dp,
    val buttonPaddingV: Dp,
    val buttonTextSize: TextUnit,
    val fabHeight: Dp,
    val fabPaddingH: Dp,
    val fabIconSize: Dp,
    val fabTextSize: TextUnit,
    val chipHeight: Dp,
    val chipPaddingH: Dp,
    val chipTextSize: TextUnit,
    val switchTrackWidth: Dp,
    val switchTrackHeight: Dp,
    val checkboxSize: Dp,
    val sliderTrackHeight: Dp,
    val fieldMinHeight: Dp,
    val fieldPaddingH: Dp,
    val fieldTextSize: TextUnit,
    val dialogPadding: Dp,
    val dialogTitleSize: TextUnit,
    val dialogBodySize: TextUnit,
    val sheetHandleWidth: Dp,
    val sheetHandleHeight: Dp,
    val sheetPadding: Dp,
    val menuItemHeight: Dp,
    val menuTextSize: TextUnit,
    val snackbarPadding: Dp,
    val snackbarTextSize: TextUnit,
    val progressHeight: Dp,
    val listItemSpacing: Dp,
    val listItemPadding: Dp,
    val dividerWidth: Dp,
    val iconSize: Dp,
    val iconSmallSize: Dp,
    val badgePaddingH: Dp,
    val badgePaddingV: Dp,
    val badgeTextSize: TextUnit,
)

/** Corner radii and borders in dp. */
data class HubRadii(
    val card: Dp,
    val button: Dp,
    val chip: Dp,
    val field: Dp,
    val dialog: Dp,
    val sheet: Dp,
    val fab: Dp,
    val badge: Dp,
)

data class HubBorders(
    val width: Dp,
    val color: Color,
    val focusWidth: Dp,
)

/** Typography: built-in font family only, sizes in sp and a scale that multiplies custom text. */
data class HubTypography(
    val fontFamily: FontFamily,
    val scale: Float,
    val displaySize: TextUnit,
    val headlineSize: TextUnit,
    val titleSize: TextUnit,
    val bodySize: TextUnit,
    val labelSize: TextUnit,
    val captionSize: TextUnit,
) {
    val display: TextStyle get() = TextStyle(fontFamily = fontFamily, fontSize = displaySize, fontWeight = FontWeight.Bold)
    val headline: TextStyle get() = TextStyle(fontFamily = fontFamily, fontSize = headlineSize, fontWeight = FontWeight.Bold)
    val title: TextStyle get() = TextStyle(fontFamily = fontFamily, fontSize = titleSize, fontWeight = FontWeight.SemiBold)
    val body: TextStyle get() = TextStyle(fontFamily = fontFamily, fontSize = bodySize)
    val label: TextStyle get() = TextStyle(fontFamily = fontFamily, fontSize = labelSize, fontWeight = FontWeight.Medium)
    val caption: TextStyle get() = TextStyle(fontFamily = fontFamily, fontSize = captionSize)
}

data class HubSpacing(
    val xs: Dp,
    val small: Dp,
    val medium: Dp,
    val large: Dp,
    val xLarge: Dp,
    val screen: Dp,
    val scale: Float,
)

data class HubElevation(
    val card: Dp,
    val dialog: Dp,
    val sheet: Dp,
    val fab: Dp,
    val menu: Dp,
)

data class HubOpacity(
    val disabled: Float,
    val pressed: Float,
    val scrim: Float,
    val surface: Float,
)

data class HubMotion(
    val pressScale: Float,
    val pressMs: Int,
    val transitionMs: Int,
    val enabled: Boolean,
)

/**
 * Every theme token resolved for Compose. Built-in palettes and format v1/v2 theme packs all
 * produce this same object, so every screen and shared component follows one token set.
 */
data class HubTokens(
    val name: String,
    val dark: Boolean,
    val colors: HubColors,
    val sizes: HubSizes,
    val radii: HubRadii,
    val borders: HubBorders,
    val typography: HubTypography,
    val spacing: HubSpacing,
    val elevation: HubElevation,
    val opacity: HubOpacity,
    val motion: HubMotion,
    val colorScheme: ColorScheme,
    val materialTypography: Typography,
    val effects: List<dev.hub.app.theme.EffectSpec>,
) {
    companion object {
        fun from(pack: ThemePack): HubTokens = from(
            name = pack.name,
            dark = pack.dark,
            tokens = pack.tokens,
            scheme = themeColorScheme(pack),
            effects = pack.effects,
        )

        fun builtIn(palette: HubPalette, dark: Boolean): HubTokens {
            val built = builtInTheme(palette, dark)
            return from(
                name = built.name,
                dark = dark,
                tokens = built.tokens,
                scheme = hubColorScheme(palette, dark),
            )
        }

        private fun fontFamily(name: String): FontFamily = when (name) {
            "sans" -> FontFamily.SansSerif
            "serif" -> FontFamily.Serif
            "mono" -> FontFamily.Monospace
            "cursive" -> FontFamily.Cursive
            else -> FontFamily.Default
        }

        fun from(
            name: String,
            dark: Boolean,
            tokens: ThemeTokens,
            scheme: ColorScheme,
            effects: List<dev.hub.app.theme.EffectSpec> = emptyList(),
        ): HubTokens {
            val c = tokens
            val colors = HubColors(
                background = scheme.background,
                surface = scheme.surface,
                card = themeColor(c.card.color),
                onCard = themeColor(c.card.content),
                text = scheme.onBackground,
                textSecondary = scheme.onSurfaceVariant,
                accent = scheme.primary,
                onAccent = scheme.onPrimary,
                topBar = themeColor(c.topBar.color),
                onTopBar = themeColor(c.topBar.content),
                bottomBar = themeColor(c.bottomBar.color),
                onBottomBar = themeColor(c.bottomBar.content),
                bottomBarSelected = themeColor(c.bottomBar.selected),
                button = themeColor(c.button.color),
                onButton = themeColor(c.button.content),
                fab = themeColor(c.fab.color),
                onFab = themeColor(c.fab.content),
                chip = themeColor(c.chip.color),
                onChip = themeColor(c.chip.content),
                selectedChip = themeColor(c.chip.selectedColor),
                onSelectedChip = themeColor(c.chip.selectedContent),
                switchOn = themeColor(c.switch.on),
                switchOff = themeColor(c.switch.off),
                switchThumb = themeColor(c.switch.thumb),
                checkbox = themeColor(c.checkbox.checked),
                onCheckbox = themeColor(c.checkbox.check),
                sliderActive = themeColor(c.slider.active),
                sliderInactive = themeColor(c.slider.inactive),
                sliderThumb = themeColor(c.slider.thumb),
                textField = themeColor(c.textField.background),
                onTextField = themeColor(c.textField.content),
                textFieldPlaceholder = themeColor(c.textField.placeholder),
                textFieldBorder = themeColor(c.textField.border),
                textFieldFocusedBorder = themeColor(c.textField.focusedBorder),
                dialog = themeColor(c.dialog.background),
                onDialog = themeColor(c.dialog.content),
                bottomSheet = themeColor(c.bottomSheet.background),
                onBottomSheet = themeColor(c.bottomSheet.content),
                sheetHandle = themeColor(c.bottomSheet.handleColor),
                menu = themeColor(c.menu.background),
                onMenu = themeColor(c.menu.content),
                snackbar = themeColor(c.snackbar.background),
                onSnackbar = themeColor(c.snackbar.content),
                progress = themeColor(c.progress.color),
                progressTrack = themeColor(c.progress.track),
                list = themeColor(c.list.background),
                divider = themeColor(c.divider.color),
                icon = themeColor(c.icon.color),
                badge = themeColor(c.badge.background),
                onBadge = themeColor(c.badge.content),
                error = themeColor(c.error.color),
                onError = themeColor(c.error.onColor),
                errorContainer = themeColor(c.error.containerColor),
                onErrorContainer = themeColor(c.error.onContainerColor),
                scrim = themeColor(c.scrim),
            )
            val sizes = HubSizes(
                topBarHeight = c.topBar.height.dp,
                topBarPadding = c.topBar.padding.dp,
                topBarTitleSize = c.topBar.titleSize.sp,
                bottomBarHeight = c.bottomBar.height.dp,
                bottomBarIconSize = c.bottomBar.iconSize.dp,
                bottomBarLabelSize = c.bottomBar.labelSize.sp,
                cardPadding = c.card.padding.dp,
                cardGap = c.card.gap.dp,
                buttonHeight = c.button.height.dp,
                buttonPaddingH = c.button.paddingH.dp,
                buttonPaddingV = c.button.paddingV.dp,
                buttonTextSize = c.button.textSize.sp,
                fabHeight = c.fab.height.dp,
                fabPaddingH = c.fab.paddingH.dp,
                fabIconSize = c.fab.iconSize.dp,
                fabTextSize = c.fab.textSize.sp,
                chipHeight = c.chip.height.dp,
                chipPaddingH = c.chip.paddingH.dp,
                chipTextSize = c.chip.textSize.sp,
                switchTrackWidth = c.switch.trackWidth.dp,
                switchTrackHeight = c.switch.trackHeight.dp,
                checkboxSize = c.checkbox.size.dp,
                sliderTrackHeight = c.slider.trackHeight.dp,
                fieldMinHeight = c.textField.minHeight.dp,
                fieldPaddingH = c.textField.paddingH.dp,
                fieldTextSize = c.textField.textSize.sp,
                dialogPadding = c.dialog.padding.dp,
                dialogTitleSize = c.dialog.titleSize.sp,
                dialogBodySize = c.dialog.bodySize.sp,
                sheetHandleWidth = c.bottomSheet.handleWidth.dp,
                sheetHandleHeight = c.bottomSheet.handleHeight.dp,
                sheetPadding = c.bottomSheet.padding.dp,
                menuItemHeight = c.menu.itemHeight.dp,
                menuTextSize = c.menu.textSize.sp,
                snackbarPadding = c.snackbar.padding.dp,
                snackbarTextSize = c.snackbar.textSize.sp,
                progressHeight = c.progress.height.dp,
                listItemSpacing = c.list.itemSpacing.dp,
                listItemPadding = c.list.itemPadding.dp,
                dividerWidth = c.divider.width.dp,
                iconSize = c.icon.size.dp,
                iconSmallSize = c.icon.smallSize.dp,
                badgePaddingH = c.badge.paddingH.dp,
                badgePaddingV = c.badge.paddingV.dp,
                badgeTextSize = c.badge.textSize.sp,
            )
            val radii = HubRadii(
                card = c.radius.card.dp,
                button = c.radius.button.dp,
                chip = c.radius.chip.dp,
                field = c.radius.field.dp,
                dialog = c.radius.dialog.dp,
                sheet = c.radius.sheet.dp,
                fab = c.radius.fab.dp,
                badge = c.radius.badge.dp,
            )
            val borders = HubBorders(
                width = c.border.width.dp,
                color = themeColor(c.border.color),
                focusWidth = c.border.focusWidth.dp,
            )
            val family = fontFamily(c.typography.font)
            val type = HubTypography(
                fontFamily = family,
                scale = c.typography.scale,
                displaySize = c.typography.displaySize.sp,
                headlineSize = c.typography.headlineSize.sp,
                titleSize = c.typography.titleSize.sp,
                bodySize = c.typography.bodySize.sp,
                labelSize = c.typography.labelSize.sp,
                captionSize = c.typography.captionSize.sp,
            )
            val spacing = HubSpacing(
                xs = c.spacing.xs.dp,
                small = c.spacing.small.dp,
                medium = c.spacing.medium.dp,
                large = c.spacing.large.dp,
                xLarge = c.spacing.xLarge.dp,
                screen = c.spacing.screen.dp,
                scale = c.spacing.scale,
            )
            val elevation = HubElevation(
                card = c.elevation.card.dp,
                dialog = c.elevation.dialog.dp,
                sheet = c.elevation.sheet.dp,
                fab = c.elevation.fab.dp,
                menu = c.elevation.menu.dp,
            )
            val opacity = HubOpacity(
                disabled = c.opacity.disabled,
                pressed = c.opacity.pressed,
                scrim = c.opacity.scrim,
                surface = c.opacity.surface,
            )
            val motion = HubMotion(
                pressScale = c.motion.pressScale,
                pressMs = c.motion.pressMs,
                transitionMs = c.motion.transitionMs,
                enabled = c.motion.enabled,
            )
            // Material components follow the same tokens: colors from the pack scheme plus the
            // token error colors; type sizes from the typography scale.
            val materialType = Typography(
                displayLarge = type.display,
                headlineLarge = type.headline,
                headlineMedium = type.headline,
                headlineSmall = type.title,
                titleLarge = type.title,
                titleMedium = type.title.copy(fontWeight = FontWeight.Normal),
                titleSmall = type.label,
                bodyLarge = type.body,
                bodyMedium = type.body,
                bodySmall = type.caption,
                labelLarge = type.label,
                labelMedium = type.label,
                labelSmall = type.caption,
            )
            return HubTokens(
                name = name,
                dark = dark,
                effects = effects,
                colors = colors,
                sizes = sizes,
                radii = radii,
                borders = borders,
                typography = type,
                spacing = spacing,
                elevation = elevation,
                opacity = opacity,
                motion = motion,
                colorScheme = scheme,
                materialTypography = materialType,
            )
        }

    }
}

/** The active theme tokens. Every shared component and screen helper reads this. */
val LocalHubTokens = staticCompositionLocalOf { HubTokens.builtIn(HubPalette.AURORA, false) }

@Composable
fun hubTokens(): HubTokens = LocalHubTokens.current

/** Scales a design dp value by the theme's spacing scale (v2 `spacing.scale`). */
@Composable
fun hubDp(value: Int): Dp {
    val scale = LocalHubTokens.current.spacing.scale
    return (value * scale).dp
}

/** Scales a design sp value by the theme's typography scale (v2 `typography.scale`). */
@Composable
fun hubSp(value: Int): TextUnit {
    val scale = LocalHubTokens.current.typography.scale
    return (value * scale).roundToInt().coerceAtLeast(1).sp
}
