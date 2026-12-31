package dev.hub.app.ui.settings

/**
 * The categories on the Settings tab. Each one opens its own page, so the tab itself stays a
 * short list instead of one long scrolling page. Each setting lives in exactly one category (plus
 * the Advanced page when Advanced mode is on), and each category page is split into sub-groups so
 * related switches sit together instead of forming one long list.
 */
enum class SettingsCategory(val title: String, val subtitle: String) {
    APPEARANCE("Appearance", "Theme, palette, theme packs, background effects"),
    DISPLAY("Display", "Refresh rate, FPS counter"),
    CACHE("Cache", "Memory limit, cached extensions, cache behavior"),
    NETWORK("Network and storage", "Store URL, GitHub token, storage"),
    EXTENSIONS("Extensions", "Installed extensions, updates, permissions, safe mode, testing"),
    SECURITY("Security", "App lock, panic switch, root access"),
    UPDATER("Updater", "Version, automatic checks, beta builds, notifications"),
    ADVANCED("Advanced", "Power-user switches, all in one place"),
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
    /** Sub-heading inside the category page; settings with the same group sit together. */
    val group: String,
    /** Extra words the search should match ("hz", "memory", "token"), never shown. */
    val keywords: String = "",
    /** Hidden unless Advanced mode is on; the Advanced page collects all of these. */
    val advanced: Boolean = false,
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
        SettingEntry("appearance.theme", SettingsCategory.APPEARANCE, "Theme", "Theme", "system light dark mode"),
        SettingEntry("appearance.palette", SettingsCategory.APPEARANCE, "Palette", "Theme", "accent colors aurora sunset violet ocean"),
        SettingEntry("appearance.theme-packs", SettingsCategory.APPEARANCE, "Theme packs", "Theme", "themes store install apply remove colors reset"),
        SettingEntry("appearance.custom", SettingsCategory.APPEARANCE, "Customize theme", "Theme", "custom theme builder colors fonts corners spacing size effects background aurora snow rain stars particles matrix grid"),
        SettingEntry("appearance.backdrop", SettingsCategory.APPEARANCE, "Ambient background", "Background", "glow battery effects snow rain stars particles matrix grid aurora bubbles waves"),

        SettingEntry("display.refresh", SettingsCategory.DISPLAY, "Refresh rate", "Screen", "hz 60 90 120 smooth frames"),
        SettingEntry("display.fps", SettingsCategory.DISPLAY, "Show FPS counter", "Screen", "frames overlay diagnostics", advanced = true),

        SettingEntry("cache.auto", SettingsCategory.CACHE, "Automatic cache limit", "Memory", "auto memory free ram"),
        SettingEntry("cache.limit", SettingsCategory.CACHE, "Memory allocation", "Memory", "cache size limit memory mb slider", advanced = true),
        SettingEntry("cache.entries", SettingsCategory.CACHE, "Cached extensions", "Cached extensions", "memory remove clear all"),
        SettingEntry("cache.behavior", SettingsCategory.CACHE, "Cache behavior per extension", "Cached extensions", "ask always never keep", advanced = true),

        SettingEntry("network.store-url", SettingsCategory.NETWORK, "Store URL", "Store", "store json link network", advanced = true),
        SettingEntry("network.token", SettingsCategory.NETWORK, "GitHub token", "GitHub", "token requests api rate limit", advanced = true),
        SettingEntry("network.storage", SettingsCategory.NETWORK, "Storage used", "Storage", "disk space clear cache"),

        SettingEntry("extensions.autoupdate", SettingsCategory.EXTENSIONS, "Auto-update extensions", "Updates", "updates github start"),
        SettingEntry("extensions.installed", SettingsCategory.EXTENSIONS, "Installed extensions", "Installed", "uninstall open enable disable"),
        SettingEntry("extensions.restore", SettingsCategory.EXTENSIONS, "Restore bundled samples", "Installed", "compass 2048 reinstall built-in"),
        SettingEntry("permissions.manage", SettingsCategory.EXTENSIONS, "Extension permissions", "Permissions", "grant allow revoke camera microphone location notifications sensors root access"),
        SettingEntry("security.safe-mode", SettingsCategory.EXTENSIONS, "Safe mode", "Troubleshooting", "stop extensions broken"),
        SettingEntry("security.developer", SettingsCategory.EXTENSIONS, "Developer mode", "Testing", "unsigned local installs testing", advanced = true),

