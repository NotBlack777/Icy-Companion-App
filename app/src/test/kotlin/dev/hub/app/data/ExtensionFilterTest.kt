package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionFilterTest {

    private fun extension(
        id: String,
        name: String = id,
        author: String = "Hub",
        description: String = "",
        enabled: Boolean = true,
        latestVersion: String? = null,
    ) = InstalledExtension(
        id = id,
        name = name,
        version = "1.0.0",
        entryClass = "dev.hub.extensions.$id.Entry",
        icon = "🧭",
        permissions = emptyList(),
        author = author,
        description = description,
        enabled = enabled,
        latestVersion = latestVersion,
    )

    private val compass = extension("compass", name = "Compass", description = "A live compass")
    private val game = extension("game2048", name = "2048", author = "Someone", description = "Slide tiles")
    private val old = extension("old", name = "Old timer", enabled = false, latestVersion = "2.0.0")
    private val all = listOf(compass, game, old)
    private val cached = setOf("game2048")

    @Test
    fun `the all filter keeps everything`() {
        assertEquals(all, ExtensionFilter.apply(all, "", ExtensionFilter.ALL, cached))
    }

    @Test
    fun `each filter keeps only its own entries`() {
        assertEquals(listOf(game), ExtensionFilter.apply(all, "", ExtensionFilter.CACHED, cached))
        assertEquals(listOf(old), ExtensionFilter.apply(all, "", ExtensionFilter.UPDATES, cached))
        assertEquals(listOf(old), ExtensionFilter.apply(all, "", ExtensionFilter.DISABLED, cached))
    }

    @Test
    fun `search matches name id author and description`() {
        assertEquals(listOf(compass), ExtensionFilter.apply(all, "comp", ExtensionFilter.ALL, cached))
        assertEquals(listOf(game), ExtensionFilter.apply(all, "2048", ExtensionFilter.ALL, cached))
        assertEquals(listOf(game), ExtensionFilter.apply(all, "someo", ExtensionFilter.ALL, cached))
        assertEquals(listOf(compass), ExtensionFilter.apply(all, "live", ExtensionFilter.ALL, cached))
    }

    @Test
    fun `search ignores case and surrounding spaces`() {
        assertEquals(listOf(compass), ExtensionFilter.apply(all, "  COMPASS ", ExtensionFilter.ALL, cached))
    }

    @Test
    fun `search and filter combine instead of replacing each other`() {
        // "comp" matches the compass, but the cached filter only holds the game: no rows.
        assertTrue(ExtensionFilter.apply(all, "comp", ExtensionFilter.CACHED, cached).isEmpty())
        assertEquals(listOf(game), ExtensionFilter.apply(all, "20", ExtensionFilter.CACHED, cached))
    }

    @Test
    fun `counts ignore the search box and match what the chip says`() {
        assertEquals(3, ExtensionFilter.count(all, ExtensionFilter.ALL, cached))
        assertEquals(1, ExtensionFilter.count(all, ExtensionFilter.CACHED, cached))
        assertEquals(1, ExtensionFilter.count(all, ExtensionFilter.UPDATES, cached))
        assertEquals(1, ExtensionFilter.count(all, ExtensionFilter.DISABLED, cached))
    }

    @Test
    fun `the root filter keeps only extensions with root approved`() {
        val rooty = extension("rooty", name = "Rooty").copy(permissions = listOf("ROOT"))
        val declaredOnly = extension("plain", name = "Plain").copy(permissions = listOf("files"))
        val list = listOf(rooty, declaredOnly)
        assertEquals(listOf(rooty), ExtensionFilter.apply(list, "", ExtensionFilter.ROOT, emptySet()))
        assertEquals(1, ExtensionFilter.count(list, ExtensionFilter.ROOT, emptySet()))
    }

    @Test
    fun `a stored filter that is no longer known falls back to all`() {
        assertEquals(ExtensionFilter.ALL, ExtensionFilter.fromId(null))
        assertEquals(ExtensionFilter.ALL, ExtensionFilter.fromId("STALE"))
        assertEquals(ExtensionFilter.CACHED, ExtensionFilter.fromId("CACHED"))
    }
}
