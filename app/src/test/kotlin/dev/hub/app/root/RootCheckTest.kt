package dev.hub.app.root

import dev.hub.app.root.RootManager.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Root status row used to say "not granted" without ever asking, so a superuser app never saw
 * a request. These tests pin the six states the user must be able to tell apart, the mapping onto
 * the command gate, and the rule that opening Hub never asks for root.
 */
class RootCheckTest {

    @Test
    fun `no su binary means root is not available`() {
        assertEquals(RootState.NOT_AVAILABLE, passiveRootState(suPresent = false, managerInstalled = false))
        assertEquals(RootState.NOT_AVAILABLE, passiveRootState(suPresent = false, managerInstalled = true))
    }

    @Test
    fun `an su binary that was never allowed is its own state`() {
        assertEquals(RootState.NOT_ALLOWED, passiveRootState(suPresent = true, managerInstalled = true))
    }

    @Test
    fun `a successful id is the allowed state`() {
        val check = rootStateFromProbe(started = true, exitCode = 0, stdout = "uid=0(root) gid=0(root)", stderr = "")
        assertEquals(RootState.ALLOWED, check.state)
    }

    @Test
    fun `a refused request is the denied state`() {
        val check = rootStateFromProbe(started = true, exitCode = 1, stdout = "", stderr = "permission denied")
        assertEquals(RootState.DENIED, check.state)
    }

    @Test
    fun `a timeout is reported as a failed check, not a denial`() {
        val check = rootStateFromProbe(
            started = true,
            exitCode = -1,
            stdout = "",
            stderr = "Command timed out after 30000ms.",
            timedOut = true,
        )
        assertEquals(RootState.CHECK_FAILED, check.state)
        assertTrue(check.reason.orEmpty().contains("did not answer"))
    }

    @Test
    fun `su that cannot be started is not available`() {
        val check = rootStateFromProbe(started = false, exitCode = -1, stdout = "", stderr = "")
        assertEquals(RootState.NOT_AVAILABLE, check.state)
    }

    @Test
    fun `a missing su binary in the result is not available`() {
        val check = rootStateFromProbe(
            started = true,
            exitCode = 127,
            stdout = "",
            stderr = "su: no such file or directory",
        )
        assertEquals(RootState.NOT_AVAILABLE, check.state)
    }

    @Test
    fun `opening hub never asks for root unless it was granted before`() {
        assertFalse(shouldVerifyQuietly(rootWasGranted = false))
        assertTrue(shouldVerifyQuietly(rootWasGranted = true))
    }

    @Test
    fun `only an allowed check maps onto the extension command gate`() {
        assertEquals(Status.GRANTED, rootStateStatus(RootState.ALLOWED))
        assertEquals(Status.DENIED, rootStateStatus(RootState.DENIED))
        assertEquals(Status.UNAVAILABLE, rootStateStatus(RootState.NOT_AVAILABLE))
        // Waiting, not-yet-allowed and failed checks must never open the gate.
        listOf(RootState.WAITING, RootState.NOT_ALLOWED, RootState.CHECK_FAILED).forEach { state ->
            assertNotEquals(Status.GRANTED, rootStateStatus(state))
        }
    }

    @Test
    fun `every state has a plain headline`() {
        RootState.entries.forEach { state ->
            assertTrue(state.headline().isNotBlank())
        }
        assertEquals("Root allowed", RootState.ALLOWED.headline())
        assertEquals("Waiting for your answer in your superuser app…", RootState.WAITING.headline())
    }

    @Test
    fun `an allowed check points at the switch instead of turning it on`() {
        val hint = RootState.ALLOWED.followUp().orEmpty()
        assertTrue(hint.contains("Allow root"))
        assertTrue(hint.contains("Turn on"))
    }

    @Test
    fun `a denial says hub will not ask again by itself`() {
        assertTrue(RootState.DENIED.followUp().orEmpty().contains("will not ask again"))
    }

    @Test
    fun `states that can be retried offer the button`() {
        assertTrue(RootState.NOT_ALLOWED.canAskAgain())
        assertTrue(RootState.DENIED.canAskAgain())
        assertTrue(RootState.CHECK_FAILED.canAskAgain())
        assertFalse(RootState.WAITING.canAskAgain())
    }
}
