package dev.hub.app.install

import android.content.Context
import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.ExtensionRepository
import dev.hub.app.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException

/**
 * Installs the sample plugins packed into Hub's assets on first launch, so a fresh install is never
 * an empty grid. They go through [ExtensionInstaller] exactly like a GitHub download.
 */
class BundledExtensionInstaller(
    private val context: Context,
    private val settings: SettingsRepository,
    private val installer: ExtensionInstaller,
    private val repository: ExtensionRepository,
    private val json: Json,
) {

    /**
     * Installs any bundled sample that is not present yet. Returns how many samples could not be
     * installed; the seeding flag is only set once everything succeeded, so a failed sample is
     * retried on the next launch instead of being forgotten.
     */
    suspend fun ensureInstalled(): Int = withContext(Dispatchers.IO) {
        if (settings.isBundledSeeded()) return@withContext 0

        val assets = try {
            context.assets.list("bundled")?.toList().orEmpty()
        } catch (_: IOException) {
            // A failed listing is not "there are no samples": report it so the seeding flag stays
            // off and the next launch tries again.
            return@withContext 1
        }
        val manifests = assets.filter { it.endsWith(".manifest.json") }

        var failures = 0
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

            if (repository.get(manifest.id) != null) continue

            val apkAsset = asset.removeSuffix(".manifest.json") + ".apk"
            runCatching { installer.installBundled(apkAsset, text) }
                .onFailure { failures++ }
        }

        if (failures == 0) settings.setBundledSeeded(true)
        failures
    }

    /** Used by Settings → Restore bundled samples. Returns the number of failed installs. */
    suspend fun reinstall(): Int {
        settings.setBundledSeeded(false)
        return ensureInstalled()
    }
}
