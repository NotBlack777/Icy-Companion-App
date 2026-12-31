package dev.hub.app.ui.settings

import dev.hub.app.data.AppLockScope
import dev.hub.app.data.CacheBehavior
import dev.hub.app.data.HubPalette
import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.LockTimeout
import dev.hub.app.data.RefreshRateMode
import dev.hub.app.data.ThemeMode
import dev.hub.app.theme.ThemePack

/**
 * Every callback the Settings screens can trigger, kept in one object so the category pages do
 * not have to pass twenty lambdas down three levels.
 */
class SettingsActions(
    val theme: (ThemeMode) -> Unit,
    val palette: (HubPalette) -> Unit,
    /** Applies an installed theme pack by id; blank goes back to the built-in palette. */
    val themePack: (String) -> Unit,
    /** Clears the applied pack and returns the palette, theme mode and tokens to defaults. */
    val resetTheme: () -> Unit,
    val removeThemePack: (String) -> Unit,
    val backgroundEffects: (Boolean) -> Unit,
    /** Validates and saves an in-app theme customizer draft as the applied theme. */
    val saveCustomTheme: (ThemePack) -> Unit,
    val autoUpdate: (Boolean) -> Unit,
    val appAutoCheck: (Boolean) -> Unit,
    val appUpdateNotifications: (Boolean) -> Unit,
    /** Also check pre-releases (beta and debug builds) for Hub updates. */
    val appUpdateBeta: (Boolean) -> Unit,
    val checkAppUpdate: () -> Unit,
    val downloadAppUpdate: () -> Unit,
    val cancelAppDownload: () -> Unit,
    val installAppUpdate: () -> Unit,
    val safeMode: (Boolean) -> Unit,
    val allowRoot: (Boolean) -> Unit,
    val developerMode: (Boolean) -> Unit,
    val refreshRate: (RefreshRateMode) -> Unit,
    val showFps: (Boolean) -> Unit,
    val rustMode: (Boolean) -> Unit,
    val cacheAuto: (Boolean) -> Unit,
    val cacheLimit: (Int) -> Unit,
    val cacheChoice: (String, CacheBehavior) -> Unit,
    val removeCached: (String, String) -> Unit,
    val clearCached: () -> Unit,
    val storeUrl: (String) -> Unit,
    val githubToken: (String) -> Unit,
    val clearCache: () -> Unit,
    val restoreSamples: () -> Unit,
    /** Runs one `su -c id` so the superuser app can show its request. */
    val checkRoot: () -> Unit,
    val cancelRootCheck: () -> Unit,
    val clearRootLog: () -> Unit,
    val managePermissions: (InstalledExtension) -> Unit,
    val uninstall: (InstalledExtension) -> Unit,
    val open: (InstalledExtension) -> Unit,
    val refreshStorage: () -> Unit,
    /** Deletes one extension's saved data and cache; the extension stays installed. */
    val clearExtensionData: (InstalledExtension) -> Unit,
    /** Deletes only one extension's cached files. */
    val clearExtensionCache: (InstalledExtension) -> Unit,
    /** Chooses when Hub asks for the phone's lock. */
    val appLock: (AppLockScope) -> Unit,
    /** Chooses when Hub asks for the lock again after leaving it. */
    val lockTimeout: (LockTimeout) -> Unit,
    /** Encrypts a settings-only backup; the callback gets the text to save. */
    val createBackup: (String, (Result<String>) -> Unit) -> Unit,
    /** Decrypts and applies a backup file; the callback gets true on success. */
    val restoreBackup: (String, String, (Boolean) -> Unit) -> Unit,
    /** Opens the UI check screen with the report. */
    val openUiCheck: () -> Unit,
    /**
     * The panic switch: closes every cached session, turns off Allow root and revokes every
     * extension permission, without uninstalling anything.
     */
    val panicSwitch: () -> Unit,
    /** Reveals or hides the Advanced page and the power-user switches. */
    val advancedMode: (Boolean) -> Unit,
    /** Opens the benchmark screen used for Rust-mode baseline numbers. */
    val openBenchmark: () -> Unit,
)
