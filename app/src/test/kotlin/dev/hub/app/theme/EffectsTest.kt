package dev.hub.app.theme

import dev.hub.app.ui.theme.EFFECT_PHASE_WRAP_SECONDS
import dev.hub.app.ui.theme.advanceEffectTime
import dev.hub.app.ui.theme.effectMotionActive
import dev.hub.app.ui.theme.effectParticleCount
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Background effect layers: packs pick and tune built-in effects, and every limit holds. */
class EffectsTest {

    private val base = """
        {
          "name": "Effect Test",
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
          }
        }
    """.trimIndent()

    private fun packWith(effects: String): ThemePack = ThemePacks.parse(
        base.replace("\"dark\": true,", "\"dark\": true, \"effects\": $effects,"),
    )

    private fun rejection(text: String): String = try {
        ThemePacks.parse(text)
        fail("expected the pack to be rejected")
        ""
    } catch (e: ThemePackInvalid) {
        e.message.orEmpty()
    }

    @Test
    fun `a v1 pack without effects stays format v1 and has no layers`() {
        val pack = ThemePacks.parse(base)
        assertEquals(1, pack.format)
        assertTrue(pack.effects.isEmpty())
    }

    @Test
    fun `a pack with effects parses them and becomes format v2`() {
        val pack = packWith(
            """
            [
              {"type": "snow", "color": "#ffffff", "speed": 0.8, "density": 0.7, "opacity": 0.75},
              {"type": "aurora", "speed": 0.5, "density": 0.4, "opacity": 0.3}
            ]
            """.trimIndent(),
        )
        assertEquals(2, pack.format)
        assertEquals(2, pack.effects.size)
        val snow = pack.effects[0]
        assertEquals("snow", snow.type)
        assertEquals("#FFFFFF", snow.color)
        assertEquals(0.8f, snow.speed, 0.0001f)
        assertEquals(0.7f, snow.density, 0.0001f)
        assertEquals(0.75f, snow.opacity, 0.0001f)
        // An empty color falls back to the pack's accent color.
        assertEquals("#6FA8FF", pack.effects[1].color)
    }

    @Test
    fun `more than three layers is rejected with a plain reason`() {
        val four = (1..4).joinToString(",") { """{"type": "stars"}""" }
        val error = rejection(base.replace("\"dark\": true,", "\"dark\": true, \"effects\": [$four],"))
        assertTrue(error, error.contains("at most 3"))
        val three = (1..3).joinToString(",") { """{"type": "stars"}""" }
        assertEquals(3, packWith("[$three]").effects.size)
    }

    @Test
    fun `all ten built-in effect types are accepted and unknown types are ignored`() {
        assertEquals(10, EffectTypes.ALL.size)
        for (type in EffectTypes.ALL) {
            val pack = packWith("""[{"type": "$type", "color": "#FFFFFF"}]""")
            assertEquals(1, pack.effects.size)
            assertEquals(type, pack.effects[0].type)
        }
        val mixed = packWith(
            """[{"type": "snow", "color": "#FFFFFF"}, {"type": "hologram", "color": "#FFFFFF"}, {"type": ""}]""",
        )
        assertEquals(1, mixed.effects.size)
        assertEquals("snow", mixed.effects[0].type)
    }

    @Test
    fun `effect numbers are clamped and bad colors are rejected`() {
        val pack = packWith(
            """[{"type": "rain", "color": "#AABBCC", "speed": 99, "density": -2, "opacity": 9}]""",
        )
        val effect = pack.effects[0]
        assertEquals(3f, effect.speed, 0.0001f)
        assertEquals(0f, effect.density, 0.0001f)
        assertEquals(1f, effect.opacity, 0.0001f)

        val slow = packWith("""[{"type": "rain", "speed": -5}]""").effects[0]
        assertEquals(0f, slow.speed, 0.0001f)

        val error = rejection(base.replace("\"dark\": true,", "\"dark\": true, \"effects\": [{\"type\": \"snow\", \"color\": \"white\"}],"))
        assertTrue(error, error.contains("snow effect color"))
        assertTrue(rejection(base.replace("\"dark\": true,", "\"dark\": true, \"effects\": [{\"type\": \"snow\", \"color\": \"#12345\"}],")).contains("snow effect color"))
    }

    @Test
    fun `effects survive saving and loading`() {
        val pack = packWith("""[{"type": "matrix", "color": "#4ADE80", "speed": 1.0, "density": 0.7, "opacity": 0.55}]""")
        val decoded = decodeThemePacks(encodeThemePacks(mapOf("effect-test" to pack)))
        val back = decoded["effect-test"] ?: throw AssertionError("pack was dropped")
        assertEquals(2, back.format)
        assertEquals(1, back.effects.size)
        assertEquals("matrix", back.effects[0].type)
        assertEquals("#4ADE80", back.effects[0].color)
        assertEquals(0.55f, back.effects[0].opacity, 0.0001f)
    }

