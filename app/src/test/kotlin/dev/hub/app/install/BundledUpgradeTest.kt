package dev.hub.app.install

import dev.hub.app.data.InstalledExtension
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Bundled samples: install once, upgrade only bundled copies, never bring back removed ones. */
class BundledUpgradeTest {

    @Test
    fun `first run installs a missing sample`() {
        assertEquals(BundledAction.INSTALL, bundledAction(null, "1.0.0", seeded = false))
    }

    @Test
    fun `a removed sample stays removed after seeding`() {
        assertEquals(BundledAction.SKIP, bundledAction(null, "1.0.0", seeded = true))
    }

    @Test
    fun `a newer bundled manifest upgrades the bundled copy`() {
        assertEquals(
            BundledAction.UPGRADE,
            bundledAction(bundled("1.0.0"), "1.1.0", seeded = true),
        )
    }

    @Test
    fun `the same or an older bundled version is left alone`() {
        assertEquals(BundledAction.SKIP, bundledAction(bundled("1.1.0"), "1.1.0", seeded = true))
        assertEquals(BundledAction.SKIP, bundledAction(bundled("1.2.0"), "1.1.0", seeded = true))
        assertEquals(BundledAction.SKIP, bundledAction(bundled("1.0.0"), "1.0.0", seeded = false))
    }

    @Test
    fun `a repository extension with the same id is never upgraded`() {
        assertEquals(
            BundledAction.SKIP,
            bundledAction(bundled("1.0.0", repo = "someone/compass"), "2.0.0", seeded = true),
        )
        assertFalse(isBundledCopy(bundled("1.0.0", repo = "someone/compass")))
    }

    @Test
    fun `a local extension with the same id is never upgraded`() {
        assertEquals(
            BundledAction.SKIP,
            bundledAction(bundled("1.0.0", local = true), "2.0.0", seeded = true),
        )
        assertFalse(isBundledCopy(bundled("1.0.0", local = true)))
    }

    @Test
    fun `a bundled copy is recognised by its source`() {
        assertTrue(isBundledCopy(bundled("1.0.0")))
    }

    private fun bundled(version: String, repo: String? = null, local: Boolean = false) =
        InstalledExtension(
            id = "compass",
            name = "Compass",
            version = version,
            entryClass = "dev.hub.extensions.compass.CompassExtension",
            icon = "🧭",
            permissions = listOf("sensors"),
            author = "Hub",
            description = "",
            repo = repo,
            local = local,
        )
}
