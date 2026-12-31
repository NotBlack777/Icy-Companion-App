package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootConsentAndLockTest {

    @Test
    fun `root consent is only needed when root is approved and the switch is on`() {
        assertEquals(RootConsentDecision.NOT_NEEDED, rootConsentDecision(listOf("camera"), true, null))
        assertEquals(RootConsentDecision.NOT_NEEDED, rootConsentDecision(listOf("root"), false, null))
        assertEquals(RootConsentDecision.NOT_NEEDED, rootConsentDecision(emptyList(), true, null))
    }

    @Test
    fun `the first open asks and saved answers are remembered`() {
        assertEquals(RootConsentDecision.ASK, rootConsentDecision(listOf("root"), true, null))
        assertEquals(RootConsentDecision.ASK, rootConsentDecision(listOf("root"), true, "unknown"))
        assertEquals(RootConsentDecision.ALLOWED, rootConsentDecision(listOf(" ROOT "), true, "allowed"))
        assertEquals(RootConsentDecision.DENIED, rootConsentDecision(listOf("root"), true, "DENIED"))
    }

    @Test
    fun `the lock comes back after the chosen time away`() {
        assertFalse(relockAfterBackground(null, 100_000, 60))
        assertFalse(relockAfterBackground(1_000, 30_000, 60))
        assertTrue(relockAfterBackground(1_000, 61_000, 60))
        assertTrue(relockAfterBackground(1_000, 1_000, 0))
        assertFalse(relockAfterBackground(1_000, 999_999, -1))
    }

    @Test
    fun `lock timeout falls back to one minute`() {
        assertEquals(LockTimeout.ONE_MINUTE, LockTimeout.fromId(null))
        assertEquals(LockTimeout.ONE_MINUTE, LockTimeout.fromId("old"))
        assertEquals(LockTimeout.IMMEDIATE, LockTimeout.fromId("IMMEDIATE"))
        assertEquals(LockTimeout.FIVE_MINUTES, LockTimeout.fromId("FIVE_MINUTES"))
    }
}
