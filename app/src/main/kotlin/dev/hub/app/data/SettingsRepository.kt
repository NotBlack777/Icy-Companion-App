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

data class HubSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val safeMode: Boolean = false,
    val storeUrl: String = DEFAULT_STORE_URL,
    val githubToken: String = "",
    /** Off by default: extensions never reach root until the user turns this on. */
    val allowRoot: Boolean = false,
)

class SettingsRepository(private val store: DataStore<Preferences>) {

    val settings: Flow<HubSettings> = store.data
        .map { prefs ->
            HubSettings(
                theme = ThemeMode.fromId(prefs[HubKeys.THEME]),
                safeMode = prefs[HubKeys.SAFE_MODE] ?: false,
                storeUrl = prefs[HubKeys.STORE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_STORE_URL,
                githubToken = prefs[HubKeys.GITHUB_TOKEN].orEmpty(),
                allowRoot = prefs[HubKeys.ALLOW_ROOT] ?: false,
            )
        }
        .distinctUntilChanged()

    suspend fun current(): HubSettings = settings.first()

    suspend fun githubToken(): String = store.data.first()[HubKeys.GITHUB_TOKEN].orEmpty()

    suspend fun setTheme(mode: ThemeMode) = store.edit { it[HubKeys.THEME] = mode.name }

    suspend fun setSafeMode(enabled: Boolean) = store.edit { it[HubKeys.SAFE_MODE] = enabled }

    suspend fun setStoreUrl(url: String) = store.edit {
        if (url.isBlank()) it.remove(HubKeys.STORE_URL) else it[HubKeys.STORE_URL] = url.trim()
    }

    suspend fun setGithubToken(token: String) = store.edit {
        if (token.isBlank()) it.remove(HubKeys.GITHUB_TOKEN) else it[HubKeys.GITHUB_TOKEN] = token.trim()
    }

    suspend fun setAllowRoot(enabled: Boolean) = store.edit { it[HubKeys.ALLOW_ROOT] = enabled }

    suspend fun isBundledSeeded(): Boolean = store.data.first()[HubKeys.BUNDLED_SEEDED] ?: false

    suspend fun setBundledSeeded(seeded: Boolean) = store.edit { it[HubKeys.BUNDLED_SEEDED] = seeded }
}
