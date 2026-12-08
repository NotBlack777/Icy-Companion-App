package dev.hub.app.install

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalInstallFilesTest {

    private fun problem(
        apkName: String? = "plugin-release-unsigned.apk",
        manifestName: String? = "manifest.json",
        apkBytes: Long = 2_000_000L,
        manifestBytes: Long = 900L,
    ) = LocalInstallFiles.problem(apkName, manifestName, apkBytes, manifestBytes)

    @Test
    fun `an apk and its manifest are accepted`() {
        assertNull(problem())
    }

    @Test
    fun `the apk extension is checked without caring about case`() {
        assertNull(problem(apkName = "PLUGIN.APK", manifestName = "MANIFEST.JSON"))
    }

    @Test
    fun `a file that is not an apk is refused`() {
        val message = problem(apkName = "plugin.zip")
        assertNotNull(message)
        assertTrue(message!!.contains(".apk"))
    }

    @Test
    fun `a file that is not a manifest is refused`() {
        val message = problem(manifestName = "manifest.txt")
        assertNotNull(message)
        assertTrue(message!!.contains("manifest.json"))
    }

    @Test
    fun `a picked file without a name is refused`() {
        assertNotNull(problem(apkName = null))
        assertNotNull(problem(apkName = "  "))
        assertNotNull(problem(manifestName = null))
    }

    @Test
    fun `an apk over the plugin limit is refused`() {
        val message = problem(apkBytes = LocalInstallFiles.MAX_APK_BYTES + 1)
        assertNotNull(message)
        assertTrue(message!!.contains("too large"))
    }

    @Test
    fun `a manifest over the text limit is refused`() {
        val message = problem(manifestBytes = LocalInstallFiles.MAX_MANIFEST_BYTES + 1)
        assertNotNull(message)
        assertTrue(message!!.contains("larger than Hub expects"))
    }

    @Test
    fun `an unknown size passes the size check`() {
        // A provider that does not report a length must not block the pick; the copy is bounded.
        assertNull(problem(apkBytes = -1L, manifestBytes = -1L))
    }

    @Test
    fun `local installs need developer mode`() {
        assertNotNull(LocalInstallFiles.developerModeProblem(developerMode = false))
        assertNull(LocalInstallFiles.developerModeProblem(developerMode = true))
    }
}
