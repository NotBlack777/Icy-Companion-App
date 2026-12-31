package dev.hub.app.data

import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import dev.hub.app.theme.ThemePack
import dev.hub.app.theme.ThemePacks
import dev.hub.app.theme.activeThemePackId
import dev.hub.app.theme.decodeThemePacks
import dev.hub.app.theme.encodeThemePacks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Bundled ids that existed before per-id seeding; older installs already offered these once. */
private val LEGACY_BUNDLED_IDS = setOf("compass", "game2048")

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

@Immutable
data class HubSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val palette: HubPalette = HubPalette.AURORA,
    /** Installed theme packs by id. A saved pack that no longer parses is dropped on read. */
    val themePacks: Map<String, ThemePack> = emptyMap(),
    /** The applied pack's id. Blank means the built-in palette is in use. */
    val activeThemePackId: String = "",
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
     * Off by default. Shows the Advanced page and the power-user switches that are hidden from the
     * normal Settings pages otherwise. Turning it off only hides them; saved values stay.
     */
    val advancedMode: Boolean = false,
    /**
     * Off by default. Allows first installs of unsigned local builds; never allows an unsigned
     * update over a signed extension, because a pinned publisher key still wins.
     */
    val developerMode: Boolean = false,
    /** When Hub asks for the phone's lock. Off by default. */
    val appLock: AppLockScope = AppLockScope.OFF,
    /** When Hub asks for the lock again after the user leaves it. */
    val appLockTimeout: LockTimeout = LockTimeout.ONE_MINUTE,
    /** Per-extension first-use root answers: id to "allowed" or "denied". */
    val rootConsents: Map<String, String> = emptyMap(),
    /** When on, Hub picks the cache limit from the device's free memory. */
    val cacheAuto: Boolean = true,
    /** The user's own cache limit in megabytes. Ignored while [cacheAuto] is on. */
    val cacheLimitMb: Int = CacheLimits.DEFAULT_MB,
    /** What to do when leaving each extension. Missing ids mean [CacheBehavior.ASK]. */
    val cacheChoices: Map<String, CacheBehavior> = emptyMap(),
    /** Ids pinned to the top of Home, in pin order. */
    val pinnedIds: List<String> = emptyList(),
    /** The order the user dragged Home tiles into. Missing ids fall back to their name. */
    val homeOrder: List<String> = emptyList(),
    /** The screen refresh rate Hub asks the window for. Max by default. */
    val refreshRate: RefreshRateMode = RefreshRateMode.MAX,
    /** Per-extension refresh-rate overrides. An id that is missing uses [refreshRate]. */
    val extensionRefreshRates: Map<String, RefreshRateMode> = emptyMap(),
    /** The small frames-per-second pill. Off by default. */
    val showFps: Boolean = false,
    /** Off by default. Uses the Rust crate for the three hot paths when it is available. */
    val rustMode: Boolean = false,
    /** Checks GitHub for a newer Hub release at most once a day when Hub starts. */
    val appAutoCheck: Boolean = true,
    /** Posts a system notification when a newer Hub release is found. */
    val appUpdateNotifications: Boolean = true,
    /** When on, the update check also looks at pre-releases (beta and debug builds). */
    val appUpdateBeta: Boolean = false,
    /**
     * True once a root check succeeded. The startup check uses it to decide whether one quiet
     * `id` may run: Hub only ever asks for root at startup when it was already allowed before.
     */
    val rootLastGranted: Boolean = false,
    /** The release Hub already notified about, so one version is never announced twice. */
    val appNotifiedVersion: String = "",
) {
    /** The applied pack, or null when Hub should use [palette]. */
    val activeThemePack: ThemePack? get() = themePacks[activeThemePackId]
}

