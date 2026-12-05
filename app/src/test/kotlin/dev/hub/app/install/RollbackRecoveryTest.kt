package dev.hub.app.install

import dev.hub.app.plugin.ExtensionStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RollbackRecoveryTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val id = "dev.example.plugin"

    @Test
    fun `abortRollback puts the newer copy back and drops the held one`() {
        val storage = storageWithTwoVersions(liveVersion = "newer", previousVersion = "older")
        val live = storage.dirFor(id)

        assertTrue(storage.beginRollback(id))
        assertEquals("older", File(live, "marker").readText())
        assertTrue(storage.rollbackDir(id).exists())

        assertTrue(storage.abortRollback(id))
        assertFalse(storage.rollbackDir(id).exists())
        assertEquals("newer", File(live, "marker").readText())
    }

    @Test
    fun `beginRollback refuses and leaves the live install alone when nothing is kept aside`() {
        val storage = storageWithTwoVersions(liveVersion = "newer", previousVersion = null)
        val live = storage.dirFor(id)

        assertFalse(storage.beginRollback(id))
        assertTrue(live.isDirectory)
        assertEquals("newer", File(live, "marker").readText())
        assertFalse(storage.rollbackDir(id).exists())
    }

    private fun storageWithTwoVersions(liveVersion: String, previousVersion: String?): ExtensionStorage {
        val storage = ExtensionStorage(temp.newFolder("extensions"))
        val live = storage.dirFor(id)
        File(live, "marker").writeText(liveVersion)
        if (previousVersion != null) {
            val previous = storage.previousDir(id).apply { mkdirs() }
            File(previous, "marker").writeText(previousVersion)
        }
        return storage
    }
}
