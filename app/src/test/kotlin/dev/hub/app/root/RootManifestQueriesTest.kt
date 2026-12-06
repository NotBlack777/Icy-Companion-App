package dev.hub.app.root

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * On Android 11+ the package manager hides apps Hub does not ask about, so a missing `<queries>`
 * block made "Root status" say no manager was installed. This test keeps the manifest and
 * [KNOWN_ROOT_MANAGERS] in step, and checks that QUERY_ALL_PACKAGES is not used instead.
 */
class RootManifestQueriesTest {

    private fun manifest(): File? =
        listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml"))
            .firstOrNull { it.isFile }

    @Test
    fun `every known root manager is queried in the manifest`() {
        val file = manifest()
        // Gradle unit tests run in the module folder; skip rather than fail if it moved.
        assumeTrue(file != null)
        val text = file!!.readText()
        assertTrue("no <queries> block", text.contains("<queries>"))
        KNOWN_ROOT_MANAGERS.forEach { manager ->
            assertTrue(
                "missing <package android:name=\"${manager.packageName}\" />",
                text.contains("<package android:name=\"${manager.packageName}\" />"),
            )
        }
    }

    @Test
    fun `hub does not ask for every package`() {
        val file = manifest()
        assumeTrue(file != null)
        // The comment above the block names the permission, so check its real declaration.
        assertTrue(
            !file!!.readText().contains("android:name=\"android.permission.QUERY_ALL_PACKAGES\""),
        )
    }
}
