package dev.hub.app.install

import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.ExtensionRepository
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.SettingsRepository
import dev.hub.app.data.compareVersions
import dev.hub.app.github.RepoRef
import dev.hub.app.github.UntrustedExtensionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Whether an update may be applied without the user looking at it.
 *
 * Only true when the release verified against the key already pinned for this extension. A missing
 * publisher (unsigned release) or a first-time key (new publisher) always goes to review, so
 * unattended updates can never introduce a new signer.
 */
internal fun canInstallUnattended(publisher: VerifiedPublisher?): Boolean = publisher?.newPublisher == false

/**
 * Applies extension updates without the review screen.
 *
 * It runs when Hub starts, at most once per [CHECK_INTERVAL_MS], and only when the "Auto-update
 * extensions" switch is on. Safe mode turns it off completely. An update that requests a
 * permission the installed manifest did not ask for is never applied silently: the extension
 * keeps its UPDATE badge, so the normal preview screen shows the new access first. A permission
 * the user revoked stays revoked and does not by itself force a review.
 *
 * Signatures are checked by [ExtensionInstaller] exactly as in the manual flow. A release that is
 * unsigned, badly signed or signed by a new key is never applied here: it is reported as needing
 * review, so the user sees the fingerprint prompt instead of a silent key change. Auto-update also
 * never pins a publisher key for the first time.
 */
class AutoUpdater(
    private val settings: SettingsRepository,
    private val installer: ExtensionInstaller,
    private val repository: ExtensionRepository,
    /** The manifest of the installed release, or null when it is missing or unreadable. */
    private val installedManifest: (String) -> ExtensionManifest? = { null },
) {

    data class Summary(
        val updated: List<String> = emptyList(),
        /** Ids of the records whose code changed, so their cached sessions can be closed. */
        val updatedIds: List<String> = emptyList(),
        val needsReview: List<String> = emptyList(),
        val failures: Int = 0,
    ) {
        /** True when there is nothing worth telling the user about. */
        val silent: Boolean get() = updated.isEmpty() && needsReview.isEmpty()
    }

    /** Null when auto-update is off, paused, or still in its cooldown after the last check. */
    suspend fun run(): Summary? = withContext(Dispatchers.IO) {
        val current = settings.current()
        if (!current.autoUpdate || current.safeMode) return@withContext null
        val now = System.currentTimeMillis()
        if (now - settings.lastAutoUpdate() < CHECK_INTERVAL_MS) return@withContext null
        // Record the attempt before hitting the network: an offline launch must not make every
        // following start retry the whole list.
        settings.setLastAutoUpdate(now)
        checkAll()
    }

    /**
     * Home's "Update all" button: checks and applies every pending update now, ignoring the
     * auto-update switch and the cooldown. Signature and permission checks are exactly the same
     * as the automatic run, so an update that needs review is still left for the user.
     */
    suspend fun updateAll(): Summary = withContext(Dispatchers.IO) {
        settings.setLastAutoUpdate(System.currentTimeMillis())
        checkAll()
    }

    private suspend fun checkAll(): Summary {
        val updated = mutableListOf<String>()
        val updatedIds = mutableListOf<String>()
        val needsReview = mutableListOf<String>()
        var failures = 0

        for (extension in repository.extensions.first()) {
            val repoSlug = extension.repo ?: continue
            if (!autoUpdateEligible(extension)) continue
            var knownVersion: String? = null
            try {
                val repo = RepoRef.parse(repoSlug) ?: continue
                val version = installer.remoteVersion(repo) ?: continue
                knownVersion = version
                if (compareVersions(version, extension.version) <= 0) {
                    if (extension.latestVersion != null) repository.setLatestVersion(extension.id, null)
                    continue
                }
                val pending = installer.prepare(repo, updating = extension)
                val oldRequested = installedManifest(extension.id)?.permissionIds
                if (updateNeedsReview(oldRequested, pending.manifest.permissionIds)) {
                    // New access needs the user's eyes, so leave the badge for the manual flow.
                    pending.apkFile.delete()
                    repository.setLatestVersion(extension.id, version)
                    needsReview += extension.name
                    continue
                }
                // Only a release signed by the key already pinned for this extension may be
                // applied unattended. Unsigned releases (null publisher) and any first-time key
                // go through the review screen, so a new publisher is never pinned silently.
                if (!canInstallUnattended(pending.publisher)) {
                    pending.apkFile.delete()
                    repository.setLatestVersion(extension.id, version)
                    needsReview += extension.name
                    continue
                }
                val record = installer.install(pending, unattended = true)
                updated += "${record.name} ${record.version}"
                updatedIds += record.id
            } catch (e: CancellationException) {
                throw e
            } catch (_: UntrustedExtensionException) {
                // A missing, wrong or changed signature is a trust decision, not a transient
                // failure: show the UPDATE badge and let the preview screen explain it.
                knownVersion?.let { repository.setLatestVersion(extension.id, it) }
                needsReview += extension.name
            } catch (_: Exception) {
                // One unreachable repository must not stop the others from updating.
                failures++
            }
        }

        return Summary(updated = updated, updatedIds = updatedIds, needsReview = needsReview, failures = failures)
    }

    companion object {
        /** Six hours: long enough that opening Hub a few times a day stays cheap. */
        const val CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    }
}

/** What Home's snackbar says after the "Update all" tap. */
internal fun updateAllMessage(summary: AutoUpdater.Summary): String = when {
    summary.updated.isNotEmpty() && summary.needsReview.isNotEmpty() ->
        "Updated ${summary.updated.joinToString()}; ${summary.needsReview.joinToString()} needs review"
    summary.updated.isNotEmpty() -> "Updated ${summary.updated.joinToString()}"
    summary.needsReview.isNotEmpty() ->
        "${summary.needsReview.joinToString()} has an update that needs review"
    summary.failures > 0 -> "Could not update ${summary.failures} extension(s). Try again."
    else -> "Everything is up to date."
}

/**
 * Whether the startup auto-updater may touch this extension at all. A pinned extension ("don't
 * auto-update") is still checked by the manual flow, it is just never replaced unattended.
 */
internal fun autoUpdateEligible(extension: InstalledExtension): Boolean =
    extension.enabled && extension.autoUpdate

/**
 * True when an update requests a permission the installed manifest did not ask for, so the user
 * must review it first. A revoked permission does not count as new: it stays revoked through the
 * unattended commit and does not block the update. An unreadable old manifest ([oldRequested] is
 * null) always asks for review, because Hub cannot tell what is new.
 */
internal fun updateNeedsReview(oldRequested: List<String>?, newRequested: List<String>): Boolean {
    if (oldRequested == null) return true
    val old = oldRequested.map { it.trim().lowercase() }.toSet()
    return newRequested.any { it.trim().lowercase() !in old }
}

/** Permissions an unattended update may keep: only those still approved and still requested. */
internal fun unattendedGrantedPermissions(approved: List<String>, requested: List<String>): List<String> =
    approved.filter { it in requested }
