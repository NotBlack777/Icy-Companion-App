package dev.hub.app.theme

import dev.hub.app.data.HubPalette
import dev.hub.app.data.HubSettings
import dev.hub.sdk.HubTheme
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Format v2 theme packs: every UI element has tokens, packs stay data only, v1 keeps loading, and
 * every value is clamped or rejected before it reaches a screen.
 */
class ThemePackV2Test {

    private val v1Json = """
        {
          "name": "Midnight",
          "author": "NotBlack777",
          "version": "1.0.0",
          "dark": true,
          "colors": {
            "background": "#0A1020",
            "surface": "#111A2E",
            "card": "#16213A",
            "text": "#E6ECF7",
            "textSecondary": "#A3B2CC",
            "accent": "#6FA8FF",
            "onAccent": "#06121F"
          },
          "shape": { "cardRadius": 18, "buttonRadius": 14 },
          "border": { "width": 1 }
        }
    """.trimIndent()

    private fun v2(tokens: String, extra: String = ""): String = """
        {
          "name": "Token Night",
          "author": "NotBlack777",
          "version": "2.0.0",
          "format": 2,
          "dark": true,
          "colors": {
            "background": "#0A1020",
            "surface": "#111A2E",
            "card": "#16213A",
            "text": "#E6ECF7",
            "textSecondary": "#A3B2CC",
            "accent": "#6FA8FF",
            "onAccent": "#06121F"
          },
          "shape": { "cardRadius": 18, "buttonRadius": 14 },
          "border": { "width": 1 },
          $extra
          "tokens": $tokens
        }
    """.trimIndent()

    private fun rejection(text: String): String = try {
        ThemePacks.parse(text)
        fail("expected the pack to be rejected")
        ""
    } catch (e: ThemePackInvalid) {
        e.message.orEmpty()
    }

    @Test
    fun `a v1 pack still loads and gets tokens derived from its colors`() {
        val pack = ThemePacks.parse(v1Json)
        assertEquals(1, pack.format)
        val t = pack.tokens
        assertEquals("#16213A", t.card.color)
        assertEquals("#E6ECF7", t.card.content)
        assertEquals("#111A2E", t.topBar.color)
        assertEquals("#111A2E", t.bottomBar.color)
        assertEquals("#6FA8FF", t.button.color)
        assertEquals("#06121F", t.button.content)
        assertEquals("#6FA8FF", t.textField.focusedBorder)
        assertEquals("#0A1020", t.list.background)
        assertEquals(18, t.radius.card)
        assertEquals(14, t.radius.button)
        assertEquals(1, t.border.width)
        assertEquals(1, t.card.borderWidth)
        assertFalse(t.looksAbsent())
    }

