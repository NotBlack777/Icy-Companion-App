package dev.hub.app.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The in-app theme customizer builds a draft pack; it must pass the same validation as Store packs. */
class ThemeCustomizerTest {

    private fun draft(
        effects: List<EffectSpec> = emptyList(),
        text: String = "#E6ECF7",
        background: String = "#0A1020",
    ) = ThemePack(
        name = "Custom",
        author = "You",
        version = "1.0.0",
        dark = true,
        format = 2,
        colors = ThemeColors(
            background = background,
            surface = "#111A2E",
            card = "#16213A",
            text = text,
            textSecondary = "#A3B2CC",
            accent = "#6FA8FF",
            onAccent = "#06121F",
        ),
        shape = ThemeShape(cardRadius = 20, buttonRadius = 14),
        border = ThemeBorder(width = 2),
        tokens = ThemeTokens(
            typography = TypographyTokens(font = "mono", scale = 1.2f),
            spacing = SpacingTokens(scale = 1.1f),
            card = CardTokens(radius = 20, borderWidth = 2),
            button = ButtonTokens(radius = 14),
            radius = RadiusTokens(card = 20, button = 14),
        ),
        effects = effects,
    )

    @Test
    fun `a customizer draft with effects validates and keeps every choice`() {
        val valid = ThemePacks.validatePack(
            draft(
                effects = listOf(
                    EffectSpec(type = "aurora", color = "", speed = 1.5f, density = 0.7f, opacity = 0.3f),
                ),
            ),
        )
        assertEquals(2, valid.format)
        assertEquals(20, valid.tokens.card.radius)
        assertEquals(2, valid.tokens.card.borderWidth)
        assertEquals(14, valid.tokens.button.radius)
        assertEquals("mono", valid.tokens.typography.font)
        assertEquals(1.2f, valid.tokens.typography.scale, 0.001f)
        assertEquals(1, valid.effects.size)
        assertEquals("#6FA8FF", valid.effects[0].color)
    }

    @Test
    fun `more than three effect layers are rejected with a plain reason`() {
        val result = runCatching {
            ThemePacks.validatePack(
                draft(
                    effects = List(4) {
                        EffectSpec(type = "snow", speed = 1f, density = 0.5f, opacity = 0.3f)
                    },
                ),
            )
        }
        assertTrue(result.exceptionOrNull() is ThemePackInvalid)
        assertTrue(result.exceptionOrNull()?.message?.contains("at most 3") == true)
    }

    @Test
    fun `low contrast base colors are rejected`() {
        val result = runCatching { ThemePacks.validatePack(draft(text = "#0A1020")) }
        assertTrue(result.exceptionOrNull() is ThemePackInvalid)
    }
}
