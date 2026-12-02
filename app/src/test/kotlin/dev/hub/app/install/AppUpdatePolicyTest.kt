package dev.hub.app.install

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatePolicyTest {

    @Test
    fun `release tags lose the v prefix`() {
        assertEquals("1.1.0", releaseVersion("v1.1.0"))
        assertEquals("1.1.0", releaseVersion(" 1.1.0 "))
    }

    @Test
    fun `blank tags are ignored`() {
        assertNull(releaseVersion(""))
        assertNull(releaseVersion("   "))
        assertNull(releaseVersion("v"))
    }

    @Test
    fun `a newer release tag is an update`() {
        assertTrue(appUpdateAvailable("v1.1.0", "1.0.1"))
        assertTrue(appUpdateAvailable("v2.0.0", "1.99.99"))
    }

    @Test
    fun `the same or an older release is not an update`() {
        assertFalse(appUpdateAvailable("v1.1.0", "1.1.0"))
        assertFalse(appUpdateAvailable("v1.0.1", "1.1.0"))
    }

    @Test
    fun `the first check is always due`() {
        assertTrue(shouldCheckForAppUpdate(now = 10_000L, lastChecked = 0L))
    }

    @Test
    fun `a check inside the interval is skipped`() {
        val now = 3L * AppUpdateChecker.CHECK_INTERVAL_MS
        assertFalse(
            shouldCheckForAppUpdate(
                now = now,
                lastChecked = now - AppUpdateChecker.CHECK_INTERVAL_MS + 1,
            ),
        )
    }

    @Test
    fun `a check at the interval is due`() {
        val now = 3L * AppUpdateChecker.CHECK_INTERVAL_MS
        assertTrue(
            shouldCheckForAppUpdate(
                now = now,
                lastChecked = now - AppUpdateChecker.CHECK_INTERVAL_MS,
            ),
        )
    }

    @Test
    fun `a clock that moved backwards still checks`() {
        assertTrue(shouldCheckForAppUpdate(now = 5_000L, lastChecked = 10_000L))
    }
}
