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
}
