package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShareLinksTest {

    @Test
    fun `a repository becomes a hub link`() {
        assertEquals("hub://extension/owner/repo", ShareLinks.extensionLink("owner/repo"))
    }

    @Test
    fun `a missing repository cannot be shared`() {
        assertNull(ShareLinks.extensionLink(null))
        assertNull(ShareLinks.extensionLink("   "))
    }

    @Test
    fun `a hub link becomes the repository input`() {
        assertEquals("owner/repo", ShareLinks.installInput("hub://extension/owner/repo"))
        assertEquals("owner/repo", ShareLinks.installInput("  HUB://extension/owner/repo/  "))
    }

    @Test
    fun `plain input is left alone`() {
        assertEquals("owner/repo", ShareLinks.installInput(" owner/repo "))
        assertEquals(
            "https://github.com/owner/repo",
            ShareLinks.installInput("https://github.com/owner/repo"),
        )
    }

    @Test
    fun `share text carries the link`() {
        assertEquals(
            "Install Compass with Hub: hub://extension/owner/repo",
            ShareLinks.shareText("Compass", "owner/repo"),
        )
        assertNull(ShareLinks.shareText("Bundled", null))
    }
}
