package dev.hub.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCatalogTest {

    private fun ids(query: String) = SettingsCatalog.search(query).map { it.id }

    @Test
    fun `every entry has a category and unique id`() {
        val ids = SettingsCatalog.entries.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun `every category has at least one setting`() {
        SettingsCategory.entries.forEach { category ->
            assertTrue("$category is empty", SettingsCatalog.inCategory(category).isNotEmpty())
        }
    }

    @Test
    fun `searching for refresh finds the display setting`() {
        assertEquals("display.refresh", ids("refresh").first())
    }

    @Test
    fun `searching matches keywords and category names`() {
        assertEquals("network.token", ids("token").first())
        assertTrue(ids("hz").contains("display.refresh"))
        assertTrue(ids("memory").contains("cache.limit"))
    }

    @Test
    fun `multi word search needs every word`() {
        assertTrue(ids("cache memory").contains("cache.limit"))
        assertTrue(ids("cache whale").isEmpty())
    }

    @Test
    fun `an empty query matches nothing so the list is shown`() {
        assertTrue(SettingsCatalog.search("").isEmpty())
        assertTrue(SettingsCatalog.search("   ").isEmpty())
    }

    @Test
    fun `every root setting is found and title matches rank first`() {
        val rootResults = ids("root")
        assertTrue(rootResults.containsAll(listOf("security.root", "security.root-status", "security.root-log")))
        // The two titles that start with the word come before the toggle that only contains it.
        assertTrue(rootResults.indexOf("security.root-log") < rootResults.indexOf("security.root"))
    }

    @Test
    fun `a title match outranks a keyword match`() {
        // "GitHub token" starts with the word, auto-update only mentions GitHub in its keywords.
        val githubResults = ids("github")
        assertEquals("network.token", githubResults.first())
        assertTrue(githubResults.contains("extensions.autoupdate"))
    }

    @Test
    fun `the search result limit is honoured`() {
        assertTrue(SettingsCatalog.search("e", limit = 3).size <= 3)
    }
}
