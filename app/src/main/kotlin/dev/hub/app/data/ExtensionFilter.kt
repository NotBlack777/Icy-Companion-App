package dev.hub.app.data

/**
 * The filter chips above the home grid. Combining one with the search box is what the screen
 * actually needs, so both live here where they can be tested without a device.
 */
enum class ExtensionFilter(val label: String, val emptyMessage: String) {
    ALL("All", "No extensions yet."),
    CACHED("Cached", "Nothing is cached. Leaving an extension with a cache choice of Always keeps it here."),
    UPDATES("Updates", "No updates are waiting."),
    ROOT("Root", "No extension has root access. Approve it on the extension's permissions page."),
    DISABLED("Disabled", "No extension is disabled.");

    /** True when [extension] belongs in this filter. */
    fun accepts(extension: InstalledExtension, cachedIds: Set<String>): Boolean = when (this) {
        ALL -> true
        CACHED -> extension.id in cachedIds
        UPDATES -> extension.updateAvailable
        // Approved, not merely declared: the chip shows what can really run as root now.
        ROOT -> extension.permissions.any { it.trim().equals("root", ignoreCase = true) }
        DISABLED -> !extension.enabled
    }

    companion object {
        fun fromId(id: String?): ExtensionFilter = entries.firstOrNull { it.name == id } ?: ALL

        /** Matches the name, the id, the author and the description; a blank query matches all. */
        fun matches(extension: InstalledExtension, query: String): Boolean {
            val needle = query.trim()
            if (needle.isEmpty()) return true
            return extension.name.contains(needle, ignoreCase = true) ||
                extension.id.contains(needle, ignoreCase = true) ||
                extension.author.contains(needle, ignoreCase = true) ||
                extension.description.contains(needle, ignoreCase = true)
        }

        /** The grid contents: filter first, then search, so counts match what the chip promises. */
        fun apply(
            extensions: List<InstalledExtension>,
            query: String,
            filter: ExtensionFilter,
            cachedIds: Set<String>,
        ): List<InstalledExtension> = extensions.filter { filter.accepts(it, cachedIds) && matches(it, query) }

        /** How many extensions the chip would show, ignoring the search box. */
        fun count(extensions: List<InstalledExtension>, filter: ExtensionFilter, cachedIds: Set<String>): Int =
            extensions.count { filter.accepts(it, cachedIds) }
    }
}
