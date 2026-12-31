package dev.hub.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

/** The single preference store holding the extension registry and Hub's settings. */
val Context.hubDataStore: DataStore<Preferences> by preferencesDataStore(name = "hub")

object HubKeys {
    val EXTENSIONS = stringPreferencesKey("extensions_json")
    val THEME = stringPreferencesKey("theme")
    val PALETTE = stringPreferencesKey("palette")
    /** Installed theme packs: a JSON map of id to the pack's own JSON text. */
    val THEME_PACKS = stringPreferencesKey("theme_packs")
    /** The id of the applied pack. Missing means the built-in palette. */
    val ACTIVE_THEME_PACK = stringPreferencesKey("active_theme_pack")
    val BACKGROUND_EFFECTS = booleanPreferencesKey("background_effects")
    val SAFE_MODE = booleanPreferencesKey("safe_mode")
    val STORE_URL = stringPreferencesKey("store_url")
    val GITHUB_TOKEN = stringPreferencesKey("github_token")

    /** Bumped whenever the encrypted token changes, so the settings flow emits again. */
    val GITHUB_TOKEN_STAMP = stringPreferencesKey("github_token_stamp")
    val BUNDLED_SEEDED = booleanPreferencesKey("bundled_seeded")
    /** Ids of bundled extensions that were already offered once, so new ones still install. */
    val BUNDLED_SEEDED_IDS = stringPreferencesKey("bundled_seeded_ids")
    val ALLOW_ROOT = booleanPreferencesKey("allow_root")
    val DEVELOPER_MODE = booleanPreferencesKey("developer_mode")
    val AUTO_UPDATE = booleanPreferencesKey("auto_update")
    val AUTO_UPDATE_AT = longPreferencesKey("auto_update_at")
    val APP_AUTO_CHECK = booleanPreferencesKey("app_auto_check")
    val APP_UPDATE_NOTIFICATIONS = booleanPreferencesKey("app_update_notifications")
    val APP_UPDATE_CHECK_AT = longPreferencesKey("app_update_check_at")
    /** When on, the update check also looks at pre-releases (beta and debug builds). */
    val APP_UPDATE_BETA = booleanPreferencesKey("app_update_beta")
    /** The last Hub version a system notification was posted for. */
    val APP_NOTIFIED_VERSION = stringPreferencesKey("app_notified_version")
    /** Whether a root check ever succeeded, so startup may verify it with one quiet `id`. */
    val ROOT_LAST_GRANTED = booleanPreferencesKey("root_last_granted")
    val CACHE_AUTO = booleanPreferencesKey("cache_auto")
    val CACHE_LIMIT_MB = intPreferencesKey("cache_limit_mb")
    val CACHE_CHOICES = stringPreferencesKey("cache_choices")
    /** Ids pinned to the top of Home, in pin order. */
    val HOME_PINNED = stringPreferencesKey("home_pinned")
    /** The order the user dragged Home tiles into. */
    val HOME_ORDER = stringPreferencesKey("home_order")
    val REFRESH_RATE = stringPreferencesKey("refresh_rate")
    val SHOW_FPS = booleanPreferencesKey("show_fps")
    val EXTENSION_REFRESH_RATES = stringPreferencesKey("extension_refresh_rates")
    val APP_LOCK = stringPreferencesKey("app_lock")
    val APP_LOCK_TIMEOUT = stringPreferencesKey("app_lock_timeout")
    /** Per-extension first-use root answers: id to "allowed" or "denied". */
    val ROOT_CONSENTS = stringPreferencesKey("root_consents")
    val ADVANCED_MODE = booleanPreferencesKey("advanced_mode")
    val RUST_MODE = booleanPreferencesKey("rust_mode")
    val ROOT_LOG = stringPreferencesKey("root_log")
    val PERMISSION_USAGE = stringPreferencesKey("permission_usage")
}

/** Where the Store tab reads its curated list from. Editable in Settings. */
const val DEFAULT_STORE_URL =
    "https://raw.githubusercontent.com/NotBlack777/Icy-Companion-App/main/store/store.json"
