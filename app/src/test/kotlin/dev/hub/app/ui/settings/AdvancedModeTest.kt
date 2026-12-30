package dev.hub.app.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdvancedModeTest {

    @Test
    fun `the advanced category is hidden until advanced mode is on`() {
        assertFalse(SettingsCategory.ADVANCED in SettingsCatalog.visibleCategories(advancedMode = false))
        assertTrue(SettingsCategory.ADVANCED in SettingsCatalog.visibleCategories(advancedMode = true))
    }

    @Test
    fun `advanced entries live on the advanced page only`() {
        SettingsCategory.entries.filter { it != SettingsCategory.ADVANCED }.forEach { category ->
            val page = SettingsCatalog.inCategory(category, advancedMode = true).map { it.id }
            assertFalse("$category duplicates an advanced entry", "security.developer" in page)
            assertFalse("$category duplicates an advanced entry", "network.token" in page)
        }
        // A normal switch stays on its own page either way.
        assertTrue("security.safe-mode" in SettingsCatalog.inCategory(SettingsCategory.EXTENSIONS, advancedMode = false).map { it.id })
    }

    @Test
    fun `the advanced page collects every advanced entry`() {
        val advancedPage = SettingsCatalog.inCategory(SettingsCategory.ADVANCED).map { it.id }
        assertTrue("network.token" in advancedPage)
        assertTrue("security.developer" in advancedPage)
        // The mode switch itself stays on the About page so it can be turned back on.
        assertFalse("advanced.mode" in advancedPage)
    }

    @Test
    fun `search hides advanced results while the mode is off`() {
        assertTrue(SettingsCatalog.search("github token", advancedMode = false).isEmpty())
        assertTrue(SettingsCatalog.search("github token", advancedMode = true).isNotEmpty())
        // Normal settings are found either way.
        assertTrue(SettingsCatalog.search("safe mode", advancedMode = false).isNotEmpty())
    }
}
