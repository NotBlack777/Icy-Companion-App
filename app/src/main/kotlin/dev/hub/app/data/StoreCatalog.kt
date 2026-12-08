package dev.hub.app.data

/** How the Store list is ordered. */
enum class StoreSort(val label: String) {
    NAME("Name"),
    NEWEST("Newest"),
    UPDATED("Recently updated");

    companion object {
        fun fromId(id: String?): StoreSort = entries.firstOrNull { it.name == id } ?: NAME
    }
}

/**
 * The Store's search and sort, kept here so the screen stays a thin view and the rules can be
 * tested without a device. `releaseDates` holds each repository's latest release date (ISO-8601
 * as GitHub sends it); an entry without one sorts last for the date orders and never crashes.
 */
object StoreCatalog {

    /** Matches the name, author, repository and description; a blank query matches all. */
    fun matches(entry: StoreEntry, query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return entry.name.contains(needle, ignoreCase = true) ||
            entry.author.contains(needle, ignoreCase = true) ||
            entry.repo.contains(needle, ignoreCase = true) ||
            entry.description.contains(needle, ignoreCase = true)
    }

    fun arrange(
        entries: List<StoreEntry>,
        query: String,
        sort: StoreSort,
        releaseDates: Map<String, String?> = emptyMap(),
    ): List<StoreEntry> {
        val byName = compareBy(String.CASE_INSENSITIVE_ORDER) { entry: StoreEntry -> entry.name }
        val matched = entries.filter { matches(it, query) }
        return when (sort) {
            StoreSort.NAME -> matched.sortedWith(byName)
            // ISO-8601 strings compare correctly as text, so no date parsing is needed. Missing
            // dates sort last, and equal dates fall back to the name so the order is stable.
            // "Newest" prefers the date the curator added the entry and falls back to the release
            // date, so older catalogs still sort sensibly.
            StoreSort.NEWEST -> matched.sortedWith(
                compareByDescending<StoreEntry> {
                    it.addedAt.ifBlank { releaseDates[it.repo.trim()] ?: "" }
                }.then(byName),
            )
            StoreSort.UPDATED -> matched.sortedWith(
                compareByDescending<StoreEntry> { releaseDates[it.repo.trim()] ?: "" }.then(byName),
            )
        }
    }
}
