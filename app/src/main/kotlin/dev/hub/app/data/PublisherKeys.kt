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
     * Whether a registry record may be replaced during a commit, given what the preview saw.
     *
     * [expectedRecordPresent] false means the preview was a first install, so the id must still be
     * absent. True means it updated an existing record: a blank [expectedPinnedKey] requires that
     * record to still be unpinned, otherwise it must still carry the same key. A record that
     * disappeared, or changed its pin, is never replaced.
     */
    fun pinMatches(
        current: InstalledExtension?,
        expectedPinnedKey: String?,
        expectedRecordPresent: Boolean,
    ): Boolean {
        if (!expectedRecordPresent) return current == null
        val record = current ?: return false
        val expected = expectedPinnedKey?.takeIf { it.isNotBlank() }
            ?: return record.publisherKey.isNullOrBlank()
        val actual = record.publisherKey ?: return false
        return same(actual, expected)
    }
}
