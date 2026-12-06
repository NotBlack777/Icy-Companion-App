package dev.hub.app.theme

import dev.hub.app.data.StoreEntry
import dev.hub.app.data.StoreIndex
import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Theme packs are untrusted data from the Store. This pins the format v1 rules: strict colors,
 * clamping, the contrast floor, the size limit, and the promise that a broken saved pack falls back
 * to the palette instead of crashing Hub.
 */
class ThemePackTest {

    private val json = Json { ignoreUnknownKeys = true }

    private val validJson = """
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
          }
        }
    """.trimIndent()

    private fun pack(): ThemePack = ThemePacks.parse(validJson)

    @Test
    fun `a valid pack parses and trims its text`() {
        val parsed = ThemePacks.parse(
            validJson.replace("\"Midnight\"", "\"  Midnight  \""),
        )
        assertEquals("Midnight", parsed.name)
        assertEquals("1.0.0", parsed.version)
        assertTrue(parsed.dark)
        assertEquals("#0A1020", parsed.colors.background)
    }

    @Test
    fun `unknown fields are ignored so newer packs still load`() {
        val parsed = ThemePacks.parse(validJson.replace("\"version\":", "\"wallpaper\": \"x\", \"version\":"))
        assertEquals("Midnight", parsed.name)
    }

    @Test
    fun `radii and border width are clamped to their ranges`() {
        val parsed = ThemePacks.parse(
            validJson.replace(
                "\"dark\": true,",
                "\"dark\": true, \"shape\": {\"cardRadius\": 99, \"buttonRadius\": -8}, \"border\": {\"width\": 9},",
            ),
        )
        assertEquals(ThemePacks.MAX_RADIUS, parsed.shape.cardRadius)
        assertEquals(0, parsed.shape.buttonRadius)
        assertEquals(ThemePacks.MAX_BORDER, parsed.border.width)
    }

    @Test
    fun `hex colors are normalized to uppercase`() {
        val parsed = ThemePacks.parse(validJson.replace("#0A1020", "#0a1020"))
        assertEquals("#0A1020", parsed.colors.background)
    }

    @Test
    fun `a theme with unreadable text on its background is rejected with a plain reason`() {
        val lowContrast = validJson
            .replace("\"background\": \"#0A1020\"", "\"background\": \"#888888\"")
            .replace("\"text\": \"#E6ECF7\"", "\"text\": \"#999999\"")
        val error = rejection(lowContrast)
        assertTrue(error, error.contains("too hard to read") && error.contains("4.5:1"))
    }

    @Test
    fun `a pack larger than 64 KB is rejected`() {
        val huge = validJson.replace("\"version\":", "\"pad\": \"${"x".repeat(70_000)}\", \"version\":")
        val error = rejection(huge)
        assertTrue(error, error.contains("64 KB"))
    }

    @Test
    fun `malformed JSON, bad colors and missing fields are rejected`() {
        assertTrue(rejection("{ not json").isNotEmpty())
        assertTrue(rejection(validJson.replace("#0A1020", "blue")).contains("background color"))
        assertTrue(rejection(validJson.replace("#0A1020", "#12345")).contains("background color"))
        assertTrue(rejection(validJson.replace("\"name\": \"Midnight\",", "")).contains("name"))
    }

    @Test
    fun `links, scripts and file paths are refused in text fields`() {
        assertTrue(rejection(validJson.replace("\"Midnight\"", "\"https://evil.example/theme\"")).contains("link"))
        assertTrue(rejection(validJson.replace("\"Midnight\"", "\"<script>x</script>\"")).contains("script"))
        assertTrue(rejection(validJson.replace("\"Midnight\"", "\"themes/midnight\"")).contains("file path"))
    }

    @Test
    fun `contrast math matches WCAG black on white`() {
        assertEquals(21.0, ThemePacks.contrastRatio("#000000", "#FFFFFF"), 0.01)
        assertEquals(1.0, ThemePacks.contrastRatio("#777777", "#777777"), 0.01)
    }

    @Test
    fun `pack colors reach the Material color scheme`() {
        val pack = pack()
        val scheme = themeColorScheme(pack)
        assertEquals(themeColor("#0A1020"), scheme.background)
        assertEquals(themeColor("#E6ECF7"), scheme.onBackground)
        assertEquals(themeColor("#6FA8FF"), scheme.primary)
        assertEquals(themeColor("#06121F"), scheme.onPrimary)
    }

    @Test
    fun `ids are stable and safe`() {
        assertEquals("midnight", ThemePacks.id("Midnight"))
        assertEquals("my-theme", ThemePacks.id("My  Theme!"))
        assertEquals("midnight", ThemePacks.id("Other name", "Midnight"))
        assertEquals("theme", ThemePacks.id("!!!"))
    }

    @Test
    fun `store entries default to extension and can be themes`() {
        assertEquals("extension", StoreEntry(name = "Compass", repo = "owner/repo").type)
        assertFalse(StoreEntry(name = "Compass", repo = "owner/repo").themeEntry)

        val index = json.decodeFromString(
            StoreIndex.serializer(),
            """
            {"extensions":[
              {"name":"Old","repo":"owner/old"},
              {"name":"Midnight","type":"theme","url":"https://example.com/midnight.json"}
            ]}
            """.trimIndent(),
        )
        assertFalse(index.extensions[0].themeEntry)
        assertEquals(StoreEntry.TYPE_EXTENSION, index.extensions[0].type)
        assertTrue(index.extensions[1].themeEntry)
        assertEquals("", index.extensions[1].repo)
    }

    @Test
    fun `a broken saved pack is dropped and the active choice falls back`() {
        val good = encodeThemePacks(mapOf("midnight" to pack()))
        val stored = good.dropLast(1) + ""","broken":"{ not json"}"""

        val packs = decodeThemePacks(stored)
        assertEquals(setOf("midnight"), packs.keys)
        assertEquals("midnight", activeThemePackId("midnight", packs))
        assertEquals("", activeThemePackId("broken", packs))
        assertEquals("", activeThemePackId("removed", packs))
        assertNull(packs["broken"])
    }

    @Test
    fun `unreadable saved storage becomes no packs instead of crashing`() {
        assertEquals(emptyMap<String, ThemePack>(), decodeThemePacks(null))
        assertEquals(emptyMap<String, ThemePack>(), decodeThemePacks(""))
        assertEquals(emptyMap<String, ThemePack>(), decodeThemePacks("not a map"))
        assertEquals(emptyMap<String, ThemePack>(), decodeThemePacks("""{"a":"{ nope"}"""))
    }

    @Test
    fun `the starter packs in the store are valid and readable`() {
        val dir = listOf(File("../store/themes"), File("store/themes"))
            .firstOrNull { it.isDirectory }
            ?: throw AssertionError("could not find store/themes from ${File(".").absolutePath}")
        val files = dir.listFiles { file -> file.extension == "json" }.orEmpty()
        assertTrue("no starter theme packs found in $dir", files.size >= 3)
        files.forEach { file ->
            val pack = ThemePacks.parse(file.readText())
            assertTrue("${file.name} has no name", pack.name.isNotBlank())
            assertTrue(
                "${file.name} text is unreadable on its background",
                ThemePacks.contrastRatio(pack.colors.text, pack.colors.background) >= ThemePacks.MIN_CONTRAST,
            )
        }
    }

    private fun rejection(text: String): String = try {
        ThemePacks.parse(text)
        fail("expected the pack to be rejected")
        ""
    } catch (e: ThemePackInvalid) {
        e.message.orEmpty()
    }
}
