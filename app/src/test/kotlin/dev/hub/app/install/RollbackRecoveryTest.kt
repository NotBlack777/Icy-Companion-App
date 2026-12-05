package dev.hub.app.install

import dev.hub.app.plugin.ExtensionStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield

class RollbackRecoveryTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val id = "dev.example.plugin"

    @Test
    fun `abortRollback puts the newer copy back and drops the held one`() {
        val storage = storageWithTwoVersions(liveVersion = "newer", previousVersion = "older")
        val live = storage.dirFor(id)

        assertEquals(ExtensionStorage.RollbackStart.SWAPPED, storage.beginRollback(id))
        assertEquals("older", File(live, "marker").readText())
        assertTrue(storage.rollbackDir(id).exists())

        assertTrue(storage.abortRollback(id))
        assertFalse(storage.rollbackDir(id).exists())
        assertEquals("newer", File(live, "marker").readText())
        assertEquals("older", File(storage.previousDir(id), "marker").readText())
    }

    @Test
    fun `beginRollback refuses and leaves the live install alone when nothing is kept aside`() {
        val storage = storageWithTwoVersions(liveVersion = "newer", previousVersion = null)
        val live = storage.dirFor(id)

        assertEquals(ExtensionStorage.RollbackStart.UNCHANGED, storage.beginRollback(id))
        assertTrue(live.isDirectory)
        assertEquals("newer", File(live, "marker").readText())
        assertFalse(storage.rollbackDir(id).exists())
    }

    @Test
    fun `abort preserves both versions when previous path is occupied`() {
        val storage = storageWithTwoVersions("newer", "older")
        assertEquals(ExtensionStorage.RollbackStart.SWAPPED, storage.beginRollback(id))
        storage.previousDir(id).mkdirs()
        assertFalse(storage.abortRollback(id))
        assertEquals("older", File(storage.dirFor(id), "marker").readText())
        assertEquals("newer", File(storage.root, "$id.rollback/marker").readText())
    }

    @Test
    fun `transactions for the same extension wait for the current operation`() = runBlocking {
        val storage = storageWithTwoVersions("newer", "older")
        val acquired = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val first = async {
            storage.withTransaction(id) { acquired.complete(Unit); release.await() }
        }
        acquired.await()
        var secondEntered = false
        val second = async { storage.withTransaction(id) { secondEntered = true } }
        yield()
        assertFalse(secondEntered)
        release.complete(Unit)
        first.await()
        second.await()
        assertTrue(secondEntered)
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
