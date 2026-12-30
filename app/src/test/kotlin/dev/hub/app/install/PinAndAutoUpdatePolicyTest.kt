package dev.hub.app.install

import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.PublisherKeys
import java.util.Base64
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for two review findings:
 *
 * - unattended updates may only apply code signed by the key already pinned (`canInstallUnattended`);
 * - a commit may only replace the record it re-checked, and only while that pin still matches
 *   (`PublisherKeys.pinMatches`, used inside the registry's atomic compare-and-set).
 */
class PinAndAutoUpdatePolicyTest {

    // ---------------------------------------------------------------- unattended updates

    @Test
    fun `publisher already pinned allows unattended update`() {
        assertTrue(canInstallUnattended(publisher(newPublisher = false)))
    }

    @Test
    fun `first-time publisher key needs review`() {
        assertFalse(canInstallUnattended(publisher(newPublisher = true)))
    }

    @Test
    fun `unsigned release needs review`() {
        assertFalse(canInstallUnattended(null))
    }

    // ---------------------------------------------------------------- permission review rule

    @Test
    fun `an unchanged manifest needs no review even after the user revoked a permission`() {
        val approved = listOf("A", "B").filter { it != "B" } // B revoked
        val oldRequested = listOf("A", "B")
        assertFalse(updateNeedsReview(oldRequested, listOf("A", "B")))
        // The unattended commit still keeps only the approved permissions, so B stays revoked.
        assertTrue(unattendedGrantedPermissions(approved, oldRequested) == listOf("A"))
    }

    @Test
    fun `a permission the old manifest did not request needs review`() {
        assertFalse(updateNeedsReview(listOf("A"), listOf("A")))
        assertTrue(updateNeedsReview(listOf("A"), listOf("A", "B")))
    }

    @Test
    fun `an unreadable old manifest needs review`() {
        assertTrue(updateNeedsReview(null, listOf("A")))
    }

    @Test
    fun `permission ids are compared without case or spaces`() {
        assertFalse(updateNeedsReview(listOf(" Sensors "), listOf("sensors")))
    }

    @Test
    fun `two revokes then an unchanged manifest keeps only survivors`() {
        val approved = listOf("A", "B", "C").filter { it != "B" && it != "C" }
        val requested = listOf("A", "B", "C")
        assertFalse(updateNeedsReview(requested, requested))
        assertTrue(unattendedGrantedPermissions(approved, requested) == listOf("A"))
    }

    // ---------------------------------------------------------------- commit-time pin check

    @Test
    fun `first install is only allowed while the id is still absent`() {
        assertTrue(PublisherKeys.pinMatches(current = null, expectedPinnedKey = null, expectedRecordPresent = false))
        assertFalse(PublisherKeys.pinMatches(record(key = null), null, expectedRecordPresent = false))
        assertFalse(PublisherKeys.pinMatches(record(KEY_A), null, expectedRecordPresent = false))
    }

    @Test
    fun `an existing unpinned record may be updated and pinned by that update`() {
        assertTrue(PublisherKeys.pinMatches(record(key = null), null, expectedRecordPresent = true))
        assertFalse("record disappeared during install", PublisherKeys.pinMatches(null, null, true))
        assertFalse("signed record is not an unpinned update", PublisherKeys.pinMatches(record(KEY_A), null, true))
    }

    @Test
    fun `update is allowed when the record still has the same pinned key`() {
        assertTrue(PublisherKeys.pinMatches(record(KEY_A), KEY_A, expectedRecordPresent = true))
        assertTrue(
            "different base64 spelling of one key",
            PublisherKeys.pinMatches(record(KEY_A), UNPADDED_A, expectedRecordPresent = true),
        )
    }

    @Test
    fun `update is refused when the key changed or the pin is gone`() {
        assertFalse(PublisherKeys.pinMatches(record(KEY_A), KEY_B, expectedRecordPresent = true))
        assertFalse("record disappeared during install", PublisherKeys.pinMatches(null, KEY_A, true))
        assertFalse(
            "unsigned record under a pinned expectation",
            PublisherKeys.pinMatches(record(key = null), KEY_A, expectedRecordPresent = true),
        )
        assertFalse("corrupt pinned value", PublisherKeys.pinMatches(record(KEY_A), "not-base64!!", true))
    }

    // ---------------------------------------------------------------- canonical keys

    @Test
    fun `pin stored in another spelling still compares equal to the verified key`() {
        assertTrue(PublisherKeys.same(KEY_A, UNPADDED_A))
        assertTrue("url-safe alphabet", PublisherKeys.same(KEY_A, URL_SAFE_A))
        assertTrue("whitespace from a wrapped file", PublisherKeys.same(KEY_A, KEY_A.chunked(16).joinToString("\n")))
        assertFalse(PublisherKeys.same(KEY_A, KEY_B))
        assertFalse(PublisherKeys.same(KEY_A, ""))
    }

    // ---------------------------------------------------------------- helpers

    private fun publisher(newPublisher: Boolean) =
        VerifiedPublisher(publicKey = KEY_A, fingerprint = "fingerprint", newPublisher = newPublisher)

    private fun record(key: String?) = InstalledExtension(
        id = "compass",
        name = "Compass",
        version = "1.0.0",
        entryClass = "dev.hub.extensions.compass.CompassExtension",
        icon = "🧭",
        permissions = emptyList(),
        author = "",
        description = "",
        publisherKey = key,
    )

    private companion object {
        // Fixed 32-byte keys; KEY_A's standard base64 contains both '+' and '/', so the url-safe
        // and padding variants below really exercise the tolerant decoder.
        val KEY_A: String = base64Key(isB = false)
        val KEY_B: String = base64Key(isB = true)
        val UNPADDED_A: String = KEY_A.trimEnd('=')
        val URL_SAFE_A: String = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(Base64.getDecoder().decode(KEY_A))

        fun base64Key(isB: Boolean): String {
            val bytes = ByteArray(32) { (0xFB + it + if (isB) 1 else 0).toByte() }
            return Base64.getEncoder().encodeToString(bytes)
        }
    }
}
