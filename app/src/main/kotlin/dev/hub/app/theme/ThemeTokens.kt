package dev.hub.app.theme

import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------------------------
// Format v2 token model (see docs/THEMES.md). Packs stay data-only: colors are #RRGGBB strings,
// sizes are whole dp/sp numbers, opacity and scale are fractions, font is one of the built-in
// families. Every empty color means "derive from the pack's base colors"; every number is
// clamped into its range during validation.
// ---------------------------------------------------------------------------------------------

@Serializable
data class TopBarTokens(
    val color: String = "",
    val content: String = "",
    val height: Int = 56,
    val titleSize: Int = 20,
    val padding: Int = 12,
)

@Serializable
data class BottomBarTokens(
    val color: String = "",
    val content: String = "",
    val selected: String = "",
    val height: Int = 72,
    val iconSize: Int = 24,
    val labelSize: Int = 12,
)

@Serializable
data class CardTokens(
    val color: String = "",
    val content: String = "",
    val borderColor: String = "",
    val radius: Int = 16,
    val borderWidth: Int = 0,
    val elevation: Int = 0,
    val padding: Int = 14,
    val gap: Int = 12,
)

@Serializable
data class ButtonTokens(
    val color: String = "",
    val content: String = "",
    val radius: Int = 12,
    val height: Int = 40,
    val paddingH: Int = 20,
    val paddingV: Int = 8,
    val textSize: Int = 14,
)

@Serializable
data class FabTokens(
    val color: String = "",
    val content: String = "",
    val radius: Int = 16,
    val height: Int = 56,
    val paddingH: Int = 20,
    val iconSize: Int = 20,
    val textSize: Int = 14,
    val elevation: Int = 6,
)

@Serializable
data class ChipTokens(
    val color: String = "",
    val content: String = "",
    val selectedColor: String = "",
    val selectedContent: String = "",
    val radius: Int = 8,
    val height: Int = 32,
    val paddingH: Int = 12,
    val textSize: Int = 12,
)

@Serializable
data class SwitchTokens(
    val on: String = "",
    val off: String = "",
    val thumb: String = "",
    val trackWidth: Int = 52,
    val trackHeight: Int = 32,
)

@Serializable
data class CheckboxTokens(
    val checked: String = "",
    val unchecked: String = "",
    val check: String = "",
    val size: Int = 24,
)

@Serializable
data class SliderTokens(
    val active: String = "",
    val inactive: String = "",
    val thumb: String = "",
    val trackHeight: Int = 4,
)

@Serializable
data class TextFieldTokens(
    val background: String = "",
    val content: String = "",
    val placeholder: String = "",
    val border: String = "",
    val focusedBorder: String = "",
    val radius: Int = 14,
    val borderWidth: Int = 1,
    val minHeight: Int = 56,
    val paddingH: Int = 16,
    val textSize: Int = 14,
)

@Serializable
data class DialogTokens(
    val background: String = "",
    val content: String = "",
    val radius: Int = 24,
    val padding: Int = 24,
    val titleSize: Int = 22,
    val bodySize: Int = 14,
    val elevation: Int = 6,
)

@Serializable
data class BottomSheetTokens(
    val background: String = "",
    val content: String = "",
    val handleColor: String = "",
    val radius: Int = 24,
    val handleWidth: Int = 32,
    val handleHeight: Int = 4,
    val padding: Int = 16,
    val elevation: Int = 1,
)

@Serializable
data class MenuTokens(
    val background: String = "",
    val content: String = "",
    val radius: Int = 12,
    val itemHeight: Int = 48,
    val textSize: Int = 14,
    val elevation: Int = 3,
)

@Serializable
data class SnackbarTokens(
    val background: String = "",
    val content: String = "",
    val radius: Int = 12,
    val padding: Int = 14,
    val textSize: Int = 14,
)

@Serializable
data class ProgressTokens(
    val color: String = "",
    val track: String = "",
    val height: Int = 6,
)

@Serializable
data class ListTokens(
    val background: String = "",
    val itemSpacing: Int = 8,
    val itemPadding: Int = 12,
    val dividerColor: String = "",
    val dividerWidth: Int = 1,
)

