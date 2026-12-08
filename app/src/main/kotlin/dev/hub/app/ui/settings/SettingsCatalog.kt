package dev.hub.app.ui.settings

/**
 * The categories on the Settings tab. Each one opens its own page, so the tab itself stays a
 * short list instead of one long scrolling page.
 */
enum class SettingsCategory(val title: String, val subtitle: String) {
    APPEARANCE("Appearance", "Theme, palette, theme packs, ambient background"),
    DISPLAY("Display", "Refresh rate, FPS counter"),
    CACHE("Cache", "Memory limit, cached extensions, behavior"),
    NETWORK("Network and storage", "Store URL, GitHub token, storage"),
    EXTENSIONS("Extensions and security", "Installed, updates, safe mode, root"),
    PERMISSIONS("Permissions", "Grant or revoke what each extension can use"),
    SECURITY("Security", "Panic switch: drop access and cached sessions at once"),
    UPDATER("Updater", "Current version, automatic checks, notifications"),
    ABOUT("About", "Version, plugin SDK, how plugins run"),
    ;

    companion object {
        fun fromId(id: String?): SettingsCategory? = entries.firstOrNull { it.name == id }
    }
}

/** One individual setting, used by the category pages and by the search box. */
data class SettingEntry(
    val id: String,
    val category: SettingsCategory,
    val title: String,
    /** Extra words the search should match ("hz", "memory", "token"), never shown. */
    val keywords: String = "",
)

/**
 * The full list of settings, in the order each category page draws them.
 *
 * The pages render one card per entry in this order, which is also what lets the search box jump
 * to a setting: the entry's position here is the position in the list. Adding a setting means
 * adding it here, or it will not be searchable.
 */
object SettingsCatalog {

    val entries: List<SettingEntry> = listOf(
        SettingEntry("appearance.theme", SettingsCategory.APPEARANCE, "Theme", "system light dark mode"),
        SettingEntry("appearance.palette", SettingsCategory.APPEARANCE, "Palette", "accent colors aurora sunset violet ocean"),
        SettingEntry("appearance.theme-packs", SettingsCategory.APPEARANCE, "Theme packs", "themes store install apply remove colors"),
        SettingEntry("appearance.backdrop", SettingsCategory.APPEARANCE, "Ambient background", "glow battery effects"),

        SettingEntry("display.refresh", SettingsCategory.DISPLAY, "Refresh rate", "hz 60 90 120 smooth frames"),
        SettingEntry("display.fps", SettingsCategory.DISPLAY, "Show FPS counter", "frames overlay diagnostics"),

        SettingEntry("cache.auto", SettingsCategory.CACHE, "Automatic cache limit", "auto memory free ram"),
        SettingEntry("cache.limit", SettingsCategory.CACHE, "Memory allocation", "cache size limit memory mb slider"),
        SettingEntry("cache.entries", SettingsCategory.CACHE, "Cached extensions", "memory remove clear all"),
        SettingEntry("cache.behavior", SettingsCategory.CACHE, "Cache behavior per extension", "ask always never keep"),

        SettingEntry("network.store-url", SettingsCategory.NETWORK, "Store URL", "store json link network"),
        SettingEntry("network.token", SettingsCategory.NETWORK, "GitHub token", "token requests api rate limit"),
        SettingEntry("network.storage", SettingsCategory.NETWORK, "Storage used", "disk space clear cache"),

        SettingEntry("extensions.autoupdate", SettingsCategory.EXTENSIONS, "Auto-update extensions", "updates github start"),
        SettingEntry("extensions.installed", SettingsCategory.EXTENSIONS, "Installed extensions", "uninstall open enable disable"),
        SettingEntry("extensions.restore", SettingsCategory.EXTENSIONS, "Restore bundled samples", "compass 2048 reinstall"),
        SettingEntry("security.panic", SettingsCategory.SECURITY, "Panic switch", "disable all permissions root drop cache emergency"),

        SettingEntry("security.safe-mode", SettingsCategory.EXTENSIONS, "Safe mode", "stop extensions broken"),
        SettingEntry("security.root", SettingsCategory.EXTENSIONS, "Allow extensions to use root", "superuser su permission"),
        SettingEntry("security.root-status", SettingsCategory.EXTENSIONS, "Root status", "su check recheck"),
        SettingEntry("security.root-log", SettingsCategory.EXTENSIONS, "Root audit log", "commands history"),
        SettingEntry("security.developer", SettingsCategory.EXTENSIONS, "Developer mode", "unsigned local installs testing"),
        SettingEntry("security.lock", SettingsCategory.EXTENSIONS, "Lock Hub", "pin biometric lock screen security privacy"),

        SettingEntry("permissions.manage", SettingsCategory.PERMISSIONS, "Extension permissions", "grant allow revoke camera microphone location notifications sensors root access"),

        SettingEntry("updater.version", SettingsCategory.UPDATER, "Current version", "installed build release version code"),
        SettingEntry("updater.auto", SettingsCategory.UPDATER, "Automatically check for updates", "daily startup release github"),
        SettingEntry("updater.notifications", SettingsCategory.UPDATER, "Enable update notifications", "notify alert permission"),
        SettingEntry("updater.check", SettingsCategory.UPDATER, "Check for updates", "download latest release github"),

        SettingEntry("about.version", SettingsCategory.ABOUT, "Hub version", "version sdk api level about"),
        SettingEntry("about.plugins", SettingsCategory.ABOUT, "How plugins run", "dexclassloader sandbox security"),
        SettingEntry("about.diagnostics", SettingsCategory.ABOUT, "Share diagnostics", "crash logs export share save file"),
    )

    fun inCategory(category: SettingsCategory): List<SettingEntry> =
        entries.filter { it.category == category }

    /**
     * Settings matching every word of [query], best matches first. An empty query matches
     * nothing: that is when the category list is shown instead.
     */
    fun search(query: String, limit: Int = 15): List<SettingEntry> {
        val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return entries
            .mapNotNull { entry ->
                val title = entry.title.lowercase()
                val haystack = "$title ${entry.category.title.lowercase()} ${entry.keywords.lowercase()}"
                if (!words.all { haystack.contains(it) }) return@mapNotNull null
                val score = when {
                    title == words.joinToString(" ") -> 3
                    title.startsWith(words.first()) -> 2
                    title.contains(words.first()) -> 1
                    else -> 0
                }
                entry to score
            }
            // sortedByDescending is stable, so equal scores keep the catalog order.
            .sortedByDescending { it.second }
            .map { it.first }
            .take(limit)
    }
}