    @Test
    fun `motion runs only when enabled and on screen with no reduced motion or battery saver`() {
        assertTrue(effectMotionActive(enabled = true, onScreen = true, reducedMotion = false, batterySaver = false))
        assertFalse(effectMotionActive(enabled = false, onScreen = true, reducedMotion = false, batterySaver = false))
        assertFalse(effectMotionActive(enabled = true, onScreen = false, reducedMotion = false, batterySaver = false))
        assertFalse(effectMotionActive(enabled = true, onScreen = true, reducedMotion = true, batterySaver = false))
        assertFalse(effectMotionActive(enabled = true, onScreen = true, reducedMotion = false, batterySaver = true))
    }

    @Test
    fun `effect time ignores negative steps and wraps after an hour`() {
        assertEquals(0f, advanceEffectTime(0f, 0f), 0.0001f)
        assertEquals(1.5f, advanceEffectTime(1.5f, -10f), 0.0001f)
        assertEquals(0.25f, advanceEffectTime(EFFECT_PHASE_WRAP_SECONDS - 0.5f, 0.75f), 0.0001f)
        assertEquals(0f, advanceEffectTime(0f, EFFECT_PHASE_WRAP_SECONDS), 0.0001f)
    }

    @Test
    fun `particle counts stay under the hard cap and follow density`() {
        assertEquals(0, effectParticleCount(0f, 50))
        assertEquals(25, effectParticleCount(0.5f, 50))
        assertEquals(50, effectParticleCount(1f, 50))
        assertEquals(EffectTypes.MAX_PARTICLES, effectParticleCount(1f, 500))
        assertEquals(EffectTypes.MAX_PARTICLES, effectParticleCount(9f, 500))
        for (type in EffectTypes.ALL) {
            for (density in listOf(0f, 0.1f, 0.5f, 1f, 5f)) {
                assertTrue(effectParticleCount(density, 500) <= EffectTypes.MAX_PARTICLES)
            }
        }
    }

    @Test
    fun `the six new effect themes are valid, use effects and are listed in the store`() {
        val dir = listOf(File("../store/themes"), File("store/themes"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("could not find store/themes")
        val expected = setOf(
            "Aurora Drift", "Snowfall", "Rainy Night", "Starfield", "Bubble Reef", "Matrix Rain",
        )
        val packs = dir.listFiles { file -> file.extension == "json" }.orEmpty().map { file ->
            file.name to ThemePacks.parse(file.readText())
        }
        val withEffects = packs.filter { it.second.effects.isNotEmpty() }
        assertTrue("no effect themes found", withEffects.size >= 6)
        val names = withEffects.map { it.second.name }.toSet()
        assertTrue("missing: ${expected - names}", names.containsAll(expected))
        for ((file, pack) in withEffects) {
            assertEquals("${file} should be v2", 2, pack.format)
            assertTrue("${file} has too many layers", pack.effects.size in 1..EffectTypes.MAX_LAYERS)
            assertTrue(
                "${file} base contrast",
                ThemePacks.contrastRatio(pack.colors.text, pack.colors.background) >= ThemePacks.MIN_CONTRAST,
            )
            for (effect in pack.effects) {
                assertTrue("${file} unknown type ${effect.type}", effect.type in EffectTypes.ALL)
                assertTrue("${file} bad speed", effect.speed in 0f..EffectTypes.SPEED_MAX)
                assertTrue("${file} bad density", effect.density in 0f..EffectTypes.DENSITY_MAX)
                assertTrue("${file} bad opacity", effect.opacity in 0f..EffectTypes.OPACITY_MAX)
                assertTrue("${file} bad color", ThemePacks.rgb(effect.color) != null)
            }
        }

        val storeFile = listOf(File("../store/store.json"), File("store/store.json"))
            .first { it.isFile }
        val store = Json.parseToJsonElement(storeFile.readText()).jsonObject
        val entries = store["extensions"]?.jsonArray ?: throw AssertionError("store has no extensions")
        val urls = entries.filter { it.jsonObject["name"]?.jsonPrimitive?.content in expected }
            .mapNotNull { it.jsonObject["url"]?.let { u -> (u as JsonPrimitive).content } }
            .toSet()
        assertEquals(6, urls.size)
        for ((file, pack) in withEffects.filter { it.second.name in expected }) {
            assertTrue("${pack.name} is not linked in store.json", urls.any { it.endsWith("/themes/$file") })
        }
        // Make sure JSON helpers above really read the theme entries.
        val themeEntries = entries.count { entry ->
            entry.jsonObject["type"]?.let { (it as? JsonPrimitive)?.content } == "theme"
        }
        assertTrue(themeEntries >= 29)
        assertTrue((store["extensions"] as JsonArray).size >= 29)
    }
}