@Serializable
data class DividerTokens(
    val color: String = "",
    val width: Int = 1,
)

@Serializable
data class IconTokens(
    val color: String = "",
    val size: Int = 20,
    val smallSize: Int = 16,
)

@Serializable
data class BadgeTokens(
    val background: String = "",
    val content: String = "",
    val radius: Int = 8,
    val paddingH: Int = 8,
    val paddingV: Int = 3,
    val textSize: Int = 10,
)

@Serializable
data class ErrorTokens(
    val color: String = "",
    val onColor: String = "",
    val containerColor: String = "",
    val onContainerColor: String = "",
)

@Serializable
data class TypographyTokens(
    val font: String = "default",
    val scale: Float = 1.0f,
    val displaySize: Int = 30,
    val headlineSize: Int = 24,
    val titleSize: Int = 20,
    val bodySize: Int = 14,
    val labelSize: Int = 12,
    val captionSize: Int = 11,
)

@Serializable
data class SpacingTokens(
    val xs: Int = 4,
    val small: Int = 8,
    val medium: Int = 12,
    val large: Int = 16,
    val xLarge: Int = 24,
    val screen: Int = 16,
    val scale: Float = 1.0f,
)

@Serializable
data class RadiusTokens(
    val card: Int = 16,
    val button: Int = 12,
    val chip: Int = 8,
    val field: Int = 14,
    val dialog: Int = 24,
    val sheet: Int = 24,
    val fab: Int = 16,
    val badge: Int = 8,
)

@Serializable
data class BorderTokens(
    val width: Int = 0,
    val color: String = "",
    val focusWidth: Int = 2,
)

@Serializable
data class ElevationTokens(
    val card: Int = 0,
    val dialog: Int = 6,
    val sheet: Int = 1,
    val fab: Int = 6,
    val menu: Int = 3,
)

@Serializable
data class OpacityTokens(
    val disabled: Float = 0.38f,
    val pressed: Float = 0.12f,
    val scrim: Float = 0.4f,
    val surface: Float = 0.94f,
)

@Serializable
data class MotionTokens(
    val pressScale: Float = 0.97f,
    val pressMs: Int = 90,
    val transitionMs: Int = 190,
    val enabled: Boolean = true,
)

/** Every token for every Hub UI element. All values are validated and clamped on parse. */
@Serializable
data class ThemeTokens(
    val topBar: TopBarTokens = TopBarTokens(),
    val bottomBar: BottomBarTokens = BottomBarTokens(),
    val card: CardTokens = CardTokens(),
    val button: ButtonTokens = ButtonTokens(),
    val fab: FabTokens = FabTokens(),
    val chip: ChipTokens = ChipTokens(),
    val switch: SwitchTokens = SwitchTokens(),
    val checkbox: CheckboxTokens = CheckboxTokens(),
    val slider: SliderTokens = SliderTokens(),
    val textField: TextFieldTokens = TextFieldTokens(),
    val dialog: DialogTokens = DialogTokens(),
    val bottomSheet: BottomSheetTokens = BottomSheetTokens(),
    val menu: MenuTokens = MenuTokens(),
    val snackbar: SnackbarTokens = SnackbarTokens(),
    val progress: ProgressTokens = ProgressTokens(),
    val list: ListTokens = ListTokens(),
    val divider: DividerTokens = DividerTokens(),
    val icon: IconTokens = IconTokens(),
    val badge: BadgeTokens = BadgeTokens(),
    val error: ErrorTokens = ErrorTokens(),
    val typography: TypographyTokens = TypographyTokens(),
    val spacing: SpacingTokens = SpacingTokens(),
    val radius: RadiusTokens = RadiusTokens(),
    val border: BorderTokens = BorderTokens(),
    val elevation: ElevationTokens = ElevationTokens(),
    val opacity: OpacityTokens = OpacityTokens(),
    val motion: MotionTokens = MotionTokens(),
    /** Scrim color behind dialogs and sheets; defaults to black. */
    val scrim: String = "#000000",
)

/** True when no token field differs from the class defaults (a format v1 pack has no tokens). */
internal fun ThemeTokens.looksAbsent(): Boolean = this == ThemeTokens()