    @Test
    fun `a v2 pack parses tokens for every element and keeps unknown fields ignored`() {
        val pack = ThemePacks.parse(
            v2(
                """
                {
                  "topBar": {"color": "#101010", "content": "#FFFFFF", "height": 64, "titleSize": 22},
                  "bottomBar": {"color": "#111111", "content": "#EEEEEE", "selected": "#6FA8FF"},
                  "card": {"color": "#16213A", "content": "#F0F0F0"},
                  "button": {"color": "#6FA8FF", "content": "#06121F"},
                  "fab": {"color": "#6FA8FF", "content": "#06121F"},
                  "chip": {"color": "#222222", "content": "#FFFFFF", "selectedColor": "#6FA8FF", "selectedContent": "#06121F"},
                  "switch": {"on": "#6FA8FF", "off": "#333333", "thumb": "#FFFFFF"},
                  "checkbox": {"checked": "#6FA8FF", "check": "#06121F"},
                  "slider": {"active": "#6FA8FF", "inactive": "#333333", "thumb": "#6FA8FF"},
                  "textField": {"background": "#111A2E", "content": "#F0F0F0", "placeholder": "#A3B2CC", "border": "#A3B2CC", "focusedBorder": "#6FA8FF"},
                  "dialog": {"background": "#16213A", "content": "#F0F0F0"},
                  "bottomSheet": {"background": "#111A2E", "content": "#F0F0F0"},
                  "menu": {"background": "#111A2E", "content": "#F0F0F0"},
                  "snackbar": {"background": "#16213A", "content": "#F0F0F0"},
                  "progress": {"color": "#6FA8FF", "track": "#333333"},
                  "list": {"background": "#0A1020"},
                  "divider": {"color": "#555555"},
                  "icon": {"color": "#A3B2CC"},
                  "badge": {"background": "#6FA8FF", "content": "#06121F"},
                  "typography": {"font": "serif", "scale": 1.1, "displaySize": 32},
                  "spacing": {"xs": 2, "small": 6, "medium": 10, "large": 14, "xLarge": 20, "screen": 14, "scale": 1.2},
                  "radius": {"chip": 6, "field": 10, "dialog": 20, "sheet": 20, "fab": 14, "badge": 6},
                  "border": {"color": "#A3B2CC", "focusWidth": 3},
                  "elevation": {"card": 2, "dialog": 8, "sheet": 2, "fab": 8, "menu": 4},
                  "opacity": {"disabled": 0.4, "pressed": 0.1, "scrim": 0.5, "surface": 0.9},
                  "motion": {"pressScale": 0.95, "pressMs": 120, "transitionMs": 220, "enabled": true},
                  "scrim": "#000000"
                }
                """.trimIndent(),
                extra = """"futureField": {"anything": true},""",
            ),
        )
        assertEquals(2, pack.format)
        val t = pack.tokens
        assertEquals("#101010", t.topBar.color)
        assertEquals(64, t.topBar.height)
        assertEquals("serif", t.typography.font)
        assertEquals(1.1f, t.typography.scale, 0.0001f)
        assertEquals(32, t.typography.displaySize)
        assertEquals(2, t.spacing.xs)
        assertEquals(1.2f, t.spacing.scale, 0.0001f)
        assertEquals(10, t.radius.field)
        assertEquals(3, t.border.focusWidth)
        assertEquals(2, t.elevation.card)
        assertEquals(0.5f, t.opacity.scrim, 0.0001f)
        assertEquals(true, t.motion.enabled)
        assertEquals("#6FA8FF", t.button.color)
    }

    @Test
    fun `tokens without a format field are treated as v2, and a future format also loads`() {
        val tokens = """{"button": {"color": "#6FA8FF", "content": "#06121F", "radius": 4}}"""
        val implicit = ThemePacks.parse(
            ThemePacks.parse(v1Json).let { _ ->
                v1Json.replace("\"version\": \"1.0.0\",", "\"version\": \"1.0.0\", \"tokens\": $tokens,")
            },
        )
        assertEquals(2, implicit.format)
        assertEquals(4, implicit.tokens.button.radius)

        val future = ThemePacks.parse(
            v1Json.replace("\"version\": \"1.0.0\",", "\"version\": \"1.0.0\", \"format\": 9, \"tokens\": $tokens,"),
        )
        assertEquals(2, future.format)
        assertEquals(4, future.tokens.button.radius)
    }

