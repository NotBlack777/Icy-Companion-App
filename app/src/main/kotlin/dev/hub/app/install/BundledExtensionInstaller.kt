package dev.hub.app.install

import android.content.Context
import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.ExtensionRepository
import dev.hub.app.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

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

    suspend fun ensureInstalled() = withContext(Dispatchers.IO) {
        if (settings.isBundledSeeded()) return@withContext

        val assets = runCatching { context.assets.list("bundled")?.toList().orEmpty() }
            .getOrDefault(emptyList())
        val manifests = assets.filter { it.endsWith(".manifest.json") }

        for (asset in manifests) {
            val text = runCatching {
                context.assets.open("bundled/$asset").bufferedReader().use { it.readText() }
            }.getOrNull() ?: continue

            val manifest = runCatching {
                json.decodeFromString(ExtensionManifest.serializer(), text)
            }.getOrNull() ?: continue

            if (repository.get(manifest.id) != null) continue

            val apkAsset = asset.removeSuffix(".manifest.json") + ".apk"
            runCatching { installer.installBundled(apkAsset, text) }
        }

        settings.setBundledSeeded(true)
    }

    /** Used by Settings → Restore bundled samples. */
    suspend fun reinstall() {
        settings.setBundledSeeded(false)
        ensureInstalled()
    }
}
