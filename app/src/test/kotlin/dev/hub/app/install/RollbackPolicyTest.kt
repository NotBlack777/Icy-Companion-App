package dev.hub.app.install

import dev.hub.app.data.InstalledExtension
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RollbackPolicyTest {

    private fun extension(
        autoUpdate: Boolean = true,
        enabled: Boolean = true,
    ) = InstalledExtension(
        id = "dev.example.plugin",
        name = "Plugin",
        version = "2.0.0",
        entryClass = "dev.example.Plugin",
        icon = "🧩",
        permissions = listOf("sensors", "root"),
        author = "someone",
        description = "",
        autoUpdate = autoUpdate,
        enabled = enabled,
    )

    @Test
    fun `a revoked permission stays revoked after a rollback`() {
        // Approved now is only "sensors"; the older manifest also asked for root and camera.
        val kept = rollbackPermissions(
            approved = listOf("sensors"),
            requested = listOf("sensors", "root", "camera"),
        )
        assertEquals(listOf("sensors"), kept)
    }

    @Test
    fun `permissions the older version never asked for are dropped`() {
        val kept = rollbackPermissions(
            approved = listOf("sensors", "microphone"),
            requested = listOf("SENSORS"),
        )
        assertEquals(listOf("sensors"), kept)
    }

    @Test
    fun `a fully approved set survives a rollback`() {
        val kept = rollbackPermissions(
            approved = listOf("root", "sensors"),
            requested = listOf("sensors", "root"),
        )
        assertEquals(listOf("root", "sensors"), kept)
    }

    @Test
    fun `the auto updater skips pinned and disabled extensions`() {
        assertTrue(autoUpdateEligible(extension()))
        assertFalse(autoUpdateEligible(extension(autoUpdate = false)))
        assertFalse(autoUpdateEligible(extension(enabled = false)))
        assertFalse(autoUpdateEligible(extension(autoUpdate = false, enabled = false)))
    }
}
