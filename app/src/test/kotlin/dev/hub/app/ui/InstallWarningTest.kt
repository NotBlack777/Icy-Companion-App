package dev.hub.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test

/** The install screen must name every real risk, not only "app-private data". */
class InstallWarningTest {

    @Test
    fun `warning says plugins are not sandboxed and can read the token, use permissions and root`() {
        val text = installWarningText(needsRoot = false).lowercase()
        assertTrue("no sandbox warning", text.contains("not sandbox"))
        assertTrue("saved token", text.contains("token"))
        assertTrue("Hub's granted permissions", text.contains("every permission you granted to hub"))
        assertTrue("root when Hub is approved", text.contains("use root if you approved root for hub"))
    }

    @Test
    fun `a root extension also warns about superuser`() {
        val text = installWarningText(needsRoot = true)
        assertTrue(text.contains("superuser"))
        assertTrue(text.contains("full control"))
    }
}