    @Test
    fun `every numeric token is clamped to its range`() {
        val pack = ThemePacks.parse(
            v2(
                """
                {
                  "topBar": {"height": 999, "titleSize": 1, "padding": -5},
                  "bottomBar": {"height": 1, "iconSize": 99, "labelSize": 1},
                  "card": {"radius": 99, "borderWidth": 9, "elevation": 99, "padding": 99, "gap": -1},
                  "button": {"radius": -4, "height": 999, "paddingH": 99, "paddingV": 99, "textSize": 1},
                  "fab": {"radius": 99, "height": 1, "paddingH": -1, "iconSize": 99, "textSize": 99, "elevation": 99},
                  "chip": {"radius": 99, "height": 1, "paddingH": 99, "textSize": 1},
                  "switch": {"trackWidth": 999, "trackHeight": 1},
                  "checkbox": {"size": 999},
                  "slider": {"trackHeight": 99},
                  "textField": {"radius": 99, "borderWidth": 9, "minHeight": 1, "paddingH": 99, "textSize": 99},
                  "dialog": {"radius": 99, "padding": 99, "titleSize": 99, "bodySize": 1, "elevation": 99},
                  "bottomSheet": {"radius": 99, "handleWidth": 999, "handleHeight": 99, "padding": 99, "elevation": 99},
                  "menu": {"radius": 99, "itemHeight": 999, "textSize": 99, "elevation": 99},
                  "snackbar": {"radius": 99, "padding": 99, "textSize": 99},
                  "progress": {"height": 99},
                  "list": {"itemSpacing": 99, "itemPadding": 99, "dividerWidth": 99},
                  "divider": {"width": 99},
                  "icon": {"size": 99, "smallSize": 99},
                  "badge": {"radius": 99, "paddingH": 99, "paddingV": 99, "textSize": 99},
                  "typography": {"scale": 9.0, "displaySize": 99, "headlineSize": 1, "titleSize": 1, "bodySize": 1, "labelSize": 1, "captionSize": 1},
                  "spacing": {"xs": 99, "small": 99, "medium": 99, "large": 99, "xLarge": 99, "screen": 99, "scale": 9.0},
                  "radius": {"chip": 99, "field": 99, "dialog": 99, "sheet": 99, "fab": 99, "badge": 99},
                  "border": {"focusWidth": 99},
                  "elevation": {"card": 99, "dialog": 99, "sheet": 99, "fab": 99, "menu": 99},
                  "opacity": {"disabled": 9.0, "pressed": -1.0, "scrim": 9.0, "surface": -1.0},
                  "motion": {"pressScale": 0.1, "pressMs": 99999, "transitionMs": -4}
                }
                """.trimIndent(),
            ),
        )
        val t = pack.tokens
        assertEquals(112, t.topBar.height)
        assertEquals(8, t.topBar.titleSize)
        assertEquals(0, t.topBar.padding)
        assertEquals(24, t.bottomBar.height)
        assertEquals(40, t.bottomBar.iconSize)
        assertEquals(8, t.bottomBar.labelSize)
        assertEquals(32, t.card.radius)
        assertEquals(4, t.card.borderWidth)
        assertEquals(24, t.card.elevation)
        assertEquals(40, t.card.padding)
        assertEquals(0, t.card.gap)
        assertEquals(0, t.button.radius)
        assertEquals(72, t.button.height)
        assertEquals(40, t.button.paddingH)
        assertEquals(24, t.button.paddingV)
        assertEquals(8, t.button.textSize)
        assertEquals(32, t.fab.radius)
        assertEquals(24, t.fab.height)
        assertEquals(0, t.fab.paddingH)
        assertEquals(36, t.fab.iconSize)
        assertEquals(24, t.fab.textSize)
        assertEquals(24, t.fab.elevation)
        assertEquals(32, t.chip.radius)
        assertEquals(24, t.chip.height)
        assertEquals(40, t.chip.paddingH)
        assertEquals(8, t.chip.textSize)
        assertEquals(72, t.switch.trackWidth)
        assertEquals(16, t.switch.trackHeight)
        assertEquals(40, t.checkbox.size)
        assertEquals(16, t.slider.trackHeight)
        assertEquals(32, t.textField.radius)
        assertEquals(4, t.textField.borderWidth)
        assertEquals(24, t.textField.minHeight)
        assertEquals(40, t.textField.paddingH)
        assertEquals(24, t.textField.textSize)
        assertEquals(32, t.dialog.radius)
        assertEquals(40, t.dialog.padding)
        assertEquals(48, t.dialog.titleSize)
        assertEquals(8, t.dialog.bodySize)
        assertEquals(24, t.dialog.elevation)
        assertEquals(32, t.bottomSheet.radius)
        assertEquals(80, t.bottomSheet.handleWidth)
        assertEquals(12, t.bottomSheet.handleHeight)
        assertEquals(40, t.bottomSheet.padding)
        assertEquals(24, t.bottomSheet.elevation)
        assertEquals(32, t.menu.radius)
        assertEquals(72, t.menu.itemHeight)
        assertEquals(24, t.menu.textSize)
        assertEquals(24, t.menu.elevation)
        assertEquals(32, t.snackbar.radius)
        assertEquals(40, t.snackbar.padding)
        assertEquals(24, t.snackbar.textSize)
        assertEquals(24, t.progress.height)
        assertEquals(32, t.list.itemSpacing)
        assertEquals(40, t.list.itemPadding)
        assertEquals(4, t.list.dividerWidth)
        assertEquals(4, t.divider.width)
        assertEquals(48, t.icon.size)
        assertEquals(32, t.icon.smallSize)
        assertEquals(32, t.badge.radius)
        assertEquals(24, t.badge.paddingH)
        assertEquals(12, t.badge.paddingV)
        assertEquals(20, t.badge.textSize)
        assertEquals(1.6f, t.typography.scale, 0.0001f)
        assertEquals(48, t.typography.displaySize)
        assertEquals(16, t.typography.headlineSize)
        assertEquals(14, t.typography.titleSize)
        assertEquals(10, t.typography.bodySize)
        assertEquals(9, t.typography.labelSize)
        assertEquals(8, t.typography.captionSize)
        assertEquals(16, t.spacing.xs)
        assertEquals(24, t.spacing.small)
        assertEquals(32, t.spacing.medium)
        assertEquals(40, t.spacing.large)
        assertEquals(56, t.spacing.xLarge)
        assertEquals(32, t.spacing.screen)
        assertEquals(1.5f, t.spacing.scale, 0.0001f)
        assertEquals(32, t.radius.chip)
        assertEquals(32, t.radius.field)
        assertEquals(32, t.radius.dialog)
        assertEquals(32, t.radius.sheet)
        assertEquals(32, t.radius.fab)
        assertEquals(32, t.radius.badge)
        assertEquals(4, t.border.focusWidth)
        assertEquals(24, t.elevation.card)
        assertEquals(24, t.elevation.dialog)
        assertEquals(24, t.elevation.sheet)
        assertEquals(24, t.elevation.fab)
        assertEquals(24, t.elevation.menu)
        assertEquals(1f, t.opacity.disabled, 0.0001f)
        assertEquals(0f, t.opacity.pressed, 0.0001f)
        assertEquals(1f, t.opacity.scrim, 0.0001f)
        assertEquals(0f, t.opacity.surface, 0.0001f)
        assertEquals(0.85f, t.motion.pressScale, 0.0001f)
        assertEquals(1000, t.motion.pressMs)
        assertEquals(0, t.motion.transitionMs)
    }

