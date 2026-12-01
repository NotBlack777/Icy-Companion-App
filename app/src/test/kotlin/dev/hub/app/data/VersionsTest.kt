package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Version ordering decides which update Hub offers and which install it refuses as a downgrade,
 * so the edge cases (missing segments, pre-releases, build metadata) are pinned down here.
 */
class VersionsTest {

    private fun assertOlder(older: String, newer: String) {
        assertTrue("expected $older < $newer", compareVersions(older, newer) < 0)
        assertTrue("expected $newer > $older", compareVersions(newer, older) > 0)
    }

    private fun assertSame(a: String, b: String) {
        assertEquals("expected $a == $b", 0, compareVersions(a, b))
        assertEquals("expected $b == $a", 0, compareVersions(b, a))
    }

    @Test
    fun `plain versions compare by number not by text`() {
        assertOlder("1.2.9", "1.2.10")
        assertOlder("1.9.0", "1.10.0")
        assertOlder("9.0.0", "10.0.0")
        assertOlder("1.0.0", "1.0.1")
    }

    @Test
    fun `missing segments count as zero`() {
        assertSame("1.2", "1.2.0")
        assertSame("1", "1.0.0")
        assertSame("1.2.0.0", "1.2")
        assertOlder("1.2", "1.2.1")
    }

    @Test
    fun `a v prefix and build metadata do not change the order`() {
        assertSame("v1.2.3", "1.2.3")
        assertSame("V1.2.3", "1.2.3")
        assertSame("1.2.3+build.7", "1.2.3")
        // The build number must not be read as a pre-release marker.
        assertSame("1.2.3+build-9", "1.2.3")
        assertOlder("1.2.3+build.1", "1.2.4")
    }

    @Test
    fun `a release is newer than a pre-release of the same version`() {
        assertOlder("1.0.0-rc.1", "1.0.0")
        assertOlder("1.0.0-beta", "1.0.0")
        assertOlder("2.0.0-alpha", "2.0.0")
    }

    @Test
    fun `pre-release identifiers compare numerically and by label`() {
        assertOlder("1.0.0-rc.1", "1.0.0-rc.2")
        assertOlder("1.0.0-rc.2", "1.0.0-rc.10")
        assertOlder("1.0.0-alpha", "1.0.0-beta")
        assertOlder("1.0.0-1", "1.0.0-alpha")
        // A longer list that starts the same sorts after the shorter one.
        assertOlder("1.0.0-rc.1", "1.0.0-rc.1.1")
    }

    @Test
    fun `the downgrade guard only blocks strictly older versions`() {
        assertTrue(isVersionDowngrade("1.0.0", "1.0.1"))
        assertTrue(isVersionDowngrade("v1.2", "1.2.1"))
        assertTrue(isVersionDowngrade("1.0.0-rc.1", "1.0.0"))

        assertFalse(isVersionDowngrade("1.0.1", "1.0.0"))
        assertFalse("a reinstall of the same version is allowed", isVersionDowngrade("1.0.0", "1.0.0"))
        assertFalse(isVersionDowngrade("1.0.0", "1.0.0-rc.1"))
        assertFalse(isVersionDowngrade("v1.2", "1.2"))
    }

    @Test
    fun `isVersionAtLeast rejects text that is not a version`() {
        assertTrue(isVersionAtLeast("1.2.3", "1.2.0"))
        assertTrue(isVersionAtLeast("1.2", "1.2.0"))
        assertFalse(isVersionAtLeast("1.1.9", "1.2.0"))
        assertFalse(isVersionAtLeast("latest", "1.0.0"))
        assertFalse(isVersionAtLeast("", "1.0.0"))
    }

    @Test
    fun `parseVersionOrNull accepts dotted numbers and nothing else`() {
        assertEquals(listOf(1, 2, 3), parseVersionOrNull("1.2.3"))
        assertEquals(listOf(1, 2), parseVersionOrNull(" v1.2+build "))
        assertEquals(listOf(2, 0, 0), parseVersionOrNull("2.0.0-rc1"))
        assertEquals(null, parseVersionOrNull("1.2.x"))
        assertEquals(null, parseVersionOrNull("1..2"))
        assertEquals(null, parseVersionOrNull("-"))
        assertEquals(null, parseVersionOrNull("99999999999"))
    }
}
