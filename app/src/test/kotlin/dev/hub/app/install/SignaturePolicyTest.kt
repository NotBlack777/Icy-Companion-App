package dev.hub.app.install

import dev.hub.app.data.ExtensionManifest
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlinx.serialization.json.Json
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.EdDSAPrivateKey
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveSpec
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable
import net.i2p.crypto.eddsa.spec.EdDSAPrivateKeySpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * Covers the trust-on-first-use policy: valid signatures, every way a release can fail to prove
 * its publisher, and the cases where Developer mode is and is not allowed to help.
 */
class SignaturePolicyTest {

    @get:Rule
    val temp = TemporaryFolder()

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
    }

    private val spec: EdDSANamedCurveSpec = EdDSANamedCurveTable.getByName(EdDSANamedCurveTable.ED_25519)

    private val manifest = ExtensionManifest(
        id = "compass",
        name = "Compass",
        version = "1.0.0",
        entryClass = "dev.hub.extensions.compass.CompassExtension",
    )

    private val manifestJson = json.encodeToString(ExtensionManifest.serializer(), manifest)

    // ------------------------------------------------------------------ happy paths

    @Test
    fun `first install of a signed release pins the publisher`() {
        val key = TestKey()
        val apk = apk()
        val result = evaluate(apk, key.signEnvelope(apk, manifestJson, manifest))

        val signed = result as TrustResult.Signed
        assertEquals(key.publicKeyBase64, signed.publisher.publicKey)
        assertEquals(key.fingerprint, signed.publisher.fingerprint)
        assertTrue("a key nobody has seen before is a new publisher", signed.publisher.newPublisher)
    }

    @Test
    fun `update signed by the pinned key is accepted`() {
        val key = TestKey()
        val apk = apk()
        val result = evaluate(
            apk = apk,
            envelope = key.signEnvelope(apk, manifestJson, manifest),
            pinnedPublicKey = key.publicKeyBase64,
        )

        val signed = result as TrustResult.Signed
        assertEquals(false, signed.publisher.newPublisher)
    }

    @Test
    fun `pinned key kept in another base64 spelling is still the same publisher`() {
        val key = TestKey()
        val apk = apk()
        val pinnedUnpadded = key.publicKeyBase64.trimEnd('=')

        val result = evaluate(
            apk = apk,
            envelope = key.signEnvelope(apk, manifestJson, manifest),
            pinnedPublicKey = pinnedUnpadded,
        )

        assertEquals(false, (result as TrustResult.Signed).publisher.newPublisher)
    }

    @Test
    fun `verified publisher key is returned canonically even when the file wraps it`() {
        val key = TestKey()
        val apk = apk()
        val envelope = key.signEnvelope(apk, manifestJson, manifest)
        val parsed = json.decodeFromString(ExtensionSignature.Envelope.serializer(), envelope)
        // Same key bytes, spelled with a line break and no padding: tolerated on the way in, but
        // what gets stored and compared must be the canonical form.
        val wrapped = parsed.copy(publicKey = parsed.publicKey.trimEnd('=').chunked(16).joinToString("\n"))

        val result = evaluate(
            apk = apk,
            envelope = json.encodeToString(ExtensionSignature.Envelope.serializer(), wrapped),
        )

        val signed = result as TrustResult.Signed
        assertEquals(key.publicKeyBase64, signed.publisher.publicKey)
        assertEquals(key.fingerprint, signed.publisher.fingerprint)
    }

    // ------------------------------------------------------------------ tampering

    @Test
    fun `tampered APK is refused`() {
        val key = TestKey()
        val apk = apk()
        val envelope = key.signEnvelope(apk, manifestJson, manifest)
        apk.writeBytes("different bytes".toByteArray()) // swapped after signing

        val refused = evaluate(apk, envelope, pinnedPublicKey = key.publicKeyBase64) as TrustResult.Refused
        assertTrue(refused.message, refused.message.contains("signature does not match"))
    }

    @Test
    fun `tampered manifest is refused`() {
        val key = TestKey()
        val apk = apk()
        val envelope = key.signEnvelope(apk, manifestJson, manifest)
        val edited = manifestJson.replace("\"Compass\"", "\"Compass (root)\"")

        val refused = evaluate(apk, envelope, manifestJson = edited, pinnedPublicKey = key.publicKeyBase64)
            as TrustResult.Refused
        assertTrue(refused.message, refused.message.contains("signature does not match"))
    }

    @Test
    fun `signature made for another version is refused`() {
        val key = TestKey()
        val apk = apk()
        val newer = manifest.copy(version = "2.0.0")
        val envelope = key.signEnvelope(apk, manifestJson, newer) // signed for 2.0.0

        val refused = evaluate(apk, envelope, pinnedPublicKey = key.publicKeyBase64) as TrustResult.Refused
        assertTrue(refused.message, refused.message.contains("signature does not match"))
    }

    // ------------------------------------------------------------------ publisher changes

    @Test
    fun `update signed by a different key is refused even when valid`() {
        val pinned = TestKey()
        val impostor = TestKey()
        val apk = apk()
        val envelope = impostor.signEnvelope(apk, manifestJson, manifest)

        val refused = evaluate(apk, envelope, pinnedPublicKey = pinned.publicKeyBase64) as TrustResult.Refused
        assertTrue(refused.message, refused.message.contains("different publisher key"))
        assertTrue("the message names the pinned fingerprint", refused.message.contains(pinned.fingerprint))
    }

    @Test
    fun `missing signature is refused for a first install`() {
        val apk = apk()
        val refused = evaluate(apk, envelope = null) as TrustResult.Refused
        assertTrue(refused.message, refused.message.contains("not signed"))

        val noEnvelope = evaluate(apk, envelope = ExtensionSignature.Envelope().let { json.encodeToString(ExtensionSignature.Envelope.serializer(), it) })
        assertTrue(noEnvelope is TrustResult.Refused)
    }

    @Test
    fun `missing signature is refused for an update over a pinned key`() {
        val key = TestKey()
        val apk = apk()
        val refused = evaluate(apk, envelope = null, pinnedPublicKey = key.publicKeyBase64) as TrustResult.Refused
        assertTrue(refused.message, refused.message.contains("cannot replace signed code"))
    }

    // ------------------------------------------------------------------ developer mode

    @Test
    fun `developer mode allows an unsigned first install`() {
        val result = evaluate(apk(), envelope = null, developerMode = true)
        assertEquals(TrustResult.UnsignedDeveloperMode, result)
    }

    @Test
    fun `developer mode never allows an unsigned update over a signed install`() {
        val key = TestKey()
        val refused = evaluate(
            apk = apk(),
            envelope = null,
            pinnedPublicKey = key.publicKeyBase64,
            developerMode = true,
        ) as TrustResult.Refused
        assertTrue(refused.message, refused.message.contains("cannot replace signed code"))
    }

    @Test
    fun `developer mode still rejects a bad signature`() {
        val key = TestKey()
        val apk = apk()
        val envelope = key.signEnvelope(apk, manifestJson, manifest)
        apk.writeBytes("tampered".toByteArray())

        val refused = evaluate(apk, envelope, developerMode = true) as TrustResult.Refused
        assertTrue(refused.message, refused.message.contains("signature does not match"))
    }

    // ------------------------------------------------------------------ author tooling

    /**
     * Fixture produced by `template-extension/scripts/sign-extension.sh` with OpenSSL 3, so this
     * proves Hub's verifier and the author tooling agree byte for byte. If the payload format ever
     * changes, this test must change with both implementations.
     */
    @Test
    fun `openSSL signed release verifies`() {
        val apk = apk("hub-test-apk-bytes")
        // Exactly the bytes the script hashed, including the file's trailing newline.
        val onDiskManifest =
            "{\"id\":\"template\",\"name\":\"Template Extension\",\"version\":\"1.0.0\"," +
                "\"entryClass\":\"dev.hub.template.TemplateExtension\"}\n"
        val envelope = """
            {
              "algorithm": "Ed25519",
              "publicKey": "p+BYPqEDZVhi1y+L2mV7FjwZee13hxOdCXu5EsvnlGM=",
              "signature": "/Z1UyVpCBYkqe3eMRPu/QpLkwhjJ63TZPbdE6ixFkgdYXvzGQNiZjeZAPvDozxxGDehco2FXJ+bQfTuXB6BRDQ=="
            }
        """.trimIndent()
        val templateManifest = ExtensionManifest(
            id = "template",
            name = "Template Extension",
            version = "1.0.0",
            entryClass = "dev.hub.template.TemplateExtension",
        )

        val result = SignaturePolicy.evaluate(
            apk = apk,
            manifestJson = onDiskManifest,
            manifest = templateManifest,
            envelopeText = envelope,
            pinnedPublicKey = null,
            developerMode = false,
            json = json,
        )

        val signed = result as TrustResult.Signed
        assertEquals("3507 D222 AE73 8199 C9B2 5BE0 81A8 ADCE C207 B530 7001 1EF4 7B7E 4FCB 376C E14F", signed.publisher.fingerprint)
    }

    // ------------------------------------------------------------------ helpers

    private fun evaluate(
        apk: File,
        envelope: String?,
        manifestJson: String = this.manifestJson,
        pinnedPublicKey: String? = null,
        developerMode: Boolean = false,
    ): TrustResult = SignaturePolicy.evaluate(
        apk = apk,
        manifestJson = manifestJson,
        manifest = manifest,
        envelopeText = envelope,
        pinnedPublicKey = pinnedPublicKey,
        developerMode = developerMode,
        json = json,
    )

    private fun apk(contents: String = "apk-bytes-${System.nanoTime()}"): File =
        temp.newFile("plugin.apk").apply { writeBytes(contents.toByteArray()) }

    private inner class TestKey {
        private val seed = ByteArray(32).also { SecureRandom().nextBytes(it) }
        private val privateKey = EdDSAPrivateKey(EdDSAPrivateKeySpec(seed, spec))
        val publicKeyBase64: String = Base64.getEncoder().encodeToString(privateKey.abyte)

        val fingerprint: String
            get() = MessageDigest.getInstance("SHA-256")
                .digest(privateKey.abyte)
                .joinToString("") { "%02X".format(it) }
                .chunked(4)
                .joinToString(" ")

        fun signEnvelope(apk: File, manifestJson: String, manifest: ExtensionManifest): String {
            val message = ExtensionSignature.payload(
                apkSha256 = ExtensionSignature.sha256Hex(apk),
                manifestSha256 = ExtensionSignature.sha256Hex(manifestJson.toByteArray()),
                id = manifest.id,
                version = manifest.version,
            )
            val engine = EdDSAEngine(MessageDigest.getInstance(spec.hashAlgorithm))
            engine.initSign(privateKey)
            engine.update(message)
            val signature = engine.sign()
            return json.encodeToString(
                ExtensionSignature.Envelope.serializer(),
                ExtensionSignature.Envelope(
                    publicKey = publicKeyBase64,
                    signature = Base64.getEncoder().encodeToString(signature),
                ),
            )
        }
    }
}
