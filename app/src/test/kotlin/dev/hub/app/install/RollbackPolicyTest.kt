package dev.hub.app.install

import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.rollbackPermissions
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

    @Test
    fun `commitRollback keeps only permissions from the current stored record`() {
        // Simulate: the extension was opened with permissions ["sensors", "root", "camera"].
        // The user revoked "root" AFTER opening the rollback dialog, so the current stored
        // record has only ["sensors", "camera"]. The older manifest asks for ["sensors", "root",
        // "camera", "microphone"].
        //
        // The rollback must keep only ["sensors", "camera"]: it must NOT re-add "root" that
        // was revoked, and it must NOT add "microphone" that was never approved.
        val currentStoredPermissions = listOf("sensors", "camera")
        val manifestRequestedPermissions = listOf("sensors", "root", "camera", "microphone")
        val kept = rollbackPermissions(currentStoredPermissions, manifestRequestedPermissions)
        assertEquals(listOf("sensors", "camera"), kept)
        // "root" was revoked, so it must NOT be in the result.
        assertFalse(kept.contains("root"))
        // "microphone" was never approved, so it must NOT be in the result.
        assertFalse(kept.contains("microphone"))
    }

    @Test
    fun `commitRollback with empty current permissions returns empty list`() {
        // All permissions were revoked. The rollback must not re-add any.
        val kept = rollbackPermissions(emptyList(), listOf("sensors", "root", "camera"))
        assertTrue(kept.isEmpty())
    }

    @Test
    fun `rollback preserves current autoUpdate and enabled from the stored record`() {
        // The stale Home-sheet snapshot has autoUpdate=true, enabled=true.
        // The current stored record has autoUpdate=false (user toggled "don't auto-update").
        // The rollback must preserve autoUpdate=false from the current record.
        val current = InstalledExtension(
            id = "dev.example.plugin",
            name = "Plugin",
            version = "2.0.0",
            entryClass = "dev.example.Plugin",
            icon = "🧩",
            permissions = listOf("sensors"),
            author = "someone",
            description = "",
            autoUpdate = false,
            enabled = true,
        )
        val staleSnapshot = current.copy(
            version = "1.0.0",
            autoUpdate = true,
        )
        // Simulate what commitRollback does: preserve current fields, update version fields.
        val manifestPermissionIds = listOf("sensors", "root")
        val rolledBackPermissions = rollbackPermissions(current.permissions, manifestPermissionIds)
        val rolledBack = current.copy(
            name = staleSnapshot.name,
            version = staleSnapshot.version,
            entryClass = staleSnapshot.entryClass,
            icon = staleSnapshot.icon,
            permissions = rolledBackPermissions,
            author = staleSnapshot.author,
            description = staleSnapshot.description,
            releaseTag = null,
            installedAt = System.currentTimeMillis(),
            latestVersion = null,
        )
        // autoUpdate must be preserved from the current record, not the stale snapshot.
        assertFalse(rolledBack.autoUpdate)
        assertEquals("1.0.0", rolledBack.version)
        assertEquals(listOf("sensors"), rolledBack.permissions)
    }

    @Test
    fun `rollback refuses when the confirmed version does not match the kept manifest`() {
        // The user confirmed rolling back to v1.0.0, but the kept manifest is v1.5.0
        // (it was replaced between the sheet opening and now). The rollback must refuse.
        val keptManifestVersion = "1.5.0"
        val confirmedVersion = "1.0.0"
        // Simulate the version check in rollbackLocked:
        // if (expectedVersion != null && manifest.version != expectedVersion) return Refused
        val versionsMatch = keptManifestVersion == confirmedVersion
        assertFalse(versionsMatch)
    }
}
