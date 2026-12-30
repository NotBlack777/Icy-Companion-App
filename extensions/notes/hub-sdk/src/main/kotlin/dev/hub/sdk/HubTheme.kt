package dev.hub.sdk

/**
 * The active Hub theme, exposed to extensions so they can match Hub's look.
 *
 * This is a plain-data snapshot: colors are ARGB integers (use `Color(argb)` in Compose), sizes
 * are density-independent pixels and text sizes are scale-independent pixels. It is refreshed
 * when the extension opens and whenever the theme changes while a session is open.
 *
 * This is an additive, backward-compatible property on `HubContext`: extensions built against
 * older SDKs do not call it, and older hosts that do not provide a theme return [Default].
 */
data class HubTheme(
    val name: String = "Default",
    val dark: Boolean = false,
    val colors: HubThemeColors = HubThemeColors(),
    val shapes: HubThemeShapes = HubThemeShapes(),
    val typography: HubThemeTypography = HubThemeTypography(),
    val spacing: HubThemeSpacing = HubThemeSpacing(),
    val opacity: HubThemeOpacity = HubThemeOpacity(),
    val motion: HubThemeMotion = HubThemeMotion(),
) {
    companion object {
        /** Safe fallback used by hosts that do not provide theme tokens. */
        val Default = HubTheme()
    }
}

/** ARGB color tokens for every Hub UI element. */
data class HubThemeColors(
    val background: Int = 0xFFF5F8F7.toInt(),
    val surface: Int = 0xFFFFFFFF.toInt(),
    val card: Int = 0xFFFFFFFF.toInt(),
    val onCard: Int = 0xFF171C1F.toInt(),
    val text: Int = 0xFF171C1F.toInt(),
    val textSecondary: Int = 0xFF4A5559.toInt(),
    val accent: Int = 0xFF0E7C67.toInt(),
    val onAccent: Int = 0xFFFFFFFF.toInt(),
    val topBar: Int = 0xFFFFFFFF.toInt(),
    val onTopBar: Int = 0xFF171C1F.toInt(),
    val bottomBar: Int = 0xFFFFFFFF.toInt(),
    val onBottomBar: Int = 0xFF171C1F.toInt(),
    val bottomBarSelected: Int = 0xFF0E7C67.toInt(),
    val button: Int = 0xFF0E7C67.toInt(),
    val onButton: Int = 0xFFFFFFFF.toInt(),
    val fab: Int = 0xFF0E7C67.toInt(),
    val onFab: Int = 0xFFFFFFFF.toInt(),
    val chip: Int = 0xFFE2EAE7.toInt(),
    val onChip: Int = 0xFF4A5559.toInt(),
    val selectedChip: Int = 0xFF0E7C67.toInt(),
    val onSelectedChip: Int = 0xFFFFFFFF.toInt(),
    val switchOn: Int = 0xFF0E7C67.toInt(),
    val switchOff: Int = 0xFFE2EAE7.toInt(),
    val switchThumb: Int = 0xFFFFFFFF.toInt(),
    val checkbox: Int = 0xFF0E7C67.toInt(),
    val onCheckbox: Int = 0xFFFFFFFF.toInt(),
    val sliderActive: Int = 0xFF0E7C67.toInt(),
    val sliderInactive: Int = 0xFFE2EAE7.toInt(),
    val sliderThumb: Int = 0xFF0E7C67.toInt(),
    val textField: Int = 0xFFFFFFFF.toInt(),
    val onTextField: Int = 0xFF171C1F.toInt(),
    val textFieldPlaceholder: Int = 0xFF4A5559.toInt(),
    val textFieldBorder: Int = 0xFF7A868B.toInt(),
    val textFieldFocusedBorder: Int = 0xFF0E7C67.toInt(),
    val dialog: Int = 0xFFFFFFFF.toInt(),
    val onDialog: Int = 0xFF171C1F.toInt(),
    val bottomSheet: Int = 0xFFFFFFFF.toInt(),
    val onBottomSheet: Int = 0xFF171C1F.toInt(),
    val menu: Int = 0xFFFFFFFF.toInt(),
    val onMenu: Int = 0xFF171C1F.toInt(),
    val snackbar: Int = 0xFFE2EAE7.toInt(),
    val onSnackbar: Int = 0xFF171C1F.toInt(),
    val progress: Int = 0xFF0E7C67.toInt(),
    val progressTrack: Int = 0xFFE2EAE7.toInt(),
    val list: Int = 0xFFF5F8F7.toInt(),
    val divider: Int = 0xFF4A5559.toInt(),
    val icon: Int = 0xFF4A5559.toInt(),
    val badge: Int = 0xFF0E7C67.toInt(),
    val onBadge: Int = 0xFFFFFFFF.toInt(),
    val error: Int = 0xFFBA1A1A.toInt(),
    val onError: Int = 0xFFFFFFFF.toInt(),
    val errorContainer: Int = 0xFFFFDAD6.toInt(),
    val onErrorContainer: Int = 0xFF410002.toInt(),
    val scrim: Int = 0xFF000000.toInt(),
)

/** Corner radius and border tokens in dp. */
data class HubThemeShapes(
    val cardRadius: Int = 16,
    val buttonRadius: Int = 12,
    val chipRadius: Int = 8,
    val fieldRadius: Int = 14,
    val dialogRadius: Int = 24,
    val sheetRadius: Int = 24,
    val fabRadius: Int = 16,
    val badgeRadius: Int = 8,
    val borderWidth: Int = 0,
    val focusBorderWidth: Int = 2,
)

/** Text tokens: built-in font family choices and a size scale in sp. */
data class HubThemeTypography(
    /** One of: default, sans, serif, mono, cursive. */
    val font: String = "default",
    val scale: Float = 1.0f,
    val displaySize: Int = 30,
    val headlineSize: Int = 24,
    val titleSize: Int = 20,
    val bodySize: Int = 14,
    val labelSize: Int = 12,
    val captionSize: Int = 11,
)

/** Spacing tokens in dp. [scale] multiplies custom spacing values. */
data class HubThemeSpacing(
    val xs: Int = 4,
    val small: Int = 8,
    val medium: Int = 12,
    val large: Int = 16,
    val xLarge: Int = 24,
    val screen: Int = 16,
    val scale: Float = 1.0f,
)

/** Opacity tokens in the 0..1 range. */
data class HubThemeOpacity(
    val disabled: Float = 0.38f,
    val pressed: Float = 0.12f,
    val scrim: Float = 0.4f,
    val surface: Float = 0.94f,
)

/** Press and transition animation tokens. */
data class HubThemeMotion(
    val pressScale: Float = 0.97f,
    val pressMs: Int = 90,
    val transitionMs: Int = 190,
    val enabled: Boolean = true,
)
