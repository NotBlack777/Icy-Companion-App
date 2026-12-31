package dev.hub.app.data

import dev.hub.app.install.BundledAction
import dev.hub.app.install.bundledAction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One extension id has one installed record, whether it came from Hub's assets or the Store. */
class StoreIdentityTest {

    private fun extension(
        id: String = "notes",
        repo: String? = null,
        local: Boolean = false,
        version: String = "1.0.0",
        publisherKey: String? = null,
    ) = InstalledExtension(
        id = id,
        name = "Notes",
        version = version,
        entryClass = "dev.hub.extensions.notes.NotesExtension",
        icon = "n",
        permissions = emptyList(),
        author = "NotBlack777",
        description = "",
        repo = repo,
        local = local,
        publisherKey = publisherKey,
    )

    @Test
    fun `a store install replaces the built-in copy with the publisher release`() {
        val bundled = extension()
        val entry = StoreEntry(name = "Notes", repo = "NotBlack777/hub-notes", id = "notes")
        assertEquals(bundled, StoreInstallMatch.installedFor(entry, listOf(bundled)))
        assertEquals("Get from Store", StoreInstallMatch.actionLabel(bundled))
        assertTrue(StoreInstallMatch.sourceNote(bundled)!!.contains("replaces this built-in copy"))

        // After the Store install the record has a repo, so Hub's bundled upgrade never touches it.
        val fromStore = bundled.copy(repo = "NotBlack777/hub-notes", publisherKey = "abc")
        assertEquals(BundledAction.SKIP, bundledAction(fromStore, bundledVersion = "2.0.0", seeded = false))
        assertEquals(BundledAction.SKIP, bundledAction(bundled, bundledVersion = "1.0.0", seeded = false))
        assertEquals(BundledAction.UPGRADE, bundledAction(bundled, bundledVersion = "2.0.0", seeded = false))
    }

    @Test
    fun `store button labels tell built-in local and repo copies apart`() {
        assertEquals("Install", StoreInstallMatch.actionLabel(null))
        assertNull(StoreInstallMatch.sourceNote(null))
        assertEquals("Reinstall", StoreInstallMatch.actionLabel(extension(repo = "NotBlack777/hub-notes")))
        assertEquals("Install release", StoreInstallMatch.actionLabel(extension(local = true)))
    }

    @Test
    fun `a local copy is not treated as a bundled copy`() {
        val local = extension(local = true)
        assertEquals(BundledAction.SKIP, bundledAction(local, bundledVersion = "2.0.0", seeded = false))
        assertTrue(StoreInstallMatch.sourceNote(local)!!.contains("local file"))
    }
}
