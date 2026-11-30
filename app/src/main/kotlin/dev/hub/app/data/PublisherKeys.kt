package dev.hub.app.data

import java.util.Base64

/**
 * The one place that decides whether two stored publisher keys are the same key.
 *
 * Base64 has several valid spellings of the same 32 bytes (padding, whitespace, URL-safe alphabet),
 * so pins are stored and compared in canonical form. Anything that compares a pinned key must go
 * through here, otherwise a cosmetically different file would look like a different publisher.
 */
object PublisherKeys {

    const val KEY_BYTES = 32

    /** The 32 raw key bytes, or null when [value] is not a base64 Ed25519 key. */
    fun decode(value: String): ByteArray? = try {
        val text = value.filterNot { it.isWhitespace() }.replace('-', '+').replace('_', '/')
        val padded = when (text.length % 4) {
            2 -> "$text=="
            3 -> "$text="
            else -> text
        }
        Base64.getDecoder().decode(padded).takeIf { it.size == KEY_BYTES }
    } catch (_: IllegalArgumentException) {
        null
    }

    /** Canonical standard base64 for the key, or null when [value] is not a 32-byte key. */
    fun canonicalize(value: String): String? =
        decode(value)?.let { Base64.getEncoder().encodeToString(it) }

    /** True when both strings encode the same key. Anything unreadable compares as different. */
    fun same(a: String, b: String): Boolean {
        val left = canonicalize(a) ?: return false
        val right = canonicalize(b) ?: return false
        return left == right
    }

    /**
     * Whether a registry record may be replaced during a commit, given the key that was pinned when
     * the install was prepared.
     *
     * [expectedPinnedKey] blank means "this was a first install, the id must still be absent". A
     * record whose key is missing counts as a mismatch: it is an unsigned install, and an unsigned
     * build must never be replaced by attended or unattended code.
     */
    fun pinMatches(current: InstalledExtension?, expectedPinnedKey: String?): Boolean {
        val expected = expectedPinnedKey?.takeIf { it.isNotBlank() } ?: return current == null
        val actual = current?.publisherKey ?: return false
        return same(actual, expected)
    }
}
