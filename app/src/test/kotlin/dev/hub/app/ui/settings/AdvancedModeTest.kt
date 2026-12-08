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
    fun `advanced entries leave their own page while the mode is off`() {
        val hiddenWhileOff = SettingsCatalog.inCategory(SettingsCategory.EXTENSIONS, advancedMode = false)
            .map { it.id }
        val shownWhileOn = SettingsCatalog.inCategory(SettingsCategory.EXTENSIONS, advancedMode = true)
            .map { it.id }
        assertFalse("security.developer" in hiddenWhileOff)
        assertTrue("security.developer" in shownWhileOn)
        // A normal switch is always there.
        assertTrue("security.safe-mode" in hiddenWhileOff)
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
