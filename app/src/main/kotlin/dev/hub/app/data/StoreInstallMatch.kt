package dev.hub.app.data

/**
 * Which installed record a Store entry should update, if any.
 *
 * `store.json`'s `id` is optional (the Store resolves the real id from the release manifest), so
 * an entry can legitimately omit it. The install flow then has to find the installed extension by
 * its repository instead: without that, Hub refuses the install with "an extension with the id …
 * is already installed. Uninstall it first", which dead-ends every id-less Store entry.
 *
 * The match is deliberately narrow:
 * - a supplied [StoreEntry.id] must match that id, and nothing else;
 * - an id-less entry matches only an installed extension from the same `owner/repo`.
 *
 * A record for a different repository is never returned, so a Store entry cannot silently update
 * an unrelated extension that happens to publish the same id.
 */
object StoreInstallMatch {

    fun installedFor(entry: StoreEntry, installed: List<InstalledExtension>): InstalledExtension? {
        val id = entry.id.trim()
        if (id.isNotEmpty()) return installed.firstOrNull { it.id == id }

        val repo = entry.repo.trim()
        if (repo.isEmpty()) return null
        return installed.firstOrNull { it.repo?.equals(repo, ignoreCase = true) == true }
    }

    /** True when this installed record is Hub's own built-in copy, not a repo or local install. */
    fun isBundled(extension: InstalledExtension): Boolean = extension.repo == null && !extension.local

    /**
     * Button label for a Store extension card. An id has one installed record, so a built-in copy
     * is replaced in place by the publisher's signed release instead of sitting beside it.
     */
    fun actionLabel(installed: InstalledExtension?): String = when {
        installed == null -> "Install"
        isBundled(installed) -> "Get from Store"
        installed.local -> "Install release"
        else -> "Reinstall"
    }

    /** Explains where the installed copy came from, shown under the Store card's button. */
    fun sourceNote(installed: InstalledExtension?): String? = when {
        installed == null -> null
        isBundled(installed) -> "Built into Hub. Installing from the Store replaces this built-in copy with the publisher's signed release and pins that publisher key."
        installed.local -> "Installed from a local file. Installing this release replaces it with the publisher's signed build."
        else -> "Installed from this repository."
    }
}