class SettingsRepository(
    private val store: DataStore<Preferences>,
    private val secureTokenStore: SecureTokenStore,
    private val json: Json,
) {

    private val choicesSerializer = MapSerializer(String.serializer(), String.serializer())
    private val idsSerializer = ListSerializer(String.serializer())

    private val tokenMutex = Mutex()

    val settings: Flow<HubSettings> = store.data
        .map { prefs ->
            val themePacks = decodeThemePacks(prefs[HubKeys.THEME_PACKS], json)
            HubSettings(
                theme = ThemeMode.fromId(prefs[HubKeys.THEME]),
                palette = HubPalette.fromId(prefs[HubKeys.PALETTE]),
                themePacks = themePacks,
                activeThemePackId = activeThemePackId(prefs[HubKeys.ACTIVE_THEME_PACK], themePacks),
                backgroundEffects = prefs[HubKeys.BACKGROUND_EFFECTS] ?: true,
                safeMode = prefs[HubKeys.SAFE_MODE] ?: false,
                storeUrl = prefs[HubKeys.STORE_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_STORE_URL,
                // Plaintext tokens are migrated on first launch; until then, surface the plaintext
                // value so the UI never shows an empty field for a saved token.
                githubToken = prefs[HubKeys.GITHUB_TOKEN]?.takeIf { it.isNotBlank() }
                    ?: secureTokenStore.read(),
                allowRoot = prefs[HubKeys.ALLOW_ROOT] ?: false,
                autoUpdate = prefs[HubKeys.AUTO_UPDATE] ?: true,
                advancedMode = prefs[HubKeys.ADVANCED_MODE] ?: false,
                developerMode = prefs[HubKeys.DEVELOPER_MODE] ?: false,
                appLock = AppLockScope.fromId(prefs[HubKeys.APP_LOCK]),
                appLockTimeout = LockTimeout.fromId(prefs[HubKeys.APP_LOCK_TIMEOUT]),
                rootConsents = decodeConsents(prefs[HubKeys.ROOT_CONSENTS]),
                cacheAuto = prefs[HubKeys.CACHE_AUTO] ?: true,
                cacheLimitMb = CacheLimits.clampMb(prefs[HubKeys.CACHE_LIMIT_MB] ?: CacheLimits.DEFAULT_MB),
                cacheChoices = decodeChoices(prefs[HubKeys.CACHE_CHOICES]),
                pinnedIds = decodeIds(prefs[HubKeys.HOME_PINNED]),
                homeOrder = decodeIds(prefs[HubKeys.HOME_ORDER]),
                refreshRate = RefreshRateMode.fromId(prefs[HubKeys.REFRESH_RATE]),
                extensionRefreshRates = decodeRates(prefs[HubKeys.EXTENSION_REFRESH_RATES]),
                showFps = prefs[HubKeys.SHOW_FPS] ?: false,
                rustMode = prefs[HubKeys.RUST_MODE] ?: false,
                appAutoCheck = prefs[HubKeys.APP_AUTO_CHECK] ?: true,
                appUpdateNotifications = prefs[HubKeys.APP_UPDATE_NOTIFICATIONS] ?: true,
                appUpdateBeta = prefs[HubKeys.APP_UPDATE_BETA] ?: false,
                rootLastGranted = prefs[HubKeys.ROOT_LAST_GRANTED] ?: false,
                appNotifiedVersion = prefs[HubKeys.APP_NOTIFIED_VERSION].orEmpty(),
            )
        }
        .distinctUntilChanged()

    suspend fun current(): HubSettings = settings.first()

    /**
     * Migrates any legacy plaintext token to encrypted storage, then wipes the old value.
     *
     * The plaintext copy is only removed once the encrypted write is confirmed: a failed write
     * leaves it in place, so the next launch retries instead of losing the token.
     */
    suspend fun migrateGithubToken() {
        tokenMutex.withLock {
            val prefs = store.data.first()
            val token = prefs[HubKeys.GITHUB_TOKEN]?.takeIf { it.isNotBlank() }?.trim() ?: return@withLock
            val stored = runCatching { secureTokenStore.write(token) }.isSuccess
            if (!canDropLegacyToken(stored, secureTokenStore.read(), token)) return@withLock
            store.edit { it.remove(HubKeys.GITHUB_TOKEN) }
        }
    }

    suspend fun githubToken(): String {
        migrateGithubToken()
        return secureTokenStore.read()
    }

    suspend fun setTheme(mode: ThemeMode) = store.edit { it[HubKeys.THEME] = mode.name }

    /** Choosing a palette also drops an applied theme pack, so the tap always changes the look. */
    suspend fun setPalette(palette: HubPalette) = store.edit { prefs ->
        prefs[HubKeys.PALETTE] = palette.name
        prefs.remove(HubKeys.ACTIVE_THEME_PACK)
    }

    /** Saves a validated pack and applies it. */
    suspend fun installThemePack(id: String, pack: ThemePack) = store.edit { prefs ->
        val packs = decodeThemePacks(prefs[HubKeys.THEME_PACKS], json).toMutableMap()
        packs[id] = pack
        prefs[HubKeys.THEME_PACKS] = encodeThemePacks(packs, json)
        prefs[HubKeys.ACTIVE_THEME_PACK] = id
    }

    /** Applies an installed pack, or the built-in palette when [id] is blank. */
    suspend fun setActiveThemePack(id: String) = store.edit { prefs ->
        val packs = decodeThemePacks(prefs[HubKeys.THEME_PACKS], json)
        when {
            id.isBlank() -> prefs.remove(HubKeys.ACTIVE_THEME_PACK)
            packs.containsKey(id) -> prefs[HubKeys.ACTIVE_THEME_PACK] = id
        }
    }

    /** Removes a pack; removing the applied one falls back to the built-in palette. */
    suspend fun removeThemePack(id: String) = store.edit { prefs ->
        val packs = decodeThemePacks(prefs[HubKeys.THEME_PACKS], json).toMutableMap()
        packs.remove(id)
        if (packs.isEmpty()) {
            prefs.remove(HubKeys.THEME_PACKS)
        } else {
            prefs[HubKeys.THEME_PACKS] = encodeThemePacks(packs, json)
        }
        if (prefs[HubKeys.ACTIVE_THEME_PACK] == id) prefs.remove(HubKeys.ACTIVE_THEME_PACK)
    }

    suspend fun setBackgroundEffects(enabled: Boolean) =
        store.edit { it[HubKeys.BACKGROUND_EFFECTS] = enabled }

    suspend fun setSafeMode(enabled: Boolean) = store.edit { it[HubKeys.SAFE_MODE] = enabled }

    suspend fun setStoreUrl(url: String) = store.edit {
        if (url.isBlank()) it.remove(HubKeys.STORE_URL) else it[HubKeys.STORE_URL] = url.trim()
    }

    suspend fun setGithubToken(token: String) {
        tokenMutex.withLock {
            val trimmed = token.trim()
            if (trimmed.isBlank()) {
                secureTokenStore.clear()
            } else {
                secureTokenStore.write(trimmed)
            }
            // Wipe any legacy plaintext copy so the token only ever lives in encrypted storage, and
            // bump a stamp key: DataStore does not observe the encrypted store, so without a real
            // write here a save or clear would emit nothing and `githubToken` would stay stale.
            store.edit { prefs ->
                prefs.remove(HubKeys.GITHUB_TOKEN)
                prefs[HubKeys.GITHUB_TOKEN_STAMP] = System.currentTimeMillis().toString()
            }
        }
    }

    suspend fun setAllowRoot(enabled: Boolean) = store.edit { it[HubKeys.ALLOW_ROOT] = enabled }

    suspend fun setAutoUpdate(enabled: Boolean) = store.edit { it[HubKeys.AUTO_UPDATE] = enabled }

    suspend fun setDeveloperMode(enabled: Boolean) = store.edit { it[HubKeys.DEVELOPER_MODE] = enabled }

    suspend fun setAppLock(scope: AppLockScope) = store.edit { it[HubKeys.APP_LOCK] = scope.name }

    suspend fun setAppLockTimeout(timeout: LockTimeout) =
        store.edit { it[HubKeys.APP_LOCK_TIMEOUT] = timeout.name }

    /** Saves the first-use root answer for one extension, or clears it when [decision] is null. */
    suspend fun setRootConsent(extensionId: String, decision: String?) = store.edit { prefs ->
        val map = decodeConsents(prefs[HubKeys.ROOT_CONSENTS]).toMutableMap()
        val value = decision?.trim()?.lowercase()
        if (value == "allowed" || value == "denied") {
            map[extensionId] = value
        } else {
            map.remove(extensionId)
        }
        if (map.isEmpty()) {
            prefs.remove(HubKeys.ROOT_CONSENTS)
        } else {
            prefs[HubKeys.ROOT_CONSENTS] = json.encodeToString(choicesSerializer, map)
        }
    }

    suspend fun clearRootConsents() = store.edit { it.remove(HubKeys.ROOT_CONSENTS) }

    /** Settings-only backup: never includes the GitHub token, the registry or any log. */
    suspend fun exportBackup(hubVersion: String, now: Long = System.currentTimeMillis()): SettingsBackup {
        val s = current()
        return SettingsBackup(
            exportedAt = now,
            hubVersion = hubVersion,
            theme = s.theme.name,
            palette = s.palette.name,
            themePacks = s.themePacks.mapValues { json.encodeToString(ThemePack.serializer(), it.value) },
            activeThemePackId = s.activeThemePackId,
            backgroundEffects = s.backgroundEffects,
            safeMode = s.safeMode,
            storeUrl = s.storeUrl,
            allowRoot = s.allowRoot,
            autoUpdate = s.autoUpdate,
            advancedMode = s.advancedMode,
            developerMode = s.developerMode,
            appLock = s.appLock.name,
            appLockTimeout = s.appLockTimeout.name,
            cacheAuto = s.cacheAuto,
            cacheLimitMb = s.cacheLimitMb,
            cacheChoices = s.cacheChoices.mapValues { it.value.name },
            pinnedIds = s.pinnedIds,
            homeOrder = s.homeOrder,
            refreshRate = s.refreshRate.name,
            extensionRefreshRates = s.extensionRefreshRates.mapValues { it.value.name },
            showFps = s.showFps,
            rustMode = s.rustMode,
            appAutoCheck = s.appAutoCheck,
            appUpdateNotifications = s.appUpdateNotifications,
            appUpdateBeta = s.appUpdateBeta,
            rootConsents = s.rootConsents,
        )
    }

    /** Applies a validated backup. The token, installed registry and logs are left untouched. */
    suspend fun restoreBackup(backup: SettingsBackup) = store.edit { prefs ->
        val packs = backup.themePacks.mapNotNull { (id, text) ->
            runCatching { id to ThemePacks.parse(text) }.getOrNull()
        }.toMap()
        val activePack = backup.activeThemePackId.takeIf { packs.containsKey(it) }.orEmpty()
        prefs[HubKeys.THEME] = ThemeMode.fromId(backup.theme).name
        prefs[HubKeys.PALETTE] = HubPalette.fromId(backup.palette).name
        if (packs.isEmpty()) prefs.remove(HubKeys.THEME_PACKS) else {
            prefs[HubKeys.THEME_PACKS] = encodeThemePacks(packs, json)
        }
        if (activePack.isEmpty()) prefs.remove(HubKeys.ACTIVE_THEME_PACK) else {
            prefs[HubKeys.ACTIVE_THEME_PACK] = activePack
        }
        prefs[HubKeys.BACKGROUND_EFFECTS] = backup.backgroundEffects
        prefs[HubKeys.SAFE_MODE] = backup.safeMode
        val url = backup.storeUrl.trim()
        if (url.startsWith("https://")) prefs[HubKeys.STORE_URL] = url else prefs.remove(HubKeys.STORE_URL)
        prefs[HubKeys.ALLOW_ROOT] = backup.allowRoot
        prefs[HubKeys.AUTO_UPDATE] = backup.autoUpdate
        prefs[HubKeys.ADVANCED_MODE] = backup.advancedMode
        prefs[HubKeys.DEVELOPER_MODE] = backup.developerMode
        prefs[HubKeys.APP_LOCK] = AppLockScope.fromId(backup.appLock).name
        prefs[HubKeys.APP_LOCK_TIMEOUT] = LockTimeout.fromId(backup.appLockTimeout).name
        prefs[HubKeys.CACHE_AUTO] = backup.cacheAuto
        prefs[HubKeys.CACHE_LIMIT_MB] = CacheLimits.clampMb(backup.cacheLimitMb)
        val choices = backup.cacheChoices.mapValues { CacheBehavior.fromId(it.value) }
            .filterValues { it != CacheBehavior.ASK }
        if (choices.isEmpty()) prefs.remove(HubKeys.CACHE_CHOICES) else {
            prefs[HubKeys.CACHE_CHOICES] = json.encodeToString(
                choicesSerializer,
                choices.mapValues { it.value.name },
            )
        }
        val pinned = backup.pinnedIds.filter { it.isNotBlank() }.distinct()
        if (pinned.isEmpty()) prefs.remove(HubKeys.HOME_PINNED) else {
            prefs[HubKeys.HOME_PINNED] = json.encodeToString(idsSerializer, pinned)
        }
        val order = backup.homeOrder.filter { it.isNotBlank() }.distinct()
        if (order.isEmpty()) prefs.remove(HubKeys.HOME_ORDER) else {
            prefs[HubKeys.HOME_ORDER] = json.encodeToString(idsSerializer, order)
        }
        prefs[HubKeys.REFRESH_RATE] = RefreshRateMode.fromId(backup.refreshRate).name
        val rates = backup.extensionRefreshRates.mapValues { RefreshRateMode.fromId(it.value) }
        if (rates.isEmpty()) prefs.remove(HubKeys.EXTENSION_REFRESH_RATES) else {
            prefs[HubKeys.EXTENSION_REFRESH_RATES] = json.encodeToString(
                choicesSerializer,
                rates.mapValues { it.value.name },
            )
        }
        prefs[HubKeys.SHOW_FPS] = backup.showFps
        prefs[HubKeys.RUST_MODE] = backup.rustMode
        prefs[HubKeys.APP_AUTO_CHECK] = backup.appAutoCheck
        prefs[HubKeys.APP_UPDATE_NOTIFICATIONS] = backup.appUpdateNotifications
        prefs[HubKeys.APP_UPDATE_BETA] = backup.appUpdateBeta
        val consents = backup.rootConsents.filterKeys { it.isNotBlank() }
            .mapValues { it.value.trim().lowercase() }
            .filterValues { it == "allowed" || it == "denied" }
        if (consents.isEmpty()) prefs.remove(HubKeys.ROOT_CONSENTS) else {
            prefs[HubKeys.ROOT_CONSENTS] = json.encodeToString(choicesSerializer, consents)
        }
    }

    suspend fun setAdvancedMode(enabled: Boolean) = store.edit { it[HubKeys.ADVANCED_MODE] = enabled }

    suspend fun setCacheAuto(enabled: Boolean) = store.edit { it[HubKeys.CACHE_AUTO] = enabled }

    suspend fun setRefreshRate(mode: RefreshRateMode) =
        store.edit { it[HubKeys.REFRESH_RATE] = mode.name }

    suspend fun setShowFps(enabled: Boolean) = store.edit { it[HubKeys.SHOW_FPS] = enabled }
    suspend fun setRustMode(enabled: Boolean) = store.edit { it[HubKeys.RUST_MODE] = enabled }

    /**
     * Saves one extension's own refresh rate, or removes the override when [mode] is null so the
     * extension follows the global setting again.
     */
    suspend fun setExtensionRefreshRate(extensionId: String, mode: RefreshRateMode?) = store.edit { prefs ->
        val rates = decodeRates(prefs[HubKeys.EXTENSION_REFRESH_RATES]).toMutableMap()
        if (mode == null) rates.remove(extensionId) else rates[extensionId] = mode
        if (rates.isEmpty()) {
            prefs.remove(HubKeys.EXTENSION_REFRESH_RATES)
        } else {
            prefs[HubKeys.EXTENSION_REFRESH_RATES] = json.encodeToString(
                choicesSerializer,
                rates.mapValues { it.value.name },
            )
        }
    }

    suspend fun setCacheLimitMb(mb: Int) =
        store.edit { it[HubKeys.CACHE_LIMIT_MB] = CacheLimits.clampMb(mb) }

    /**
     * Saves what to do when leaving one extension. ASK is the default, so it is stored by
     * removing the key instead of writing it.
     */
    suspend fun setCacheChoice(extensionId: String, behavior: CacheBehavior) = store.edit { prefs ->
        val choices = decodeChoices(prefs[HubKeys.CACHE_CHOICES]).toMutableMap()
        if (behavior == CacheBehavior.ASK) choices.remove(extensionId) else choices[extensionId] = behavior
        if (choices.isEmpty()) {
            prefs.remove(HubKeys.CACHE_CHOICES)
        } else {
            prefs[HubKeys.CACHE_CHOICES] = json.encodeToString(
                choicesSerializer,
                choices.mapValues { it.value.name },
            )
        }
    }

    /** Pins or unpins one extension without disturbing the rest of the pin list. */
    suspend fun setHomePinned(extensionId: String, pinned: Boolean) = store.edit { prefs ->
        val ids = HomeOrder.togglePin(decodeIds(prefs[HubKeys.HOME_PINNED]), extensionId, pinned)
        if (ids.isEmpty()) {
            prefs.remove(HubKeys.HOME_PINNED)
        } else {
            prefs[HubKeys.HOME_PINNED] = json.encodeToString(idsSerializer, ids)
        }
    }

    /** Saves the Home tile order. An empty list removes the key and falls back to names. */
    suspend fun setHomeOrder(ids: List<String>) = store.edit { prefs ->
        if (ids.isEmpty()) {
            prefs.remove(HubKeys.HOME_ORDER)
        } else {
            prefs[HubKeys.HOME_ORDER] = json.encodeToString(idsSerializer, ids)
        }
    }

    /** When the last automatic update check finished, `0` when it never ran. */
    suspend fun lastAutoUpdate(): Long = store.data.first()[HubKeys.AUTO_UPDATE_AT] ?: 0L

    suspend fun setLastAutoUpdate(timestamp: Long) = store.edit { it[HubKeys.AUTO_UPDATE_AT] = timestamp }

    suspend fun setAppAutoCheck(enabled: Boolean) = store.edit { it[HubKeys.APP_AUTO_CHECK] = enabled }

    suspend fun setAppUpdateNotifications(enabled: Boolean) =
        store.edit { it[HubKeys.APP_UPDATE_NOTIFICATIONS] = enabled }

    suspend fun setAppUpdateBeta(enabled: Boolean) =
        store.edit { it[HubKeys.APP_UPDATE_BETA] = enabled }

    /** When Hub last checked its own releases, `0` when it never ran. */
    suspend fun setRootLastGranted(granted: Boolean) =
        store.edit { it[HubKeys.ROOT_LAST_GRANTED] = granted }

    suspend fun setAppNotifiedVersion(version: String) = store.edit { it[HubKeys.APP_NOTIFIED_VERSION] = version }

    suspend fun lastAppUpdateCheck(): Long = store.data.first()[HubKeys.APP_UPDATE_CHECK_AT] ?: 0L

    suspend fun setLastAppUpdateCheck(timestamp: Long) =
        store.edit { it[HubKeys.APP_UPDATE_CHECK_AT] = timestamp }

    suspend fun isBundledSeeded(): Boolean = store.data.first()[HubKeys.BUNDLED_SEEDED] ?: false

    suspend fun setBundledSeeded(seeded: Boolean) = store.edit { it[HubKeys.BUNDLED_SEEDED] = seeded }

    /**
     * Bundled extension ids that were already offered on an earlier launch. A missing id is a new
     * bundled extension and is installed once even after first-run seeding; an id listed here was
     * removed by the user and stays removed until "Restore bundled samples".
     */
    suspend fun bundledSeededIds(): Set<String> {
        val prefs = store.data.first()
        val raw = prefs[HubKeys.BUNDLED_SEEDED_IDS]
        if (raw != null) return decodeIds(raw).toSet()
        // Older installs only stored a yes/no seeding flag: the two original samples were offered.
        return if (prefs[HubKeys.BUNDLED_SEEDED] == true) LEGACY_BUNDLED_IDS else emptySet()
    }

    suspend fun setBundledSeededIds(ids: Set<String>) = store.edit { prefs ->
        prefs[HubKeys.BUNDLED_SEEDED_IDS] = json.encodeToString(idsSerializer, ids.toList().sorted())
    }

    private fun decodeIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString(idsSerializer, raw).filter { it.isNotBlank() }.distinct()
        } catch (_: Exception) {
            emptyList() // A broken saved order must never stop Hub from starting.
        }
    }

    private fun decodeRates(raw: String?): Map<String, RefreshRateMode> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString(choicesSerializer, raw)
                .mapValues { RefreshRateMode.fromId(it.value) }
        } catch (_: Exception) {
            emptyMap() // A broken value must never stop Hub from starting.
        }
    }

    private fun decodeConsents(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString(choicesSerializer, raw)
                .filterKeys { it.isNotBlank() }
                .filterValues { it == "allowed" || it == "denied" }
        } catch (_: Exception) {
            emptyMap() // A broken consent map must never stop Hub from starting.
        }
    }

    private fun decodeChoices(raw: String?): Map<String, CacheBehavior> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString(choicesSerializer, raw)
                .mapValues { CacheBehavior.fromId(it.value) }
                .filterValues { it != CacheBehavior.ASK }
        } catch (_: Exception) {
            emptyMap() // A broken value must never stop Hub from starting.
        }
    }
}

/**
 * Whether the legacy plaintext token may be deleted after a migration attempt: only when the
 * encrypted write succeeded and reading it back returns exactly what was written.
 */
internal fun canDropLegacyToken(writeSucceeded: Boolean, readBack: String, token: String): Boolean =
    writeSucceeded && readBack == token
