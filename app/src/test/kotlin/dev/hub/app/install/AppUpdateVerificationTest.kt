package dev.hub.app.install

import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Hub offers an update for install only when it can prove what the file is. These tests pin the
 * three independent checks (digest, package/version, signer) plus the plain-language notes, since
 * a mistake in any of them is the difference between a working update and an uninstallable APK.
 */
class AppUpdateVerificationTest {

    private val digest = "sha256:" + "a".repeat(64)

    @Test
    fun `a github digest is reduced to lowercase hex`() {
        assertEquals("a".repeat(64), parseSha256Digest("sha256:" + "A".repeat(64)))
        assertEquals("b".repeat(64), parseSha256Digest("  " + "b".repeat(64) + "  "))
    }

    @Test
    fun `unusable digests are ignored instead of trusted`() {
        assertNull(parseSha256Digest(null))
        assertNull(parseSha256Digest(""))
        assertNull(parseSha256Digest("sha256:"))
        assertNull(parseSha256Digest("sha512:" + "a".repeat(64)))
        assertNull(parseSha256Digest("sha256:abc"))
        assertNull(parseSha256Digest("sha256:" + "z".repeat(64)))
    }

    @Test
    fun `a matching digest passes`() {
        assertTrue(digestAcceptable(digest, "a".repeat(64)))
    }

    @Test
    fun `a different digest is refused`() {
        assertFalse(digestAcceptable(digest, "b".repeat(64)))
    }

    @Test
    fun `a release without a digest cannot be checked and is not refused for it`() {
        assertTrue(digestAcceptable(null, "b".repeat(64)))
        assertTrue(digestAcceptable("", "b".repeat(64)))
    }

    @Test
    fun `a file hub cannot hash is refused when a digest exists`() {
        assertFalse(digestAcceptable(digest, null))
        assertFalse(digestAcceptable(digest, "not-a-digest"))
    }

    @Test
    fun `the same signer passes`() {
        assertTrue(signerMatches(listOf("ab12"), listOf("ab12")))
        assertTrue(signerMatches(listOf("AB12"), listOf("ab12")))
    }

    @Test
    fun `a different signer is refused`() {
        assertFalse(signerMatches(listOf("ab12"), listOf("cd34")))
        // One unknown signer is enough to refuse, even next to a known one.
        assertFalse(signerMatches(listOf("ab12"), listOf("ab12", "cd34")))
    }

    @Test
    fun `an unsigned file is never a match`() {
        assertFalse(signerMatches(listOf("ab12"), emptyList()))
        assertFalse(signerMatches(emptyList(), listOf("ab12")))
    }

    @Test
    fun `an unreadable apk is refused`() {
        assertTrue(apkRejectionReason(null, "dev.hub.app", 10100) != null)
    }

    @Test
    fun `an apk for another package is refused`() {
        val facts = facts(packageName = "com.example.other")
        assertTrue(apkRejectionReason(facts, "dev.hub.app", 10100) != null)
    }

    @Test
    fun `an unsigned apk is refused`() {
        val facts = facts(signers = emptyList())
        val reason = apkRejectionReason(facts, "dev.hub.app", 10100)
        assertTrue(reason != null && reason.contains("not signed"))
    }

    @Test
    fun `an older or equal version is refused`() {
        assertTrue(apkRejectionReason(facts(versionCode = 10100), "dev.hub.app", 10100) != null)
        assertTrue(apkRejectionReason(facts(versionCode = 9000), "dev.hub.app", 10100) != null)
    }

    @Test
    fun `a newer signed apk of this package is accepted`() {
        assertNull(apkRejectionReason(facts(versionCode = 10200), "dev.hub.app", 10100))
    }

    @Test
    fun `markdown markers do not leak into the notes card`() {
        val raw = """
            ### What's new

            - Install `app-release.apk` on Android 8 or newer.
            - **Faster** startup.
            - [Release page](https://example.com)
        """.trimIndent()
        val notes = cleanReleaseNotes(raw)
        assertFalse(notes.contains("`"))
        assertFalse(notes.contains("**"))
        assertFalse(notes.contains("###"))
        assertFalse(notes.contains("]("))
        assertTrue(notes.contains("app-release.apk"))
        assertTrue(notes.contains("Faster"))
    }

    @Test
    fun `task list boxes and extra blank lines are cleaned`() {
        val notes = cleanReleaseNotes("- [x] Done\n- [ ] Pending\n\n\n\nEnd")
        assertFalse(notes.contains("[x]"))
        assertFalse(notes.contains("[ ]"))
        assertFalse(notes.contains("\n\n\n"))
        assertTrue(notes.contains("Done"))
    }

    @Test
    fun `very long notes are shortened at a word boundary`() {
        val notes = cleanReleaseNotes("word ".repeat(600), maxChars = 100)
        assertTrue(notes.length <= 101)
        assertTrue(notes.endsWith("…"))
    }

    @Test
    fun `blank notes stay blank`() {
        assertEquals("", cleanReleaseNotes("   "))
    }

    @Test
    fun `download errors are explained in plain words`() {
        assertTrue(downloadFailureMessage(UnknownHostException()).contains("internet"))
        assertTrue(downloadFailureMessage(java.io.IOException("write failed: ENOSPC")).contains("storage"))
        assertTrue(downloadFailureMessage(java.io.IOException("unexpected end of stream")).contains("Download failed"))
    }

    @Test
    fun `downloadFailureMessage inspects the wrapped cause for ENOSPC`() {
        // A wrapped IOException with ENOSPC in the cause message should still be recognized.
        val wrapped = RuntimeException("download failed", java.io.IOException("No space left on device"))
        assertTrue(downloadFailureMessage(wrapped).contains("storage"))
    }

    @Test
    fun `downloadFailureMessage inspects the wrapped cause for network errors`() {
        val wrapped = RuntimeException("http error", UnknownHostException("example.com"))
        assertTrue(downloadFailureMessage(wrapped).contains("internet"))
    }

    @Test
    fun `hub download errors name the wrapped cause`() {
        // A network library wraps a full cache in its own exception; the storage advice must
        // reach the user instead of the wrapper's wording.
        val wrapped = RuntimeException("Download failed", java.io.IOException("write failed: ENOSPC"))
        assertTrue(hubDownloadFailureMessage(wrapped).contains("storage"))
    }

    @Test
    fun `a specific hub message is kept when nothing is wrapped`() {
        // Hub's own HTTP and verification messages carry no cause, so they are not replaced by
        // the generic connection advice.
        assertEquals(
            "That release has no .apk file attached.",
            hubDownloadFailureMessage(RuntimeException("That release has no .apk file attached.")),
        )
    }

    @Test
    fun `the update card names only the checks that ran`() {
        val all = apkChecksSummary(hasDigest = true, hasSize = true)
        assertTrue(all.contains("SHA-256"))
        assertTrue(all.contains("size"))
        // A release without a digest was never compared against one, so the card must not say it
        // was.
        assertFalse(apkChecksSummary(hasDigest = false, hasSize = true).contains("SHA-256"))
        assertTrue(apkChecksSummary(hasDigest = false, hasSize = true).contains("size"))
        assertFalse(apkChecksSummary(hasDigest = true, hasSize = false).contains("size"))
        assertEquals(
            "Hub's own signing key",
            apkChecksSummary(hasDigest = false, hasSize = false),
        )
    }

    private fun facts(
        packageName: String = "dev.hub.app",
        versionCode: Long = 10200,
        signers: List<String> = listOf("ab12"),
    ) = ApkFacts(
        packageName = packageName,
        versionCode = versionCode,
        versionName = "1.2.0",
        signers = signers,
    )
}
