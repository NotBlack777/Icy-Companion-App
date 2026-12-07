package dev.hub.app.data

/** How much disk one extension uses, split so "Clear data" and "Clear cache" are honest. */
data class StorageUsage(
    val dataBytes: Long = 0L,
    val cacheBytes: Long = 0L,
) {
    val totalBytes: Long get() = dataBytes + cacheBytes
}

/** The per-extension rows, biggest first, then by id so the order never wobbles. */
fun storageRows(usages: Map<String, StorageUsage>): List<Pair<String, StorageUsage>> =
    usages.toList().sortedWith(
        compareByDescending<Pair<String, StorageUsage>> { it.second.totalBytes }.thenBy { it.first },
    )
