package dev.hub.app.store

import java.util.Base64
import dev.hub.app.install.ExtensionSignature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreTrustTest {

    private fun key(seed: Int): String =
        Base64.getEncoder().encodeToString(ByteArray(32) { (it + seed).toByte() })

    @Test
    fun `the same key in another base64 spelling is not a mismatch`() {
        val pinned = key(1)
        val unpadded = pinned.trimEnd('=')
        assertFalse(keyDiffersFromPinned(unpadded, pinned))
    }

    @Test
    fun `a different key is a mismatch`() {
        assertTrue(keyDiffersFromPinned(key(2), key(9)))
    }

    @Test
    fun `nothing to compare is never a mismatch`() {
        assertFalse(keyDiffersFromPinned(null, key(1)))
        assertFalse(keyDiffersFromPinned(key(1), null))
        assertFalse(keyDiffersFromPinned("", ""))
    }

    @Test
    fun `an unsigned store entry is never a key mismatch`() {
        assertFalse(keyDiffersFromPinned(null, key(4)))
    }

    @Test
    fun `unsupported algorithms and unusable keys are unavailable`() {
        assertEquals(SignatureState.UNSIGNED, signatureState(false, null))
        assertEquals(SignatureState.UNAVAILABLE, signatureState(true, null))
        assertEquals(SignatureState.UNAVAILABLE, signatureState(true, ExtensionSignature.Envelope(algorithm = "unknown", publicKey = key(1))))
        assertEquals(SignatureState.UNAVAILABLE, signatureState(true, ExtensionSignature.Envelope(publicKey = "invalid")))
        assertEquals(SignatureState.UNAVAILABLE, signatureState(true, ExtensionSignature.Envelope(publicKey = key(1))))
        val signature = Base64.getEncoder().encodeToString(ByteArray(64))
        assertEquals(SignatureState.SIGNED, signatureState(true, ExtensionSignature.Envelope(publicKey = key(1), signature = signature)))
    }

    @Test
    fun `release dates are shown as the day only`() {
        assertEquals("2026-12-02", shortReleaseDate("2026-12-02T19:42:40Z"))
        assertEquals("", shortReleaseDate(null))
        assertEquals("", shortReleaseDate(""))
        assertEquals("", shortReleaseDate("not-a-date"))
    }
}