        SettingEntry("security.lock", SettingsCategory.SECURITY, "Lock Hub", "Protection", "pin biometric lock screen privacy"),
        SettingEntry("security.lock-timeout", SettingsCategory.SECURITY, "Lock again after leaving", "Protection", "lock timeout background away minutes"),
        SettingEntry("security.backup", SettingsCategory.SECURITY, "Backup and restore", "Backup", "backup restore export import passphrase settings file"),
        SettingEntry("security.panic", SettingsCategory.SECURITY, "Panic switch", "Protection", "disable all permissions root drop cache emergency"),
        SettingEntry("security.root", SettingsCategory.SECURITY, "Allow extensions to use root", "Root access", "superuser su permission"),
        SettingEntry("security.root-status", SettingsCategory.SECURITY, "Root status", "Root access", "su check recheck"),
        SettingEntry("security.root-log", SettingsCategory.SECURITY, "Root audit log", "Root access", "commands history", advanced = true),

        SettingEntry("updater.version", SettingsCategory.UPDATER, "Current version", "Version", "installed build release version code"),
        SettingEntry("updater.auto", SettingsCategory.UPDATER, "Automatically check for updates", "Automatic checks", "daily startup release github"),
        SettingEntry("updater.notifications", SettingsCategory.UPDATER, "Enable update notifications", "Automatic checks", "notify alert permission"),
        SettingEntry("updater.beta", SettingsCategory.UPDATER, "Include beta and debug builds", "Automatic checks", "beta prerelease alpha debug test build channel"),
        SettingEntry("updater.check", SettingsCategory.UPDATER, "Check for updates", "Check now", "download latest release github"),

        SettingEntry("about.version", SettingsCategory.ABOUT, "Hub version", "About", "version sdk api level about"),
        SettingEntry("about.plugins", SettingsCategory.ABOUT, "How plugins run", "About", "dexclassloader sandbox security"),
        SettingEntry("advanced.mode", SettingsCategory.ABOUT, "Advanced mode", "Advanced mode", "power user developer options unhide"),
        SettingEntry("about.uicheck", SettingsCategory.ABOUT, "Check UI", "About", "ui layout bugs report look design font contrast accessibility benchmark check", advanced = false),
        SettingEntry("about.diagnostics", SettingsCategory.ABOUT, "Share diagnostics", "Advanced", "crash logs export share save file", advanced = true),
        SettingEntry("about.benchmarks", SettingsCategory.ABOUT, "Run benchmarks", "Advanced", "performance startup frame jank store search hash effects rust", advanced = true),
        SettingEntry("security.rust-mode", SettingsCategory.ADVANCED, "Rust mode", "Advanced", "rust performance native speed benchmark", advanced = true),
    )

    /** The categories the Settings tab lists. Advanced is hidden until Advanced mode is on. */
    fun visibleCategories(advancedMode: Boolean): List<SettingsCategory> =
        SettingsCategory.entries.filter { it != SettingsCategory.ADVANCED || advancedMode }

    /**
     * The cards one page draws. The Advanced page collects every advanced entry from every
     * category, and an advanced entry appears there only: a switch has one home, never two.
     */
    @Suppress("UNUSED_PARAMETER")
    fun inCategory(category: SettingsCategory, advancedMode: Boolean = false): List<SettingEntry> =
        if (category == SettingsCategory.ADVANCED) {
            entries.filter { it.advanced }
        } else {
            entries.filter { it.category == category && !it.advanced }
        }

    /**
     * The section heading shown above [entry] on [page]. Normal pages use the entry's own group;
     * the Advanced page groups the collected entries by the category they belong to.
     */
    fun groupFor(entry: SettingEntry, page: SettingsCategory): String =
        if (page == SettingsCategory.ADVANCED) entry.category.title else entry.group

    /** Rows to draw on one category page: a heading when the group changes, then the setting. */
    data class Row(val entry: SettingEntry, val heading: String?)

    fun rows(category: SettingsCategory, advancedMode: Boolean = false): List<Row> {
        val list = inCategory(category, advancedMode)
        var lastGroup: String? = null
        return list.map { entry ->
            val group = groupFor(entry, category)
            val heading = if (group != lastGroup) group.also { lastGroup = it } else null
            Row(entry, heading)
        }
    }

    /**
     * Settings matching every word of [query], best matches first. An empty query matches
     * nothing: that is when the category list is shown instead.
     */
    fun search(query: String, limit: Int = 15, advancedMode: Boolean = false): List<SettingEntry> {
        val words = query.trim().lowercase().split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return entries
            .filter { advancedMode || !it.advanced }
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
