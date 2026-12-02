package dev.hub.app.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateInstallerTest {

    @Test
    fun `a version becomes one safe cache file name`() {
        assertEquals("hub-update-1.2.3.apk", updateFileName("1.2.3"))
    }

    @Test
    fun `path separators cannot escape the cache folder`() {
        val name = updateFileName("../../evil/1.0")
        assertEquals("hub-update-evil_1.0.apk", name)
        assertFalse(name.contains('/'))
        assertFalse(name.contains(".."))
        assertTrue(name.endsWith(".apk"))
    }

    @Test
    fun `a blank version still gets a usable name`() {
        assertEquals("hub-update-latest.apk", updateFileName("   "))
        assertEquals("hub-update-latest.apk", updateFileName("---"))
    }

    @Test
    fun `a very long tag is truncated`() {
        val name = updateFileName("9".repeat(200))
        assertTrue(name.length < 70)
        assertTrue(name.endsWith(".apk"))
    }
}
