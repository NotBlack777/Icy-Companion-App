package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StoreCatalogTest {

    private fun entry(name: String, repo: String, author: String = "", description: String = "") =
        StoreEntry(name = name, repo = repo, author = author, description = description)

    private val compass = entry("Compass", "me/compass", author = "Ada", description = "A live compass")
    private val game = entry("2048", "me/game", author = "Bob", description = "Slide tiles")
    private val notes = entry("Notes", "me/notes", author = "Ada")
    private val all = listOf(compass, game, notes)

    @Test
    fun `a blank search keeps everything`() {
        val byName = all.sortedBy { it.name.lowercase() }
        assertEquals(byName, StoreCatalog.arrange(all, "", StoreSort.NAME))
        assertEquals(byName, StoreCatalog.arrange(all, "   ", StoreSort.NAME))
    }

    @Test
    fun `search matches name author repo and description`() {
        assertEquals(listOf(compass), StoreCatalog.arrange(all, "comp", StoreSort.NAME))
        assertEquals(listOf(compass, notes), StoreCatalog.arrange(all, "ada", StoreSort.NAME))
        assertEquals(listOf(game), StoreCatalog.arrange(all, "me/game", StoreSort.NAME))
        assertEquals(listOf(game), StoreCatalog.arrange(all, "tiles", StoreSort.NAME))
    }

    @Test
    fun `sort by name ignores case`() {
        val list = listOf(entry("beta", "a/b"), entry("Alpha", "a/a"))
        assertEquals(listOf("Alpha", "beta"), StoreCatalog.arrange(list, "", StoreSort.NAME).map { it.name })
    }

    @Test
    fun `newest and recently updated put the latest release first and missing dates last`() {
        val dates = mapOf(
            "me/compass" to "2026-01-01T00:00:00Z",
            "me/game" to "2026-06-01T00:00:00Z",
        )
        val ordered = StoreCatalog.arrange(all, "", StoreSort.NEWEST, dates)
        assertEquals(listOf("2048", "Compass", "Notes"), ordered.map { it.name })
        assertEquals(ordered.map { it.name }, StoreCatalog.arrange(all, "", StoreSort.UPDATED, dates).map { it.name })
    }

    @Test
    fun `a stored sort that is no longer known falls back to name`() {
        assertEquals(StoreSort.NAME, StoreSort.fromId(null))
        assertEquals(StoreSort.NAME, StoreSort.fromId("OLD"))
        assertEquals(StoreSort.UPDATED, StoreSort.fromId("UPDATED"))
    }
}
