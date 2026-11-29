package dev.hub.app.data

import kotlinx.serialization.Serializable

/**
 * The contents of `manifest.json`, which every plugin repository ships in its GitHub release.
 *
 * Required: [id], [name], [version], [entryClass]. Everything else has a sane default so a
 * minimal plugin only needs those four fields.
 */
@Serializable
data class ExtensionManifest(
    val id: String,
    val name: String,
    val version: String,
    val entryClass: String,
    val icon: String = "🧩",
    val permissions: List<String> = emptyList(),
    val author: String = "",
    val description: String = "",
    val minHubVersion: String = "1.0.0",
) {
    /** Permission ids that Hub actually understands. Unknown ids are rejected at install time. */
    val permissionIds: List<String> get() = permissions.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
}

/** One installed plugin, as stored in the registry. */
@Serializable
data class InstalledExtension(
    val id: String,
    val name: String,
    val version: String,
    val entryClass: String,
    val icon: String,
    val permissions: List<String>,
    val author: String,
    val description: String,
    /** `owner/repo` for remote plugins, null for the bundled samples. */
    val repo: String? = null,
    val releaseTag: String? = null,
    val installedAt: Long = 0L,
    val enabled: Boolean = true,
    val launchCrashes: Int = 0,
    val latestVersion: String? = null,
) {
    val updateAvailable: Boolean
        get() = latestVersion != null && compareVersions(latestVersion, version) > 0

    val source: String
        get() = repo ?: "Bundled with Hub"
}

/** An entry in the curated store JSON. */
@Serializable
data class StoreEntry(
    val name: String,
    val repo: String,
    val id: String = "",
    val icon: String = "🧩",
    val author: String = "",
    val description: String = "",
)

/** The document behind the Store tab: `{ "extensions": [ ... ] }`. */
@Serializable
data class StoreIndex(
    val title: String = "Hub Store",
    val extensions: List<StoreEntry> = emptyList(),
)
