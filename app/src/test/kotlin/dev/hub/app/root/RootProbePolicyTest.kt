package dev.hub.app.root

import dev.hub.app.data.HubSettings
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Probing for root runs `su`, which can make the device's root manager show a prompt. Hub's own
 * policy is that this never happens while the superuser switch is off (or in safe mode), so
 * opening Settings or starting Hub must not ask for root behind the user's back.
 */
class RootProbePolicyTest {

    @Test
    fun `root switched on and safe mode off may probe`() {
        assertTrue(RootManager.mayProbe(HubSettings(allowRoot = true)))
    }

    @Test
    fun `root switched off never probes`() {
        assertFalse(RootManager.mayProbe(HubSettings()))
        assertFalse(RootManager.mayProbe(HubSettings(allowRoot = false, safeMode = false)))
    }

    @Test
    fun `safe mode never probes even when root is allowed`() {
        assertFalse(RootManager.mayProbe(HubSettings(allowRoot = true, safeMode = true)))
    }
}
