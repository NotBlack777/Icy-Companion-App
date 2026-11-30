package dev.hub.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromId(id: String?): ThemeMode = entries.firstOrNull { it.name == id } ?: SYSTEM
    }
}

/** Accent palette, applied on top of the light/dark mode. */
enum class HubPalette {
    AURORA, SUNSET, VIOLET, OCEAN;

    companion object {
        fun fromId(id: String?): HubPalette = entries.firstOrNull { it.name == id } ?: AURORA
    }
}

data class HubSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val palette: HubPalette = HubPalette.AURORA,
    /** The slow ambient glows behind Hub's screens. On by default, off saves battery. */
    val backgroundEffects: Boolean = true,
    val safeMode: Boolean = false,
    val storeUrl: String = DEFAULT_STORE_URL,
    val githubToken: String = "",
    /** Off by default: extensions never reach root until the user turns this on. */
    val allowRoot: Boolean = false,
    /**
     * Checks GitHub when Hub starts and installs updates that ask for no new permission. On by
     * default; an update that adds access always goes through the preview screen instead.
     */
    val autoUpdate: Boolean = true,
    /**
     * Off by default. Allows first installs of unsigned local builds; never allows an unsigned
     * update over a signed extension, because a pinned publisher key still wins.
     */
    val developerMode: Boolean = false,
)

class SettingsRepository(private val store: DataStore<Preferences>) {

    val settings: Flow<HubSettings> = store.data
        .map { prefs ->
            HubSettings(
                theme = ThemeMode.fromId(prefs[HubKeys.THEME]),
                palette = HubPalette.fromId(prefs[HubKeys.PALETTE]),
                backgroundEffects = prefs[HubKeys.BACKGROUND_EFFECTS] ?: true,
                safeMode = prefs[HubKeys.SAFE_MODE] ?: false,
                storeUrl = prefs[HubKeys.STORE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_STORE_URL,
                githubToken = prefs[HubKeys.GITHUB_TOKEN].orEmpty(),
                allowRoot = prefs[HubKeys.ALLOW_ROOT] ?: false,
                autoUpdate = prefs[HubKeys.AUTO_UPDATE] ?: true,
                developerMode = prefs[HubKeys.DEVELOPER_MODE] ?: false,
            )
        }
        .distinctUntilChanged()

    suspend fun current(): HubSettings = settings.first()

    suspend fun githubToken(): String = store.data.first()[HubKeys.GITHUB_TOKEN].orEmpty()

    suspend fun setTheme(mode: ThemeMode) = store.edit { it[HubKeys.THEME] = mode.name }

    suspend fun setPalette(palette: HubPalette) = store.edit { it[HubKeys.PALETTE] = palette.name }

    suspend fun setBackgroundEffects(enabled: Boolean) =
        store.edit { it[HubKeys.BACKGROUND_EFFECTS] = enabled }

    suspend fun setSafeMode(enabled: Boolean) = store.edit { it[HubKeys.SAFE_MODE] = enabled }

    suspend fun setStoreUrl(url: String) = store.edit {
        if (url.isBlank()) it.remove(HubKeys.STORE_URL) else it[HubKeys.STORE_URL] = url.trim()
    }

    suspend fun setGithubToken(token: String) = store.edit {
        if (token.isBlank()) it.remove(HubKeys.GITHUB_TOKEN) else it[HubKeys.GITHUB_TOKEN] = token.trim()
    }

    suspend fun setAllowRoot(enabled: Boolean) = store.edit { it[HubKeys.ALLOW_ROOT] = enabled }

    suspend fun setAutoUpdate(enabled: Boolean) = store.edit { it[HubKeys.AUTO_UPDATE] = enabled }

    suspend fun setDeveloperMode(enabled: Boolean) = store.edit { it[HubKeys.DEVELOPER_MODE] = enabled }

    /** When the last automatic update check finished, `0` when it never ran. */
    suspend fun lastAutoUpdate(): Long = store.data.first()[HubKeys.AUTO_UPDATE_AT] ?: 0L

    suspend fun setLastAutoUpdate(timestamp: Long) = store.edit { it[HubKeys.AUTO_UPDATE_AT] = timestamp }

    suspend fun isBundledSeeded(): Boolean = store.data.first()[HubKeys.BUNDLED_SEEDED] ?: false

    suspend fun setBundledSeeded(seeded: Boolean) = store.edit { it[HubKeys.BUNDLED_SEEDED] = seeded }
}