internal object TokenRanges {
    const val RADIUS_MAX = 32
    const val BORDER_MAX = 4
    const val PADDING_MAX = 40
    const val HEIGHT_MIN = 24
    const val HEIGHT_MAX = 112
    const val TEXT_MIN = 8
    const val TEXT_MAX = 48
    const val FONT_SCALE_MIN = 0.7f
    const val FONT_SCALE_MAX = 1.6f
    const val SPACING_SCALE_MIN = 0.7f
    const val SPACING_SCALE_MAX = 1.5f
    const val OPACITY_MIN = 0f
    const val OPACITY_MAX = 1f
    const val PRESS_SCALE_MIN = 0.85f
    const val PRESS_SCALE_MAX = 1f
    const val MOTION_MS_MAX = 1000
    const val ELEVATION_MAX = 24
}

/**
 * Fills every empty token color from the pack's base colors, checks every explicit color, and
 * clamps every number. Throws [ThemePackInvalid] with a plain reason for a bad color or contrast.
 */
internal fun normalizeTokens(
    raw: ThemeTokens,
    base: ThemeColors,
    shape: ThemeShape,
    border: ThemeBorder,
    dark: Boolean,
    tokensSupplied: Boolean,
): ThemeTokens {
    val derivedError = if (dark) {
        ErrorTokens("#FFB4AB", "#3B0907", "#5C1713", "#FFDAD6")
    } else {
        ErrorTokens("#BA1A1A", "#FFFFFF", "#FFDAD6", "#410002")
    }

    fun color(label: String, value: String, fallback: String): String {
        val text = value.trim()
        if (text.isEmpty()) return fallback
        if (ThemePacks.rgb(text) == null) {
            throw ThemePackInvalid(
                "The $label token must be a hex color like #1A2B3C (it is \"$text\").",
            )
        }
        return "#" + text.substring(1).uppercase()
    }

    fun explicit(value: String): Boolean = value.trim().isNotEmpty()

    fun check(label: String, fg: String, fgExplicit: Boolean, bg: String, bgExplicit: Boolean) {
        val ratio = ThemePacks.contrastRatio(fg, bg)
        // A color the pack chose must be fully readable (4.5:1). Pairs Hub derives from the v1
        // colors only need the UI-parts floor (3:1) so existing v1 packs keep loading.
        val needed = if (fgExplicit || bgExplicit) ThemePacks.MIN_CONTRAST else ThemePacks.MIN_UI_CONTRAST
        if (ratio < needed) {
            throw ThemePackInvalid(
                "The $label is too hard to read " +
                    "(${"%.1f".format(ratio)}:1, needs $needed:1). Darken or lighten one of them.",
            )
        }
    }

    fun int(value: Int, min: Int, max: Int): Int = value.coerceIn(min, max)
    fun flt(value: Float, min: Float, max: Float): Float =
        if (value.isNaN()) min else value.coerceIn(min, max)

    // v1 packs derive card/button radius and border width from their old shape/border fields.
    val baseCardRadius = if (tokensSupplied) int(raw.card.radius, 0, TokenRanges.RADIUS_MAX)
    else int(shape.cardRadius, 0, TokenRanges.RADIUS_MAX)
    val baseButtonRadius = if (tokensSupplied) int(raw.button.radius, 0, TokenRanges.RADIUS_MAX)
    else int(shape.buttonRadius, 0, TokenRanges.RADIUS_MAX)
    val baseBorderWidth = if (tokensSupplied) int(raw.card.borderWidth, 0, TokenRanges.BORDER_MAX)
    else int(border.width, 0, TokenRanges.BORDER_MAX)

    val topBar = TopBarTokens(
        color = color("topBar.color", raw.topBar.color, base.surface),
        content = color("topBar.content", raw.topBar.content, base.text),
        height = int(raw.topBar.height, TokenRanges.HEIGHT_MIN, TokenRanges.HEIGHT_MAX),
        titleSize = int(raw.topBar.titleSize, TokenRanges.TEXT_MIN, TokenRanges.TEXT_MAX),
        padding = int(raw.topBar.padding, 0, TokenRanges.PADDING_MAX),
    )
    val bottomBar = BottomBarTokens(
        color = color("bottomBar.color", raw.bottomBar.color, base.surface),
        content = color("bottomBar.content", raw.bottomBar.content, base.text),
        selected = color("bottomBar.selected", raw.bottomBar.selected, base.accent),
        height = int(raw.bottomBar.height, TokenRanges.HEIGHT_MIN, TokenRanges.HEIGHT_MAX),
        iconSize = int(raw.bottomBar.iconSize, 12, 40),
        labelSize = int(raw.bottomBar.labelSize, TokenRanges.TEXT_MIN, 24),
    )
    val card = CardTokens(
        color = color("card.color", raw.card.color, base.card),
        content = color("card.content", raw.card.content, base.text),
        borderColor = color("card.borderColor", raw.card.borderColor, base.textSecondary),
        radius = baseCardRadius,
        borderWidth = baseBorderWidth,
        elevation = int(raw.card.elevation, 0, TokenRanges.ELEVATION_MAX),
        padding = int(raw.card.padding, 0, TokenRanges.PADDING_MAX),
        gap = int(raw.card.gap, 0, TokenRanges.PADDING_MAX),
    )
    val button = ButtonTokens(
        color = color("button.color", raw.button.color, base.accent),
        content = color("button.content", raw.button.content, base.onAccent),
        radius = baseButtonRadius,
        height = int(raw.button.height, TokenRanges.HEIGHT_MIN, 72),
        paddingH = int(raw.button.paddingH, 0, TokenRanges.PADDING_MAX),
        paddingV = int(raw.button.paddingV, 0, 24),
        textSize = int(raw.button.textSize, TokenRanges.TEXT_MIN, 24),
    )
    val fab = FabTokens(
        color = color("fab.color", raw.fab.color, base.accent),
        content = color("fab.content", raw.fab.content, base.onAccent),
        radius = int(raw.fab.radius, 0, TokenRanges.RADIUS_MAX),
        height = int(raw.fab.height, TokenRanges.HEIGHT_MIN, TokenRanges.HEIGHT_MAX),
        paddingH = int(raw.fab.paddingH, 0, TokenRanges.PADDING_MAX),
        iconSize = int(raw.fab.iconSize, 12, 36),
        textSize = int(raw.fab.textSize, TokenRanges.TEXT_MIN, 24),
        elevation = int(raw.fab.elevation, 0, TokenRanges.ELEVATION_MAX),
    )
    val chip = ChipTokens(
        color = color("chip.color", raw.chip.color, base.surface),
        content = color("chip.content", raw.chip.content, base.textSecondary),
        selectedColor = color("chip.selectedColor", raw.chip.selectedColor, base.accent),
        selectedContent = color("chip.selectedContent", raw.chip.selectedContent, base.onAccent),
        radius = int(raw.chip.radius, 0, TokenRanges.RADIUS_MAX),
        height = int(raw.chip.height, TokenRanges.HEIGHT_MIN, 56),
        paddingH = int(raw.chip.paddingH, 0, TokenRanges.PADDING_MAX),
        textSize = int(raw.chip.textSize, TokenRanges.TEXT_MIN, 24),
    )
    val switch = SwitchTokens(
        on = color("switch.on", raw.switch.on, base.accent),
        off = color("switch.off", raw.switch.off, base.surface),
        thumb = color("switch.thumb", raw.switch.thumb, base.textSecondary),
        trackWidth = int(raw.switch.trackWidth, 28, 72),
        trackHeight = int(raw.switch.trackHeight, 16, 52),
    )
    val checkbox = CheckboxTokens(
        checked = color("checkbox.checked", raw.checkbox.checked, base.accent),
        unchecked = color("checkbox.unchecked", raw.checkbox.unchecked, base.surface),
        check = color("checkbox.check", raw.checkbox.check, base.onAccent),
        size = int(raw.checkbox.size, 16, 40),
    )
    val slider = SliderTokens(
        active = color("slider.active", raw.slider.active, base.accent),
        inactive = color("slider.inactive", raw.slider.inactive, base.card),
        thumb = color("slider.thumb", raw.slider.thumb, base.accent),
        trackHeight = int(raw.slider.trackHeight, 2, 16),
    )
    val textField = TextFieldTokens(
        background = color("textField.background", raw.textField.background, base.surface),
        content = color("textField.content", raw.textField.content, base.text),
        placeholder = color("textField.placeholder", raw.textField.placeholder, base.textSecondary),
        border = color("textField.border", raw.textField.border, base.textSecondary),
        focusedBorder = color("textField.focusedBorder", raw.textField.focusedBorder, base.accent),
        radius = int(raw.textField.radius, 0, TokenRanges.RADIUS_MAX),
        borderWidth = int(raw.textField.borderWidth, 0, TokenRanges.BORDER_MAX),
        minHeight = int(raw.textField.minHeight, TokenRanges.HEIGHT_MIN, TokenRanges.HEIGHT_MAX),
        paddingH = int(raw.textField.paddingH, 0, TokenRanges.PADDING_MAX),
        textSize = int(raw.textField.textSize, TokenRanges.TEXT_MIN, 24),
    )
    val dialog = DialogTokens(
        background = color("dialog.background", raw.dialog.background, base.card),
        content = color("dialog.content", raw.dialog.content, base.text),
        radius = int(raw.dialog.radius, 0, TokenRanges.RADIUS_MAX),
        padding = int(raw.dialog.padding, 0, TokenRanges.PADDING_MAX),
        titleSize = int(raw.dialog.titleSize, TokenRanges.TEXT_MIN, TokenRanges.TEXT_MAX),
        bodySize = int(raw.dialog.bodySize, TokenRanges.TEXT_MIN, 24),
        elevation = int(raw.dialog.elevation, 0, TokenRanges.ELEVATION_MAX),
    )
    val bottomSheet = BottomSheetTokens(
        background = color("bottomSheet.background", raw.bottomSheet.background, base.surface),
        content = color("bottomSheet.content", raw.bottomSheet.content, base.text),
        handleColor = color("bottomSheet.handleColor", raw.bottomSheet.handleColor, base.textSecondary),
        radius = int(raw.bottomSheet.radius, 0, TokenRanges.RADIUS_MAX),
        handleWidth = int(raw.bottomSheet.handleWidth, 16, 80),
        handleHeight = int(raw.bottomSheet.handleHeight, 2, 12),
        padding = int(raw.bottomSheet.padding, 0, TokenRanges.PADDING_MAX),
        elevation = int(raw.bottomSheet.elevation, 0, TokenRanges.ELEVATION_MAX),
    )
    val menu = MenuTokens(
        background = color("menu.background", raw.menu.background, base.surface),
        content = color("menu.content", raw.menu.content, base.text),
        radius = int(raw.menu.radius, 0, TokenRanges.RADIUS_MAX),
        itemHeight = int(raw.menu.itemHeight, TokenRanges.HEIGHT_MIN, 72),
        textSize = int(raw.menu.textSize, TokenRanges.TEXT_MIN, 24),
        elevation = int(raw.menu.elevation, 0, TokenRanges.ELEVATION_MAX),
    )
    val snackbar = SnackbarTokens(
        background = color("snackbar.background", raw.snackbar.background, base.card),
        content = color("snackbar.content", raw.snackbar.content, base.text),
        radius = int(raw.snackbar.radius, 0, TokenRanges.RADIUS_MAX),
        padding = int(raw.snackbar.padding, 0, TokenRanges.PADDING_MAX),
        textSize = int(raw.snackbar.textSize, TokenRanges.TEXT_MIN, 24),
    )
    val progress = ProgressTokens(
        color = color("progress.color", raw.progress.color, base.accent),
        track = color("progress.track", raw.progress.track, base.card),
        height = int(raw.progress.height, 2, 24),
    )
    val list = ListTokens(
        background = color("list.background", raw.list.background, base.background),
        itemSpacing = int(raw.list.itemSpacing, 0, 32),
        itemPadding = int(raw.list.itemPadding, 0, TokenRanges.PADDING_MAX),
        dividerColor = color("list.dividerColor", raw.list.dividerColor, base.textSecondary),
        dividerWidth = int(raw.list.dividerWidth, 0, TokenRanges.BORDER_MAX),
    )
    val divider = DividerTokens(
        color = color("divider.color", raw.divider.color, base.textSecondary),
        width = int(raw.divider.width, 0, TokenRanges.BORDER_MAX),
    )
    val icon = IconTokens(
        color = color("icon.color", raw.icon.color, base.textSecondary),
        size = int(raw.icon.size, 12, 48),
        smallSize = int(raw.icon.smallSize, 8, 32),
    )
    val badge = BadgeTokens(
        background = color("badge.background", raw.badge.background, base.accent),
        content = color("badge.content", raw.badge.content, base.onAccent),
        radius = int(raw.badge.radius, 0, TokenRanges.RADIUS_MAX),
        paddingH = int(raw.badge.paddingH, 0, 24),
        paddingV = int(raw.badge.paddingV, 0, 12),
        textSize = int(raw.badge.textSize, TokenRanges.TEXT_MIN, 20),
    )
    val error = ErrorTokens(
        color = color("error.color", raw.error.color, derivedError.color),
        onColor = color("error.onColor", raw.error.onColor, derivedError.onColor),
        containerColor = color("error.containerColor", raw.error.containerColor, derivedError.containerColor),
        onContainerColor = color("error.onContainerColor", raw.error.onContainerColor, derivedError.onContainerColor),
    )

    // Contrast checks: every text/background pair Hub draws. Explicit colors need 4.5:1;
    // pairs derived from the base palette need at least 3:1.
    check("top bar text on its background", topBar.content, explicit(raw.topBar.content), topBar.color, explicit(raw.topBar.color))
    check("bottom bar text on its background", bottomBar.content, explicit(raw.bottomBar.content), bottomBar.color, explicit(raw.bottomBar.color))
    check("bottom bar selection", bottomBar.selected, explicit(raw.bottomBar.selected) && explicit(raw.bottomBar.color), bottomBar.color, explicit(raw.bottomBar.color))
    check("card text on its background", card.content, explicit(raw.card.content), card.color, explicit(raw.card.color))
    check("text on the card color", base.text, false, card.color, explicit(raw.card.color))
    check("secondary text on the card color", base.textSecondary, false, card.color, explicit(raw.card.color))
    check("button text on its background", button.content, explicit(raw.button.content), button.color, explicit(raw.button.color))
    check("FAB text on its background", fab.content, explicit(raw.fab.content), fab.color, explicit(raw.fab.color))
    check("chip text on its background", chip.content, explicit(raw.chip.content), chip.color, explicit(raw.chip.color))
    check("selected chip text on its background", chip.selectedContent, explicit(raw.chip.selectedContent), chip.selectedColor, explicit(raw.chip.selectedColor))
    check("text field text on its background", textField.content, explicit(raw.textField.content), textField.background, explicit(raw.textField.background))
    check("dialog text on its background", dialog.content, explicit(raw.dialog.content), dialog.background, explicit(raw.dialog.background))
    check("bottom sheet text on its background", bottomSheet.content, explicit(raw.bottomSheet.content), bottomSheet.background, explicit(raw.bottomSheet.background))
    check("menu text on its background", menu.content, explicit(raw.menu.content), menu.background, explicit(raw.menu.background))
    check("snackbar text on its background", snackbar.content, explicit(raw.snackbar.content), snackbar.background, explicit(raw.snackbar.background))
    check("badge text on its background", badge.content, explicit(raw.badge.content), badge.background, explicit(raw.badge.background))
    check("checkbox check on its background", checkbox.check, explicit(raw.checkbox.check), checkbox.checked, explicit(raw.checkbox.checked))
    check("error text on its background", error.onColor, explicit(raw.error.onColor), error.color, explicit(raw.error.color))
    check("error container text on its background", error.onContainerColor, explicit(raw.error.onContainerColor), error.containerColor, explicit(raw.error.containerColor))

    val font = raw.typography.font.trim().lowercase().let { name ->
        if (name in ALLOWED_FONTS) name else "default"
    }
    val typography = TypographyTokens(
        font = font,
        scale = flt(raw.typography.scale, TokenRanges.FONT_SCALE_MIN, TokenRanges.FONT_SCALE_MAX),
        displaySize = int(raw.typography.displaySize, 20, TokenRanges.TEXT_MAX),
        headlineSize = int(raw.typography.headlineSize, 16, 40),
        titleSize = int(raw.typography.titleSize, 14, 32),
        bodySize = int(raw.typography.bodySize, 10, 22),
        labelSize = int(raw.typography.labelSize, 9, 18),
        captionSize = int(raw.typography.captionSize, 8, 16),
    )
    val spacing = SpacingTokens(
        xs = int(raw.spacing.xs, 0, 16),
        small = int(raw.spacing.small, 0, 24),
        medium = int(raw.spacing.medium, 0, 32),
        large = int(raw.spacing.large, 0, 40),
        xLarge = int(raw.spacing.xLarge, 0, 56),
        screen = int(raw.spacing.screen, 0, 32),
        scale = flt(raw.spacing.scale, TokenRanges.SPACING_SCALE_MIN, TokenRanges.SPACING_SCALE_MAX),
    )
    val radius = RadiusTokens(
        card = baseCardRadius,
        button = baseButtonRadius,
        chip = int(raw.radius.chip, 0, TokenRanges.RADIUS_MAX),
        field = int(raw.radius.field, 0, TokenRanges.RADIUS_MAX),
        dialog = int(raw.radius.dialog, 0, TokenRanges.RADIUS_MAX),
        sheet = int(raw.radius.sheet, 0, TokenRanges.RADIUS_MAX),
        fab = int(raw.radius.fab, 0, TokenRanges.RADIUS_MAX),
        badge = int(raw.radius.badge, 0, TokenRanges.RADIUS_MAX),
    )
    val borderNorm = BorderTokens(
        width = baseBorderWidth,
        color = color("border.color", raw.border.color, card.borderColor),
        focusWidth = int(raw.border.focusWidth, 0, TokenRanges.BORDER_MAX),
    )
    val elevation = ElevationTokens(
        card = int(raw.elevation.card, 0, TokenRanges.ELEVATION_MAX),
        dialog = int(raw.elevation.dialog, 0, TokenRanges.ELEVATION_MAX),
        sheet = int(raw.elevation.sheet, 0, TokenRanges.ELEVATION_MAX),
        fab = int(raw.elevation.fab, 0, TokenRanges.ELEVATION_MAX),
        menu = int(raw.elevation.menu, 0, TokenRanges.ELEVATION_MAX),
    )
    val opacity = OpacityTokens(
        disabled = flt(raw.opacity.disabled, TokenRanges.OPACITY_MIN, TokenRanges.OPACITY_MAX),
        pressed = flt(raw.opacity.pressed, TokenRanges.OPACITY_MIN, TokenRanges.OPACITY_MAX),
        scrim = flt(raw.opacity.scrim, TokenRanges.OPACITY_MIN, TokenRanges.OPACITY_MAX),
        surface = flt(raw.opacity.surface, TokenRanges.OPACITY_MIN, TokenRanges.OPACITY_MAX),
    )
    val motion = MotionTokens(
        pressScale = flt(raw.motion.pressScale, TokenRanges.PRESS_SCALE_MIN, TokenRanges.PRESS_SCALE_MAX),
        pressMs = int(raw.motion.pressMs, 0, TokenRanges.MOTION_MS_MAX),
        transitionMs = int(raw.motion.transitionMs, 0, TokenRanges.MOTION_MS_MAX),
        enabled = raw.motion.enabled,
    )
    val scrim = color("scrim", raw.scrim, "#000000")

    return ThemeTokens(
        topBar = topBar,
        bottomBar = bottomBar,
        card = card,
        button = button,
        fab = fab,
        chip = chip,
        switch = switch,
        checkbox = checkbox,
        slider = slider,
        textField = textField,
        dialog = dialog,
        bottomSheet = bottomSheet,
        menu = menu,
        snackbar = snackbar,
        progress = progress,
        list = list,
        divider = divider,
        icon = icon,
        badge = badge,
        error = error,
        typography = typography,
        spacing = spacing,
        radius = radius,
        border = borderNorm,
        elevation = elevation,
        opacity = opacity,
        motion = motion,
        scrim = scrim,
    )
}

private val ALLOWED_FONTS = setOf("default", "sans", "serif", "mono", "cursive")
