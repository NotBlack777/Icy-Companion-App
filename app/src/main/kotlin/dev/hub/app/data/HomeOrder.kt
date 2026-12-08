package dev.hub.app.data

/**
 * The Home grid's order. Pinned extensions come first, then the order the user dragged tiles
 * into, then anything still unplaced (a new install) by name. Ids that are no longer installed or
 * no longer saved are ignored, so a stale list can never hide an extension.
 */
object HomeOrder {

    fun arrange(
        extensions: List<InstalledExtension>,
        pinnedIds: List<String>,
        orderIds: List<String>,
    ): List<InstalledExtension> {
        // Pinned tiles follow their own pin order, then the dragged order, then the name.
        val pinRank = pinnedIds.withIndex().associate { (index, id) -> id to index }
        val rank = orderIds.withIndex().associate { (index, id) -> id to index }
        return extensions.sortedWith(
            compareBy<InstalledExtension>(
                { if (it.id in pinRank) 0 else 1 },
                { pinRank[it.id] ?: rank[it.id] ?: Int.MAX_VALUE },
                { it.name.lowercase() },
            ),
        )
    }

    /** Moves one id to [to]. An out-of-range index leaves the list unchanged. */
    fun move(ids: List<String>, from: Int, to: Int): List<String> {
        if (from == to || from !in ids.indices || to !in ids.indices) return ids
        val next = ids.toMutableList()
        next.add(to, next.removeAt(from))
        return next
    }

    /** Adds or removes the pin without disturbing the order of the other ids. */
    fun togglePin(pinnedIds: List<String>, id: String, pinned: Boolean): List<String> =
        if (pinned) {
            if (id in pinnedIds) pinnedIds else pinnedIds + id
        } else {
            pinnedIds - id
        }
}
