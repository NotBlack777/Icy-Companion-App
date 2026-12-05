package dev.hub.app.github

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val name: String = "",
    val body: String = "",
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    /** ISO-8601 publish time, used by the Store cards; blank when GitHub omits it. */
    @SerialName("published_at") val publishedAt: String = "",
    val assets: List<GitHubAsset> = emptyList(),
) {
    fun assetNamed(fileName: String): GitHubAsset? =
        assets.firstOrNull { it.name.equals(fileName, ignoreCase = true) }

    fun assetEndingWith(suffix: String): GitHubAsset? =
        assets.firstOrNull { it.name.endsWith(suffix, ignoreCase = true) }
}

@Serializable
data class GitHubAsset(
    val name: String = "",
    val size: Long = 0,
    @SerialName("browser_download_url") val downloadUrl: String = "",
    /**
     * `sha256:<hex>` GitHub computes for the uploaded bytes. Blank on older releases and for
     * repositories that predate it, which is why callers treat it as optional.
     */
    val digest: String = "",
)
