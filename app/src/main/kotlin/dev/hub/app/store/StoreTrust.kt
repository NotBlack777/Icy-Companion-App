package dev.hub.app.store

import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.PublisherKeys
import dev.hub.app.github.GitHubClient
import dev.hub.app.github.HubException
import dev.hub.app.github.RepoRef
import dev.hub.app.install.ExtensionSignature
import dev.hub.sdk.HubSdk
import kotlinx.serialization.json.Json

/**
 * What a Store card can say about a release before anything is installed: whether it ships a
 * signature, the key it declares, what it asks for, and when it was published.
 *
 * The fingerprint comes from `extension.sig` itself. Hub cannot re-verify it here without
 * downloading the whole APK for every card, so the card says "Signed" and the full check happens
 * at install time, where a wrong signature is refused.
 */
data class StoreTrust(
    val signed: Boolean = false,
    val publicKey: String? = null,
    val fingerprint: String? = null,
    val permissions: List<String> = emptyList(),
    val publishedAt: String? = null,
    val error: String? = null,
)

/** Loads the release facts the Store cards show, one repository at a time. */
class StoreTrustLoader(
    private val github: GitHubClient,
    private val json: Json,
) {

    suspend fun load(repoSlug: String): StoreTrust {
        val repo = RepoRef.parse(repoSlug.trim()) ?: return StoreTrust(error = "Invalid repository")
        return try {
            val release = github.latestRelease(repo)
            val manifestAsset = release.assetNamed(HubSdk.MANIFEST_ASSET)
                ?: return StoreTrust(
                    publishedAt = release.publishedAt,
                    error = "No manifest.json in the latest release",
                )
            val manifest = try {
                json.decodeFromString(ExtensionManifest.serializer(), github.fetchText(manifestAsset.downloadUrl))
            } catch (_: Exception) {
                return StoreTrust(publishedAt = release.publishedAt, error = "Unreadable manifest.json")
            }
            val signatureText = release.assetNamed(HubSdk.SIGNATURE_ASSET)
                ?.let { runCatching { github.fetchText(it.downloadUrl) }.getOrNull() }
            val envelope = signatureText?.let {
                runCatching { json.decodeFromString(ExtensionSignature.Envelope.serializer(), it) }.getOrNull()
            }
            val declaredKey = envelope
                ?.takeIf { it.algorithm.equals(ExtensionSignature.ALGORITHM, ignoreCase = true) }
                ?.publicKey
            val key = declaredKey?.let { PublisherKeys.decode(it) }
            StoreTrust(
                signed = key != null,
                publicKey = declaredKey?.let { PublisherKeys.canonicalize(it) },
                fingerprint = key?.let { ExtensionSignature.fingerprint(it) },
                permissions = manifest.permissionIds,
                publishedAt = release.publishedAt,
            )
        } catch (e: HubException) {
            StoreTrust(error = e.message)
        } catch (e: Exception) {
            StoreTrust(error = "Could not read the release: ${e.message ?: e::class.java.simpleName}")
        }
    }
}

/**
 * True when the Store release declares a key and the installed extension is pinned to a different
 * one. A mismatch is not an error in the Store entry, but installing it would be refused, so the
 * card warns instead of letting the tap fail.
 */
internal fun keyDiffersFromPinned(trustedKey: String?, pinnedKey: String?): Boolean {
    val trusted = trustedKey?.takeIf { it.isNotBlank() } ?: return false
    val pinned = pinnedKey?.takeIf { it.isNotBlank() } ?: return false
    return !PublisherKeys.same(pinned, trusted)
}

/** `2026-12-02T19:42:40Z` as `2026-12-02`; unreadable input becomes blank. */
internal fun shortReleaseDate(publishedAt: String?): String {
    val day = publishedAt?.trim()?.take(10) ?: return ""
    return if (RELEASE_DAY.matches(day)) day else ""
}

private val RELEASE_DAY = Regex("\\d{4}-\\d{2}-\\d{2}")