    @Test
    fun `an explicit token color with poor contrast is rejected with a plain reason`() {
        val error = rejection(v2("""{"card": {"color": "#111111", "content": "#222222"}}"""))
        assertTrue(error, error.contains("card text on its background"))
        assertTrue(error, error.contains("too hard to read"))
        assertTrue(error, error.contains("4.5:1"))
    }

    @Test
    fun `an invalid token color is rejected and names the token`() {
        val error = rejection(v2("""{"dialog": {"background": "blue"}}"""))
        assertTrue(error, error.contains("dialog.background token"))
        assertTrue(rejection(v2("""{"button": {"color": "#12345"}}""")).contains("button.color token"))
        assertTrue(rejection(v2("""{"scrim": "black"}""")).contains("scrim token"))
    }

    @Test
    fun `unknown fonts fall back to the built-in default and only built-in fonts are kept`() {
        val bad = ThemePacks.parse(v2("""{"typography": {"font": "Comic Sans MS"}}"""))
        assertEquals("default", bad.tokens.typography.font)

        for (font in listOf("default", "sans", "serif", "mono", "cursive")) {
            val pack = ThemePacks.parse(v2("""{"typography": {"font": "$font"}}"""))
            assertEquals(font, pack.tokens.typography.font)
        }
    }

    @Test
    fun `a saved v2 pack survives encoding and decoding`() {
        val pack = ThemePacks.parse(v2("""{"button": {"color": "#6FA8FF", "content": "#06121F", "radius": 4}, "spacing": {"scale": 1.2}}"""))
        val decoded = decodeThemePacks(encodeThemePacks(mapOf("token-night" to pack)))
        val back = decoded["token-night"] ?: throw AssertionError("pack was dropped")
        assertEquals(2, back.format)
        assertEquals(4, back.tokens.button.radius)
        assertEquals(1.2f, back.tokens.spacing.scale, 0.0001f)
    }

