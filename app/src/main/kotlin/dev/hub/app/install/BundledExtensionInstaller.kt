package dev.hub.app.install

import android.content.Context
import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.ExtensionRepository
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.SettingsRepository
import dev.hub.app.data.compareVersions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException

/** What a bundled sample needs on this launch. */
internal enum class BundledAction { INSTALL, UPGRADE, SKIP }

/** True only for a copy that came from Hub's own assets, never from a repo or a local file. */
internal fun isBundledCopy(extension: InstalledExtension): Boolean =
    extension.repo == null && !extension.local

/**
 * What to do with one bundled sample, given the installed record and whether the samples were
 * already seeded on an earlier launch.
 *
 * - A missing sample is installed the first time Hub offers it. Once offered, it was removed by
 *   the user, so it stays removed (Settings -> Restore bundled samples is the explicit way back).
 *   A new bundled extension added in a later Hub version is offered once on upgrade.
 * - An installed sample is upgraded only when it is a bundled copy and the packed manifest is a
 *   newer version. Extensions installed from a repo or a local file are never touched.
 */
internal fun bundledAction(
    installed: InstalledExtension?,
    bundledVersion: String,
    seeded: Boolean,
): BundledAction = when {
    installed == null -> if (seeded) BundledAction.SKIP else BundledAction.INSTALL
    !isBundledCopy(installed) -> BundledAction.SKIP
    compareVersions(bundledVersion, installed.version) > 0 -> BundledAction.UPGRADE
    else -> BundledAction.SKIP
}

/**
 * Installs the sample plugins packed into Hub's assets on first launch, so a fresh install is never
 * an empty grid. They go through [ExtensionInstaller] exactly like a GitHub download.
 *
 * On later launches it upgrades a bundled copy when Hub ships a newer manifest for it. Removed
 * samples stay removed, and the upgrade keeps only the permissions still approved, so a revoked
 * permission is never granted again.
 */
class BundledExtensionInstaller(
    private val context: Context,
    private val settings: SettingsRepository,
    private val installer: ExtensionInstaller,
    private val repository: ExtensionRepository,
    private val json: Json,
) {

    /**
     * Installs missing samples on the first run and upgrades bundled copies whose packed version
     * is newer. Returns how many samples could not be installed; the seeding flag is only set
     * once everything succeeded, so a failed first install is retried on the next launch.
     */
    suspend fun ensureInstalled(): Int = withContext(Dispatchers.IO) {
        val seededIds = settings.bundledSeededIds()

        val assets = try {
            context.assets.list("bundled")?.toList().orEmpty()
        } catch (_: IOException) {
            // A failed listing is not "there are no samples": report it so the seeding flag stays
            // off and the next launch tries again.
            return@withContext 1
        }
        val manifests = assets.filter { it.endsWith(".manifest.json") }

        var failures = 0
        val offeredIds = seededIds.toMutableSet()
        for (asset in manifests) {
            val text = runCatching {
                context.assets.open("bundled/$asset").bufferedReader().use { it.readText() }
            }.getOrNull()
            if (text == null) {
                failures++
                continue
            }

            val manifest = runCatching {
                json.decodeFromString(ExtensionManifest.serializer(), text)
            }.getOrNull()
            if (manifest == null) {
                failures++
                continue
            }

            val action = bundledAction(
                repository.get(manifest.id),
                manifest.version,
                seeded = manifest.id in seededIds,
            )
            offeredIds += manifest.id
            if (action == BundledAction.SKIP) continue

            val apkAsset = asset.removeSuffix(".manifest.json") + ".apk"
            runCatching {
                installer.installBundled(apkAsset, text, upgrade = action == BundledAction.UPGRADE)
            }.onFailure { failures++ }
        }

        if (failures == 0) {
            settings.setBundledSeededIds(offeredIds)
            settings.setBundledSeeded(true)
        }
        failures
    }

    /** Used by Settings → Restore bundled samples. Returns the number of failed installs. */
    suspend fun reinstall(): Int {
        settings.setBundledSeededIds(emptySet())
        settings.setBundledSeeded(false)
        return ensureInstalled()
    }
}
