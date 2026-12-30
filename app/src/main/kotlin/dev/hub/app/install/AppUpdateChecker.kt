package dev.hub.app.install

import dev.hub.app.data.compareVersions
import dev.hub.app.github.GitHubClient
import dev.hub.app.github.GitHubRelease
import dev.hub.app.github.HubException
import dev.hub.app.github.RepoRef

/** A newer Hub release found on GitHub. */
data class AppUpdate(
    val version: String,
    val releaseUrl: String,
    val notes: String,
    /** Direct download URL of the release's .apk asset, null when the release has none. */
    val apkUrl: String? = null,
    val apkBytes: Long = 0L,
    /** GitHub's `sha256:` digest of the asset, null when the release does not publish one. */
    val apkDigest: String? = null,
    /** True when the release is a GitHub pre-release (beta or debug build). */
    val beta: Boolean = false,
)

/**
 * What the Updater page shows. Kept as one object so the startup check and a manual check fill the
 * same screen state instead of each owning a separate spinner and error.
 */
data class AppUpdateState(
    val checking: Boolean = false,
    val available: AppUpdate? = null,
    val upToDate: Boolean = false,
    val error: String? = null,
    val lastChecked: Long = 0L,
)

/**
 * Checks Hub's own GitHub repository for a newer release.
 *
 * Checking is separate from installing. The APK is only downloaded when the user asks, and the
 * finished file is handed to Android's package installer, which always shows its own confirmation:
 * Hub never installs anything silently.
 */
class AppUpdateChecker(private val github: GitHubClient) {

    /**
     * Null when the installed build is already current. With [includeBeta] the check looks at
     * every published release (pre-releases too) and picks the newest one above this build.
     */
    suspend fun check(currentVersion: String, includeBeta: Boolean = false): AppUpdate? {
        if (includeBeta) {
            val releases = try {
                github.releases(APP_REPO)
            } catch (e: HubException) {
                if (e.message?.startsWith("No releases found") == true) {
                    throw HubException("Hub has no published releases yet.", e)
                }
                throw e
            }
            val picked = pickAppRelease(releases, currentVersion) ?: return null
            return picked.toAppUpdate()
        }
        val release = try {
            github.latestRelease(APP_REPO)
        } catch (e: HubException) {
            // The shared client phrases a 404 for extension repositories; an app with no release
            // is not an error in its manifest, so say what actually happened.
            if (e.message?.startsWith("No releases found") == true) {
                throw HubException("Hub has no published releases yet.", e)
            }
            throw e
        }
        if (!appUpdateAvailable(release.tagName, currentVersion)) return null
        return release.toAppUpdate()
    }

    private fun GitHubRelease.toAppUpdate(): AppUpdate? {
        val version = releaseVersion(tagName) ?: return null
        // Prefer the signed release APK. A beta release that only ships a debug APK cannot
        // replace Hub (it installs beside it), so it is offered as the release page instead.
        val releaseApk = assets.firstOrNull { it.name.equals("app-release.apk", ignoreCase = true) }
            ?: assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) && !it.name.contains("debug", ignoreCase = true) }
        val debugOnly = releaseApk == null && assets.any { it.name.endsWith(".apk", ignoreCase = true) }
        val notes = buildString {
            append(cleanReleaseNotes(body))
            if (debugOnly) {
                if (isNotEmpty()) append("\n")
                append("This release has only a debug APK. Debug builds install beside Hub as a separate app, so use the release page to download it.")
            }
        }
        return AppUpdate(
            version = version,
            releaseUrl = htmlUrl.ifBlank {
                "https://github.com/${APP_REPO.slug}/releases/tag/$tagName"
            },
            notes = notes,
            apkUrl = releaseApk?.downloadUrl?.takeIf { it.isNotBlank() },
            apkBytes = releaseApk?.size ?: 0L,
            apkDigest = releaseApk?.digest?.takeIf { parseSha256Digest(it) != null },
            beta = prerelease,
        )
    }

    companion object {
        val APP_REPO = RepoRef("NotBlack777", "Icy-Companion-App")

        /** Once a day is enough for a self-update check and keeps GitHub API use tiny. */
        const val CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
    }
}

/** The bare version of a release tag (`v1.1.0` -> `1.1.0`), or null when it is blank. */
internal fun releaseVersion(tagName: String): String? =
    tagName.trim().removePrefix("v").removePrefix("V").takeIf { it.isNotBlank() }

/** True when the release tag names a version newer than the one installed. */
internal fun appUpdateAvailable(latestTag: String, currentVersion: String): Boolean {
    val version = releaseVersion(latestTag) ?: return false
    return compareVersions(version, currentVersion) > 0
}

/**
 * The newest non-draft release above [currentVersion], pre-releases included. Stable releases win
 * ties against a pre-release of the same version because [compareVersions] ranks them higher.
 */
internal fun pickAppRelease(releases: List<GitHubRelease>, currentVersion: String): GitHubRelease? =
    releases.asSequence()
        .filter { !it.draft }
        .mapNotNull { release -> releaseVersion(release.tagName)?.let { version -> release to version } }
        .filter { (_, version) -> compareVersions(version, currentVersion) > 0 }
        .reduceOrNull { best, next -> if (compareVersions(next.second, best.second) > 0) next else best }
        ?.first

/**
 * True when the automatic check is due. A clock that moved backwards also counts as due, so a
 * wrong device clock cannot suppress update checks forever.
 */
internal fun shouldCheckForAppUpdate(now: Long, lastChecked: Long): Boolean =
    lastChecked <= 0L || now < lastChecked ||
        now - lastChecked >= AppUpdateChecker.CHECK_INTERVAL_MS
