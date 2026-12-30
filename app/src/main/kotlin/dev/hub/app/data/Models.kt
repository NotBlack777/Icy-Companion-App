package dev.hub.app.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/**
 * The contents of `manifest.json`, which every plugin repository ships in its GitHub release.
 *
 * Required: [id], [name], [version], [entryClass]. Everything else has a sane default so a
 * minimal plugin only needs those four fields.
 */
@Immutable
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
    val minSdk: Int = 26,
) {
    /** Permission ids that Hub actually understands. Unknown ids are rejected at install time. */
    val permissionIds: List<String> get() = permissions.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
}

/** One installed plugin, as stored in the registry. */
@Immutable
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
    /** True for a plugin installed from a file picked on this device (Developer mode). */
    val local: Boolean = false,
    /**
     * Base64 Ed25519 key that signed the installed release. Set on first install (trust on first
     * use) and required not to change on every update. Null only for bundled samples and for
     * unsigned installs made in Developer mode, which can never be updated over.
     */
    val publisherKey: String? = null,
    val installedAt: Long = 0L,
    val enabled: Boolean = true,
    val launchCrashes: Int = 0,
    val latestVersion: String? = null,
    /**
     * Whether the startup auto-updater may replace this extension without asking. Turning it off
     * pins the installed version: Hub still checks and shows the UPDATE badge for a manual review,
     * it just never applies the update by itself.
     */
    val autoUpdate: Boolean = true,
    /** The last failure Hub caught for this extension, kept so it can be reported. */
    val lastCrash: CrashInfo? = null,
) {
    val updateAvailable: Boolean
        get() = latestVersion != null && compareVersions(latestVersion, version) > 0

    val source: String
        get() = repo ?: if (local) "Installed from a file" else "Bundled with Hub"
}

/**
 * One captured failure. Every string is already redacted and length-bounded by
 * [dev.hub.app.plugin.CrashDetails], because this is stored in the registry and shown in the UI.
 */
@Serializable
data class CrashInfo(
    val exception: String,
    val message: String,
    val frames: List<String> = emptyList(),
    val timestamp: Long = 0L,
    /** The extension version that failed, so an old crash is not blamed on a new build. */
    val version: String = "",
)

/** An entry in the curated store JSON. */
@Immutable
@Serializable
data class StoreEntry(
    val name: String,
    /** `owner/repo` for extensions. Theme entries leave it empty and use [url] instead. */
    val repo: String = "",
    val id: String = "",
    val icon: String = "🧩",
    val author: String = "",
    val description: String = "",
    /** `"extension"` (the default, so old entries keep working) or `"theme"`. */
    val type: String = TYPE_EXTENSION,
    /** HTTPS link to the theme JSON. Empty for extensions. */
    val url: String = "",
    /** Optional ISO-8601 date this entry was added, used by the Store's "Newest" sort. */
    val addedAt: String = "",
) {
    val themeEntry: Boolean get() = type.trim().equals(TYPE_THEME, ignoreCase = true)

    companion object {
        const val TYPE_EXTENSION = "extension"
        const val TYPE_THEME = "theme"
    }
}

/** The document behind the Store tab: `{ "extensions": [ ... ] }`. */
@Immutable
@Serializable
data class StoreIndex(
    val title: String = "Hub Store",
    val extensions: List<StoreEntry> = emptyList(),
)
