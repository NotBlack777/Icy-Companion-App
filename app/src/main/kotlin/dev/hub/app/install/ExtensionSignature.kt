package dev.hub.app.install

import dev.hub.app.data.PublisherKeys
import java.io.File
import java.security.MessageDigest
import java.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.EdDSAPublicKey
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable
import net.i2p.crypto.eddsa.spec.EdDSAPublicKeySpec

/**
 * The detached signature file an extension release ships next to its APK: `extension.sig`.
 *
 * It signs one canonical string, so the signature covers both files that end up on disk and the
 * identity they are installed under. Signing only the APK would let a release swap the manifest
 * (permissions, entry class) while keeping a valid signature.
 *
 * ```
 * hub-extension-signature-v1\n
 * <lowercase hex SHA-256 of the .apk file>\n
 * <lowercase hex SHA-256 of the manifest.json bytes>\n
 * <manifest id>\n
 * <manifest version>
 * ```
 *
 * `extension.sig` is JSON so authors can inspect it:
 *
 * ```json
 * { "algorithm": "Ed25519", "publicKey": "<base64 32-byte raw key>",
 *   "signature": "<base64 64-byte signature>" }
 * ```
 *
 * Verification uses `net.i2p.crypto:eddsa` rather than `java.security.Signature("Ed25519")`
 * because the latter only exists on API 33+, and Hub supports API 26.
 */
object ExtensionSignature {

    const val ALGORITHM = "Ed25519"
    const val FILE_NAME = "extension.sig"

    /** Prefixed to the signed message so a signature can never be reused for another purpose. */
    const val PAYLOAD_PREFIX = "hub-extension-signature-v1"

    private const val SIGNATURE_BYTES = 64
    private const val CURVE = EdDSANamedCurveTable.ED_25519

    @Serializable
    data class Envelope(
        val algorithm: String = ALGORITHM,
        val publicKey: String = "",
        val signature: String = "",
    )

    sealed interface Verification {
        /**
         * The bytes were signed by [publicKey], which is the canonical standard base64 of the
         * verified 32 bytes (not the spelling that happened to be in the file), so two equal keys
         * always compare equal and the fingerprint is derived from exactly those bytes.
         */
        data class Valid(val publicKey: String, val fingerprint: String) : Verification

        /** Missing, malformed or cryptographically wrong: never install this. */
        data class Invalid(val reason: String) : Verification
    }

    /** The message an `extension.sig` signs. Both Hub and the author tooling use this exact form. */
    fun payload(apkSha256: String, manifestSha256: String, id: String, version: String): ByteArray =
        buildString {
            append(PAYLOAD_PREFIX).append('\n')
            append(apkSha256).append('\n')
            append(manifestSha256).append('\n')
            append(id).append('\n')
            append(version)
        }.toByteArray(Charsets.UTF_8)

    /**
     * Verifies the signature over the *staged file on disk*, not over the bytes as they came off
     * the network, so nothing can change between validation and the copy into the install dir.
     */
    fun verify(
        apk: File,
        manifestJson: String,
        id: String,
        version: String,
        envelopeText: String?,
        json: Json,
    ): Verification {
        if (envelopeText.isNullOrBlank()) {
            return Verification.Invalid("the release has no ${FILE_NAME}")
        }
        val envelope = try {
            json.decodeFromString(Envelope.serializer(), envelopeText)
        } catch (_: Exception) {
            return Verification.Invalid("$FILE_NAME is not readable JSON")
        }
        if (!envelope.algorithm.equals(ALGORITHM, ignoreCase = true)) {
            return Verification.Invalid("$FILE_NAME uses unsupported algorithm \"${envelope.algorithm}\"")
        }
        val publicKey = PublisherKeys.decode(envelope.publicKey)
            ?: return Verification.Invalid("$FILE_NAME has a malformed public key")
        val signature = decode(envelope.signature)
            ?: return Verification.Invalid("$FILE_NAME has a malformed signature")
        if (signature.size != SIGNATURE_BYTES) {
            return Verification.Invalid("$FILE_NAME has a signature of ${signature.size} bytes, expected $SIGNATURE_BYTES")
        }

        val message = try {
            payload(
                apkSha256 = sha256Hex(apk),
                manifestSha256 = sha256Hex(manifestJson.toByteArray(Charsets.UTF_8)),
                id = id,
                version = version,
            )
        } catch (e: Exception) {
            return Verification.Invalid("Hub could not hash the downloaded files: ${e.message ?: "unknown error"}")
        }

        val valid = try {
            val spec = EdDSANamedCurveTable.getByName(CURVE)
            val engine = EdDSAEngine(MessageDigest.getInstance(spec.hashAlgorithm))
            engine.initVerify(EdDSAPublicKey(EdDSAPublicKeySpec(publicKey, spec)))
            engine.update(message)
            engine.verify(signature)
        } catch (_: Exception) {
            false
        }
        return if (valid) {
            Verification.Valid(
                publicKey = Base64.getEncoder().encodeToString(publicKey),
                fingerprint = fingerprint(publicKey),
            )
        } else {
            Verification.Invalid(
                "the signature does not match this APK and manifest (wrong key, edited file, or a " +
                    "signature made for a different version)",
            )
        }
    }

    fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHex()
    }

    /** SHA-256 of the raw key, grouped for reading aloud: `3A5F 91C2 …`. */
    fun fingerprint(publicKey: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(publicKey).toUpperHex().chunked(4).joinToString(" ")

    /** Fingerprint of a stored base64 key, or null when the stored value is corrupt. */
    fun fingerprintOfBase64(publicKeyBase64: String): String? =
        PublisherKeys.decode(publicKeyBase64)?.let { fingerprint(it) }

    internal fun hasUsableSignature(value: String): Boolean = decode(value)?.size == SIGNATURE_BYTES

    private fun decode(value: String): ByteArray? = try {
        // Tolerant on the way in (whitespace, missing padding, URL-safe alphabet), canonical on the
        // way out, so a signature file from any reasonable tooling verifies.
        val text = value.filterNot { it.isWhitespace() }.replace('-', '+').replace('_', '/')
        val padded = when (text.length % 4) {
            2 -> "$text=="
            3 -> "$text="
            else -> text
        }
        Base64.getDecoder().decode(padded)
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun ByteArray.toUpperHex(): String = joinToString("") { "%02X".format(it) }
}
