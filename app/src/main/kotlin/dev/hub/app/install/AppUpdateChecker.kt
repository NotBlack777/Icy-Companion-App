package dev.hub.app.install

import dev.hub.app.data.compareVersions
import dev.hub.app.github.GitHubClient
import dev.hub.app.github.HubException
import dev.hub.app.github.RepoRef

/** A newer Hub release found on GitHub. */
data class AppUpdate(
    val version: String,
    val releaseUrl: String,
    val notes: String,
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
 * This never downloads or installs anything: Android requires the user to approve a package
 * install, and an app that silently replaced itself would defeat that. The release page opens in
 * the browser, where the user can download the APK and install it as an update.
 */
class AppUpdateChecker(private val github: GitHubClient) {

    /** Null when the installed build is already current. */
    suspend fun check(currentVersion: String): AppUpdate? {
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
        val version = releaseVersion(release.tagName) ?: return null
        return AppUpdate(
            version = version,
            releaseUrl = release.htmlUrl.ifBlank {
                "https://github.com/${APP_REPO.slug}/releases/tag/${release.tagName}"
            },
            notes = release.body.trim(),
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
 * True when the automatic check is due. A clock that moved backwards also counts as due, so a
 * wrong device clock cannot suppress update checks forever.
 */
internal fun shouldCheckForAppUpdate(now: Long, lastChecked: Long): Boolean =
    lastChecked <= 0L || now < lastChecked ||
        now - lastChecked >= AppUpdateChecker.CHECK_INTERVAL_MS
