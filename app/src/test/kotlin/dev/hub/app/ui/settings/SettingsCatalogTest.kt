package dev.hub.app.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCatalogTest {

    // These tests are about relevance; Advanced mode is switched on so the power-user entries
    // are part of the set being ranked.
    private fun ids(query: String, advanced: Boolean = true) =
        SettingsCatalog.search(query, advancedMode = advanced).map { it.id }

    @Test
    fun `every entry has a category and unique id`() {
        val ids = SettingsCatalog.entries.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
    }

    @Test
    fun `every category has at least one setting`() {
        SettingsCategory.entries.forEach { category ->
            assertTrue("$category is empty", SettingsCatalog.inCategory(category, advancedMode = true).isNotEmpty())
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
        assertTrue(SettingsCatalog.search("", advancedMode = true).isEmpty())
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

    @Test
    fun `every normal setting lives in exactly one category page and has a group`() {
        val normal = SettingsCatalog.entries.filter { !it.advanced }
        val pages = SettingsCategory.entries.filter { it != SettingsCategory.ADVANCED }
        pages.forEach { category ->
            val ids = SettingsCatalog.inCategory(category).map { it.id }
            assertEquals("$category lists a setting twice", ids.size, ids.distinct().size)
            SettingsCatalog.inCategory(category).forEach { entry ->
                assertTrue("${entry.id} has no group heading", entry.group.isNotBlank())
            }
        }
        val listed = pages.flatMap { SettingsCatalog.inCategory(it).map { entry -> entry.id } }
        assertEquals(normal.map { it.id }.sorted(), listed.sorted())
        // Root switches belong to Security only; they never show up on another page.
        assertTrue("security.root" in SettingsCatalog.inCategory(SettingsCategory.SECURITY).map { it.id })
        assertTrue("security.root" !in SettingsCatalog.inCategory(SettingsCategory.UPDATER).map { it.id })
        assertTrue("security.root" !in SettingsCatalog.inCategory(SettingsCategory.EXTENSIONS).map { it.id })
    }

    @Test
    fun `groups split a category into readable sections`() {
        val rows = SettingsCatalog.rows(SettingsCategory.UPDATER)
        val headings = rows.mapNotNull { it.heading }
        assertEquals(listOf("Version", "Automatic checks", "Check now"), headings)
        // The heading is attached to the first row of the group, not repeated on every card.
        assertEquals("updater.version", rows.first().entry.id)
        assertEquals("Version", rows.first().heading)
        val byId = rows.associateBy { it.entry.id }
        assertEquals("Automatic checks", byId.getValue("updater.auto").heading)
        // The second switch of the same group has no heading of its own.
        assertTrue(byId.getValue("updater.notifications").heading == null)
    }
}
