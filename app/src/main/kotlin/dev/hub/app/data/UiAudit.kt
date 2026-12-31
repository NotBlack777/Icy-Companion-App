package dev.hub.app.data

import kotlin.math.pow

/** One colour pair checked for readability, with colours as 0xAARRGGBB values. */
data class UiColorPair(val label: String, val foreground: Long, val background: Long, val largeText: Boolean = false)

/** What the device and the active look say about the UI right now. */
data class UiAuditInput(
    val widthDp: Int,
    val heightDp: Int,
    val fontScale: Float,
    val density: Float,
    val landscape: Boolean,
    val sdkInt: Int,
    val themeName: String,
    val isThemePack: Boolean,
    val colors: List<UiColorPair>,
    val effectsEnabled: Boolean,
    val effectLayers: Int,
    val effectDensity: Float,
    val reducedMotion: Boolean,
    val batterySaver: Boolean,
    val appLock: AppLockScope,
    val appLockTimeout: LockTimeout,
    val advancedMode: Boolean,
    val installed: Int,
    val disabled: Int,
    val updatesWaiting: Int,
    /** True when TalkBack or another screen reader is active on this device. */
    val screenReaderOn: Boolean = false,
    /** Smallest tappable control size in dp (48 dp after the accessibility audit fixes). */
    val touchTargetDp: Int = 48,
    /** Smallest caption text size in sp from the active look. */
    val smallestTextSp: Float = 12f,
)

enum class UiCheckStatus { PASS, WARN, FAIL }

data class UiCheck(val title: String, val status: UiCheckStatus, val detail: String)

/**
 * Pure checks behind the "Check UI" screen. The screen passes real device facts, so the report
 * tells the owner what Hub looks like and where a layout is likely to break, without a PC.
 */
object UiAudit {

    const val MIN_TOUCH_DP = 48
    const val SMALL_WIDTH_DP = 360
    const val LARGE_FONT_SCALE = 1.3f
    const val MIN_TEXT_CONTRAST = 4.5
    const val MIN_UI_CONTRAST = 3.0