    @Test
    fun `v1 packs without tokens keep at least the UI contrast floor for every derived pair`() {
        val dir = listOf(File("../store/themes"), File("store/themes"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("could not find store/themes")
        val files = dir.listFiles { file -> file.extension == "json" }.orEmpty()
        assertTrue(files.size >= 3)
        files.forEach { file ->
            val pack = ThemePacks.parse(file.readText())
            if (pack.effects.isEmpty()) {
                assertEquals("${file.name} should stay v1", 1, pack.format)
            }
            val t = pack.tokens
            assertTrue(
                "${file.name} card text contrast",
                ThemePacks.contrastRatio(t.card.content, t.card.color) >= ThemePacks.MIN_UI_CONTRAST,
            )
            assertTrue(
                "${file.name} button text contrast",
                ThemePacks.contrastRatio(t.button.content, t.button.color) >= ThemePacks.MIN_UI_CONTRAST,
            )
            assertTrue(
                "${file.name} chip text contrast",
                ThemePacks.contrastRatio(t.chip.content, t.chip.color) >= ThemePacks.MIN_UI_CONTRAST,
            )
        }
    }

    @Test
    fun `built-in palettes produce valid tokens for light and dark and reach the SDK snapshot`() {
        for (palette in HubPalette.values()) {
            for (dark in listOf(true, false)) {
                val tokens = builtInThemeTokens(palette, dark)
                assertTrue(tokens.card.color.startsWith("#"))
                assertTrue(ThemePacks.contrastRatio(tokens.card.content, tokens.card.color) >= ThemePacks.MIN_UI_CONTRAST)
                assertTrue(ThemePacks.contrastRatio(tokens.button.content, tokens.button.color) >= ThemePacks.MIN_UI_CONTRAST)
            }
        }
        val settings = HubSettings(theme = dev.hub.app.data.ThemeMode.DARK, palette = HubPalette.AURORA)
        val snapshot = hubThemeFor(settings, systemDark = false)
        assertEquals(true, snapshot.dark)
        assertEquals(builtInThemeTokens(HubPalette.AURORA, true).button.color, "#" + "%06X".format(snapshot.colors.button and 0xFFFFFF))
        assertEquals(HubTheme.Default.name, HubTheme.Default.name)
        assertTrue(HubTheme.Default.colors.accent != 0)
    }

    @Test
    fun `the active pack's tokens reach the SDK snapshot`() {
        val pack = ThemePacks.parse(v2("""{"button": {"color": "#6FA8FF", "content": "#06121F", "radius": 4}}"""))
        val settings = HubSettings(
            themePacks = mapOf("token-night" to pack),
            activeThemePackId = "token-night",
        )
        val snapshot = hubThemeFor(settings, systemDark = true)
        assertEquals("Token Night", snapshot.name)
        assertEquals(4, snapshot.shapes.buttonRadius)
        assertEquals("#6FA8FF", "#%06X".format(snapshot.colors.button and 0xFFFFFF))
    }
}
