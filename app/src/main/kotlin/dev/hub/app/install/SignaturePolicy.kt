package dev.hub.app.install

import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.PublisherKeys
import java.io.File
import kotlinx.serialization.json.Json

/** The publisher key a pending install is signed with, as shown on the preview screen. */
data class VerifiedPublisher(
    val publicKey: String,
    val fingerprint: String,
    /** True when nothing was pinned for this extension yet: the user is approving it now. */
    val newPublisher: Boolean,
)

/** The outcome of checking a release's signature, before anything is written to the install dir. */
sealed interface TrustResult {
    data class Signed(val publisher: VerifiedPublisher) : TrustResult

    /** No signature, allowed only because Developer mode is on and no key is pinned yet. */
    data object UnsignedDeveloperMode : TrustResult

    /** Never install this. [message] is written for the user. */
    data class Refused(val message: String) : TrustResult
}

/**
 * Trust-on-first-use policy for extension releases.
 *
 * - A first install may introduce a key; the preview screen shows its fingerprint and the user's
 *   approval pins it.
 * - Every later install of the same id must be signed by that exact key. A different key, a bad
 *   signature or a missing `extension.sig` is refused.
 * - Developer mode permits the *first* install of an unsigned local build. It never permits an
 *   unsigned update over a signed install, so turning it on cannot bypass a pin.
 */
object SignaturePolicy {

    fun evaluate(
        apk: File,
        manifestJson: String,
        manifest: ExtensionManifest,
        envelopeText: String?,
        pinnedPublicKey: String?,
        developerMode: Boolean,
        json: Json,
    ): TrustResult {
        if (envelopeText.isNullOrBlank()) {
            return unsigned(manifest, pinnedPublicKey, developerMode)
        }

        val verification = ExtensionSignature.verify(
            apk = apk,
            manifestJson = manifestJson,
            id = manifest.id,
            version = manifest.version,
            envelopeText = envelopeText,
            json = json,
        )

        return when (verification) {
            is ExtensionSignature.Verification.Invalid -> TrustResult.Refused(
                "${manifest.name} ${manifest.version} failed its signature check: ${verification.reason}.\n\n" +
                    "Hub refused to install or update it. Ask the publisher for a correctly signed release.",
            )

            is ExtensionSignature.Verification.Valid -> when {
                pinnedPublicKey.isNullOrBlank() -> TrustResult.Signed(
                    VerifiedPublisher(
                        publicKey = verification.publicKey,
                        fingerprint = verification.fingerprint,
                        newPublisher = true,
                    ),
                )

                // Compare canonical forms: a pin written by an older flow may differ only in
                // base64 spelling from the key the signature verified with.
                PublisherKeys.same(pinnedPublicKey, verification.publicKey) -> TrustResult.Signed(
                    VerifiedPublisher(
                        publicKey = verification.publicKey,
                        fingerprint = verification.fingerprint,
                        newPublisher = false,
                    ),
                )

                else -> {
                    val pinned = ExtensionSignature.fingerprintOfBase64(pinnedPublicKey) ?: pinnedPublicKey
                    TrustResult.Refused(
                        "${manifest.name} is signed by a different publisher key than the installed version.\n\n" +
                            "Pinned key: ${pinned}\nThis release: ${verification.fingerprint}\n\n" +
                            "Hub will not replace signed code with another key's code. If the publisher " +
                            "really changed keys, uninstall the extension and install this release again, " +
                            "which goes through the first-install approval.",
                    )
                }
            }
        }
    }

    private fun unsigned(
        manifest: ExtensionManifest,
        pinnedPublicKey: String?,
        developerMode: Boolean,
    ): TrustResult {
        if (!pinnedPublicKey.isNullOrBlank()) {
            val pinned = ExtensionSignature.fingerprintOfBase64(pinnedPublicKey) ?: pinnedPublicKey
            return TrustResult.Refused(
                "${manifest.name} ${manifest.version} is not signed, but the installed version was " +
                    "(publisher key ${pinned}).\n\n" +
                    "Hub refused the update: an unsigned release cannot replace signed code.",
            )
        }
        if (developerMode) return TrustResult.UnsignedDeveloperMode

        return TrustResult.Refused(
            "${manifest.name} ${manifest.version} is not signed. Every release must include " +
                "${ExtensionSignature.FILE_NAME} next to the .apk.\n\n" +
                "If you are the publisher, sign the release (see the extension template's README). " +
                "If you are testing a local build, Settings → Developer mode allows unsigned installs.",
        )
    }
}
