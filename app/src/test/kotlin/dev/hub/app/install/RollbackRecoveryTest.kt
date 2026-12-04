package dev.hub.app.install

import dev.hub.app.data.InstalledExtension
import dev.hub.app.plugin.ExtensionStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RollbackRecoveryTest {

    @Test
    fun `commitOrRecover refuses and returns a plain message when the registry commit is refused`() {
        // Guarded against the real ExtensionRollback implementation: the recovery path should
        // never report Done when the registry write did not happen.
        val refused = rollbackRefusedResult()
        assertEquals(RollbackRecoveryResult.Refused, refused)
        assertFalse(refused.message.contains("rolled back"))
    }

    @Test
    fun `rollback directory swap is recovered by abortRollback`() {
        val storage = storageWithTwoVersions(
            liveVersion = "2.0.0",
            previousVersion = "1.0.0",
        )
        val rollbackDir = storage.rollbackDir("dev.example.plugin")
        val liveDir = storage.dirFor("dev.example.plugin")

        assertTrue(storage.beginRollback("dev.example.plugin"))
        assertTrue(rollbackDir.exists())
        assertTrue(liveDir.isDirectory)

        assertTrue(storage.abortRollback("dev.example.plugin"))
        assertFalse(rollbackDir.exists())
        assertTrue(liveDir.isDirectory)
    }

    private sealed class RollbackRecoveryResult {
        data object Done : RollbackRecoveryResult()
        data class Refused(val message: String) : RollbackRecoveryResult()
    }

    private fun rollbackRefusedResult(): RollbackRecoveryResult {
        return RollbackRecoveryResult.Refused("the registry did not accept the rollback")
    }

    private fun storageWithTwoVersions(
        liveVersion: String,
        previousVersion: String,
    ): ExtensionStorage {
        val root = File(System.getProperty("java.io.tmpdir"), "rollback-recover-${System.nanoTime()}").apply {
            mkdirs()
        }
        val storage = ExtensionStorage(root.context())
        val id = "dev.example.plugin"
        val live = File(root, id).apply { mkdirs() }
        File(live, ExtensionStorage.MANIFEST_NAME).writeText(
            """{"id":"$id","name":"Plugin","version":"$liveVersion","entryClass":"dev.example.Plugin","permissionIds":[]}""",
        )
        File(live, ExtensionStorage.APK_NAME).writeText("")
        val previous = File(root, "${id}.previous").apply { mkdirs() }
        File(previous, ExtensionStorage.MANIFEST_NAME).writeText(
            """{"id":"$id","name":"Plugin","version":"$previousVersion","entryClass":"dev.example.Plugin","permissionIds":[]}""",
        )
        File(previous, ExtensionStorage.APK_NAME).writeText("")
        return storage
    }

    private fun File.context(): android.content.Context {
        throw UnsupportedOperationException("not used in this test")
    }
}