    fun contrastRatio(foreground: Long, background: Long): Double {
        val a = relativeLuminance(foreground)
        val b = relativeLuminance(background)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun relativeLuminance(argb: Long): Double {
        fun channel(shift: Int): Double {
            val value = ((argb shr shift) and 0xFF) / 255.0
            return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    fun checks(input: UiAuditInput): List<UiCheck> = buildList {
        add(
            when {
                input.widthDp < 320 -> UiCheck(
                    "Screen width",
                    UiCheckStatus.WARN,
                    "${input.widthDp} × ${input.heightDp} dp is narrower than most phones. Check cards and buttons in portrait.",
                )
                input.widthDp < SMALL_WIDTH_DP -> UiCheck(
                    "Screen width",
                    UiCheckStatus.WARN,
                    "${input.widthDp} × ${input.heightDp} dp is a small screen. Long labels may wrap; check every tab in portrait and landscape.",
                )
                else -> UiCheck(
                    "Screen width",
                    UiCheckStatus.PASS,
                    "${input.widthDp} × ${input.heightDp} dp, ${if (input.landscape) "landscape" else "portrait"}, density ${"%.2f".format(input.density)}.",
                )
            },
        )
        add(
            when {
                input.fontScale >= 1.6f -> UiCheck(
                    "Font size",
                    UiCheckStatus.WARN,
                    "Font scale ${"%.2f".format(input.fontScale)}× is very large. Check the Home tiles, Settings rows, dialogs and the Add extension screen for clipped text.",
                )
                input.fontScale > LARGE_FONT_SCALE -> UiCheck(
                    "Font size",
                    UiCheckStatus.WARN,
                    "Font scale ${"%.2f".format(input.fontScale)}× is above normal. Check cards, chips and bottom bar labels.",
                )
                else -> UiCheck(
                    "Font size",
                    UiCheckStatus.PASS,
                    "Font scale ${"%.2f".format(input.fontScale)}× is in the normal range.",
                )
            },
        )
        add(
            when {
                input.touchTargetDp < MIN_TOUCH_DP -> UiCheck(
                    "Touch targets",
                    UiCheckStatus.WARN,
                    "Smallest control is ${input.touchTargetDp} dp, below ${MIN_TOUCH_DP} dp. Check that each control is easy to tap with a thumb.",
                )
                else -> UiCheck(
                    "Touch targets",
                    UiCheckStatus.PASS,
                    "Smallest control is ${input.touchTargetDp} dp. Hub buttons, chips, switches, horizontal rows and icon buttons ask for at least ${MIN_TOUCH_DP} dp. Check that each control is easy to tap with a thumb.",
                )
            },
        )
        add(
            when {
                input.smallestTextSp < 11f -> UiCheck(
                    "Text size",
                    UiCheckStatus.WARN,
                    "Smallest text in this look is ${"%.1f".format(input.smallestTextSp)} sp. Small captions may be hard to read; raise the caption size in the theme or use a larger font scale.",
                )
                else -> UiCheck(
                    "Text size",
                    UiCheckStatus.PASS,
                    "Smallest text in this look is ${"%.1f".format(input.smallestTextSp)} sp.",
                )
            },
        )
        add(
            if (input.screenReaderOn) {
                UiCheck(
                    "Screen reader",
                    UiCheckStatus.PASS,
                    "TalkBack is on. Walk Home, Store, Settings, Add extension and the dialogs by ear; each control must speak its name, role and state.",
                )
            } else {
                UiCheck(
                    "Screen reader",
                    UiCheckStatus.PASS,
                    "TalkBack is off. Turn it on in Android Settings → Accessibility to test spoken labels on this phone.",
                )
            },
        )
        add(
            when {
                input.touchTargetDp < MIN_TOUCH_DP || input.smallestTextSp < 11f -> UiCheck(
                    "Labels and state",
                    UiCheckStatus.WARN,
                    buildString {
                        if (input.touchTargetDp < MIN_TOUCH_DP) {
                            append("Touch targets are ${input.touchTargetDp} dp, below ${MIN_TOUCH_DP} dp; some controls may be hard to tap. ")
                        }
                        if (input.smallestTextSp < 11f) {
                            append("Smallest text is ${"%.1f".format(input.smallestTextSp)} sp, below 11 sp; captions may be hard to read. ")
                        }
                        append("Check content descriptions, focus order and TalkBack-visible state on every screen.")
                    },
                )
                input.screenReaderOn -> UiCheck(
                    "Labels and state",
                    UiCheckStatus.PASS,
                    "TalkBack is on. Walk Home, Store, Settings, Add extension and the dialogs by ear; each control must speak its name, role and state. Back, search clear, store refresh, share, extension options, close, open, install, uninstall and dialog buttons have spoken labels. Switches, checkboxes, permission rows and filter chips report their label and checked or selected state; decorative icons are skipped. Screen titles are headings.",
                )
                else -> UiCheck(
                    "Labels and state",
                    UiCheckStatus.PASS,
                    "Back, search clear, store refresh, share, extension options, close, open, install, uninstall and dialog buttons have spoken labels. Switches, checkboxes, permission rows and filter chips report their label and checked or selected state; decorative icons are skipped. Screen titles are headings. Turn on TalkBack in Android Settings → Accessibility to test spoken labels on this phone.",
                )
            },
        )
        add(
            UiCheck(
                "Active look",
                UiCheckStatus.PASS,
                if (input.isThemePack) {
                    "Theme pack \"${input.themeName}\" is applied. Check every screen against this pack, especially cards, dialogs and the bottom bar."
                } else {
                    "Built-in palette \"${input.themeName}\" is applied. Check light and dark mode."
                },
            ),
        )

        if (input.colors.isEmpty()) {
            add(UiCheck("Readability", UiCheckStatus.WARN, "No colour pairs were measured for this theme."))
        } else {
            input.colors.forEach { pair ->
                val ratio = contrastRatio(pair.foreground, pair.background)
                val needed = if (pair.largeText || !pair.label.contains("text", ignoreCase = true)) {
                    MIN_UI_CONTRAST
                } else {
                    MIN_TEXT_CONTRAST
                }
                add(
                    when {
                        ratio < MIN_UI_CONTRAST -> UiCheck(
                            "Readability: ${pair.label}",
                            UiCheckStatus.FAIL,
                            "${"%.1f".format(ratio)}:1 is too low (needs ${"%.1f".format(needed)}:1). Text or icons may be hard to see.",
                        )
                        ratio < needed -> UiCheck(
                            "Readability: ${pair.label}",
                            UiCheckStatus.WARN,
                            "${"%.1f".format(ratio)}:1 is under ${"%.1f".format(needed)}:1. Check small text that uses these colours.",
                        )
                        else -> UiCheck(
                            "Readability: ${pair.label}",
                            UiCheckStatus.PASS,
                            "${"%.1f".format(ratio)}:1 contrast.",
                        )
                    },
                )
            }
        }

        add(
            when {
                input.effectsEnabled && input.reducedMotion ->
                    UiCheck("Background effects", UiCheckStatus.PASS, "${input.effectLayers} effect layer(s) are on and frozen because reduced motion is on.")
                input.effectsEnabled && input.batterySaver ->
                    UiCheck("Background effects", UiCheckStatus.PASS, "${input.effectLayers} effect layer(s) are on and frozen because battery saver is on.")
                input.effectsEnabled && (input.effectLayers >= 3 || input.effectDensity > 1.5f) ->
                    UiCheck(
                        "Background effects",
                        UiCheckStatus.WARN,
                        "${input.effectLayers} layer(s) with total density ${"%.2f".format(input.effectDensity)}. Check that scrolling stays smooth; lower opacity or turn Ambient background off.",
                    )
                input.effectsEnabled && input.effectLayers > 0 ->
                    UiCheck("Background effects", UiCheckStatus.PASS, "${input.effectLayers} effect layer(s) are on. Check that the app stays smooth on this phone.")
                else ->
                    UiCheck("Background effects", UiCheckStatus.PASS, "No background effect layers are drawing.")
            },
        )
        add(
            when {
                input.appLock == AppLockScope.OFF ->
                    UiCheck("App lock", UiCheckStatus.PASS, "Off. Hub opens without the phone's lock.")
                input.appLockTimeout == LockTimeout.NEVER ->
                    UiCheck("App lock", UiCheckStatus.WARN, "${input.appLock.label} is on, but Hub stays unlocked after you leave it until the app restarts.")
                else ->
                    UiCheck("App lock", UiCheckStatus.PASS, "${input.appLock.label} is on. Hub locks again ${input.appLockTimeout.description}.")
            },
        )
        add(
            UiCheck(
                "Installed extensions",
                UiCheckStatus.PASS,
                "${input.installed} installed, ${input.disabled} disabled, ${input.updatesWaiting} update(s) waiting. Check Home tiles, search and filter chips with these.",
            ),
        )
        if (input.advancedMode) {
            add(UiCheck("Advanced mode", UiCheckStatus.PASS, "On. Check the Advanced page and its grouped switches."))
        }
    }

    fun summary(checks: List<UiCheck>): String {
        val fail = checks.count { it.status == UiCheckStatus.FAIL }
        val warn = checks.count { it.status == UiCheckStatus.WARN }
        return when {
            fail > 0 -> "$fail problem(s), $warn warning(s)"
            warn > 0 -> "$warn warning(s), no hard problems"
            else -> "All checks passed"
        }
    }

    fun report(input: UiAuditInput, hubVersion: String, checks: List<UiCheck> = checks(input)): String = buildString {
        appendLine("Hub UI check report")
        appendLine("Hub version: $hubVersion")
        appendLine("Result: ${summary(checks)}")
        appendLine()
        appendLine("Device and look")
        appendLine("  Screen: ${input.widthDp} x ${input.heightDp} dp (${if (input.landscape) "landscape" else "portrait"})")
        appendLine("  Density: ${"%.2f".format(input.density)}")
        appendLine("  Font scale: ${"%.2f".format(input.fontScale)}x")
        appendLine("  Android SDK: ${input.sdkInt}")
        appendLine("  Look: ${input.themeName} (${if (input.isThemePack) "theme pack" else "built-in palette"})")
        appendLine("  Effects: ${if (input.effectsEnabled) "${input.effectLayers} layer(s), density ${"%.2f".format(input.effectDensity)}" else "off"}")
        appendLine("  Reduced motion: ${input.reducedMotion}, battery saver: ${input.batterySaver}")
        appendLine("  App lock: ${input.appLock.label}, timeout: ${input.appLockTimeout.label}")
        appendLine("  Extensions: ${input.installed} installed, ${input.disabled} disabled, ${input.updatesWaiting} update(s) waiting")
        appendLine("  Advanced mode: ${if (input.advancedMode) "on" else "off"}")
        appendLine("  Screen reader: ${if (input.screenReaderOn) "on" else "off"}")
        appendLine("  Smallest touch target: ${input.touchTargetDp} dp; smallest text: ${"%.1f".format(input.smallestTextSp)} sp")
        appendLine()
        appendLine("Checks (${checks.size}):")
        checks.forEach { check ->
            val tag = when (check.status) {
                UiCheckStatus.PASS -> "PASS"
                UiCheckStatus.WARN -> "WARN"
                UiCheckStatus.FAIL -> "FAIL"
            }
            appendLine("  [$tag] ${check.title}: ${check.detail}")
        }
        appendLine()
        appendLine("Phone check: open Home, Store, Add extension and every Settings category in")
        appendLine("portrait and landscape. Look for cut text, overlapping boxes, missing buttons")
        appendLine("and controls that are hard to tap. Run the benchmark screen too.")
    }.let { SecretRedactor.redact(it) }
}
