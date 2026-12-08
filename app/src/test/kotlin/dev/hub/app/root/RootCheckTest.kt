package dev.hub.app.root

import dev.hub.app.data.HubSettings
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
    fun `a passive check never claims root is missing`() {
        // KernelSU, KernelSU Next, SukiSU, APatch and a hidden Magisk keep su out of PATH,
        // so a file Hub cannot see proves nothing about the device.
        assertEquals(RootState.NOT_ALLOWED, passiveRootState(suPresent = false, managerInstalled = false))
        assertEquals(RootState.NOT_ALLOWED, passiveRootState(suPresent = false, managerInstalled = true))
    }

    @Test
    fun `a passive reason still points at Check root`() {
        assertTrue(
            passiveRootReason(suPresent = false, managerName = null)
                .contains("Tap Check root to try anyway"),
        )
        assertTrue(passiveRootReason(suPresent = false, managerName = "KernelSU").contains("KernelSU"))
        assertTrue(
            passiveRootReason(suPresent = true, managerName = "Magisk")
                .contains("su binary is present"),
        )
    }

    @Test
    fun `only a real failed launch reports root as unavailable`() {
        // NOT_AVAILABLE is reserved for a launch that really failed, never a passive guess.
        assertEquals(
            RootState.NOT_AVAILABLE,
            rootStateFromProbe(started = false, exitCode = -1, stdout = "", stderr = "").state,
        )
        assertNotEquals(
            RootState.NOT_AVAILABLE,
            passiveRootState(suPresent = false, managerInstalled = false),
        )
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
            stderr = "permission denied before timeout",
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
    fun `opening hub never asks for root even if granted before`() {
        assertFalse(shouldVerifyQuietly(rootWasGranted = false))
        assertFalse(shouldVerifyQuietly(rootWasGranted = true))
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
    fun `a check carries details that can be copied`() {
        val details = RootCheckDetails(
            launcher = "/system/bin/su",
            command = "id",
            exitCode = 1,
            timedOut = false,
            manager = KNOWN_ROOT_MANAGERS.first { it.name == "KernelSU" },
            error = "permission denied",
        )
        val text = rootCheckDetailsText(details)
        assertTrue(text.contains("/system/bin/su"))
        assertTrue(text.contains("id"))
        assertTrue(text.contains("exit code: 1"))
        assertTrue(text.contains("timed out: no"))
        assertTrue(text.contains("KernelSU"))
        assertTrue(text.contains("permission denied"))
    }

    @Test
    fun `copied details stay short even with a long error`() {
        val details = RootCheckDetails(
            launcher = "su",
            command = "id",
            exitCode = -1,
            timedOut = true,
            manager = null,
            error = "e".repeat(5_000),
        )
        val text = rootCheckDetailsText(details)
        assertTrue(text.length <= ROOT_DETAILS_MAX_CHARS)
        assertTrue(text.contains("timed out: yes"))
        assertTrue(text.contains("none detected"))
    }

    @Test
    fun `every known root manager has a name and a package`() {
        assertEquals(8, KNOWN_ROOT_MANAGERS.size)
        assertEquals(KNOWN_ROOT_MANAGERS.size, KNOWN_ROOT_MANAGERS.map { it.packageName }.distinct().size)
        KNOWN_ROOT_MANAGERS.forEach { manager ->
            assertTrue(manager.name.isNotBlank())
            assertTrue(manager.packageName.contains('.'))
        }
        // KernelSU, KernelSU Next, SukiSU and APatch usually show no popup of their own.
        listOf("KernelSU", "KernelSU Next", "SukiSU", "APatch").forEach { name ->
            assertFalse(KNOWN_ROOT_MANAGERS.first { it.name == name }.prompts)
        }
    }

    @Test
    fun `states that can be retried offer the button`() {
        assertTrue(RootState.NOT_ALLOWED.canAskAgain())
        assertTrue(RootState.DENIED.canAskAgain())
        assertTrue(RootState.CHECK_FAILED.canAskAgain())
        assertFalse(RootState.WAITING.canAskAgain())
    }

    @Test
    fun `check root always launches su even when no su file is visible`() {
        // KernelSU, APatch and a hidden Magisk keep su out of PATH. The button must still try, so
        // a missing path falls back to plain `su` instead of returning before the launch.
        val plan = rootRequestPlan(foundSuPath = null)
        assertEquals("su", plan.launcher)
        assertEquals("id", plan.command)
        // A visible binary is launched by its path, with the same command.
        assertEquals("/system/bin/su", rootRequestPlan("/system/bin/su").launcher)
    }

    @Test
    fun `check root still launches su with the allow root switch off`() {
        val settings = HubSettings(allowRoot = false)
        // The switch still gates the automatic probe and extension commands...
        assertFalse(RootManager.mayProbe(settings))
        // ...but Check root is the user's own request, so it always launches su.
        val plan = rootRequestPlan(foundSuPath = null)
        assertEquals("su", plan.launcher)
        assertEquals("id", plan.command)
    }
}
