package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HomeOrderTest {

    private fun extension(id: String, name: String = id) = InstalledExtension(
        id = id,
        name = name,
        version = "1.0.0",
        entryClass = "dev.example.$id.Plugin",
        icon = "🧩",
        permissions = emptyList(),
        author = "",
        description = "",
    )

    @Test
    fun `pinned extensions come first in the saved order`() {
        val list = listOf(extension("a"), extension("b"), extension("c"), extension("d"))
        val arranged = HomeOrder.arrange(list, pinnedIds = listOf("c", "a"), orderIds = listOf("a", "b", "c", "d"))
        assertEquals(listOf("c", "a", "b", "d"), arranged.map { it.id })
    }

    @Test
    fun `the dragged order is used for unpinned extensions`() {
        val list = listOf(extension("a"), extension("b"), extension("c"))
        val arranged = HomeOrder.arrange(list, pinnedIds = emptyList(), orderIds = listOf("c", "a", "b"))
        assertEquals(listOf("c", "a", "b"), arranged.map { it.id })
    }

    @Test
    fun `a new install with no saved position goes last by name`() {
        val list = listOf(extension("a"), extension("new", "Zebra"), extension("other", "Apple"))
        val arranged = HomeOrder.arrange(list, pinnedIds = emptyList(), orderIds = listOf("a"))
        assertEquals(listOf("a", "other", "new"), arranged.map { it.id })
    }

    @Test
    fun `ids that are no longer installed are ignored`() {
        val list = listOf(extension("a"))
        val arranged = HomeOrder.arrange(list, pinnedIds = listOf("gone"), orderIds = listOf("gone", "a"))
        assertEquals(listOf("a"), arranged.map { it.id })
    }

    @Test
    fun `moving an id reorders the list`() {
        assertEquals(listOf("b", "c", "a"), HomeOrder.move(listOf("a", "b", "c"), 0, 2))
        assertEquals(listOf("c", "a", "b"), HomeOrder.move(listOf("a", "b", "c"), 2, 0))
    }

    @Test
    fun `moving out of range changes nothing`() {
        val ids = listOf("a", "b")
        assertEquals(ids, HomeOrder.move(ids, 0, 5))
        assertEquals(ids, HomeOrder.move(ids, -1, 0))
        assertEquals(ids, HomeOrder.move(ids, 1, 1))
    }

    @Test
    fun `pinning adds the id once and unpinning removes it`() {
        assertEquals(listOf("a"), HomeOrder.togglePin(emptyList(), "a", pinned = true))
        assertEquals(listOf("a"), HomeOrder.togglePin(listOf("a"), "a", pinned = true))
        assertEquals(emptyList<String>(), HomeOrder.togglePin(listOf("a"), "a", pinned = false))
    }
}
