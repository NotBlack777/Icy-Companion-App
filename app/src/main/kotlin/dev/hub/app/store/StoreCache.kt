package dev.hub.app.store

import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A tiny on-disk cache for the store catalog JSON, keyed by the URL it came from.
 *
 * The first line of the cache file is the source URL; everything after it is the raw store
 * JSON. A URL mismatch (for example after the user changes the store URL in Settings) makes
 * the cache unreadable, so a stale catalog from a previous source is never shown.
 */
class StoreCache(private val cacheFile: File) {

    /** Returns the cached body when it was saved for [url], otherwise null. */
    suspend fun read(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            if (!cacheFile.exists()) return@runCatching null
            val raw = cacheFile.readText()
            val separator = raw.indexOf('\n')
            if (separator < 0) return@runCatching null
            if (raw.substring(0, separator) != url) return@runCatching null
            raw.substring(separator + 1)
        }.getOrNull()
    }

    /** Best-effort write; a failure to cache must never break a successful load. */
    suspend fun write(url: String, body: String) = withContext(Dispatchers.IO) {
        runCatching {
            cacheFile.parentFile?.mkdirs()
            cacheFile.writeText("$url\n$body")
        }
    }
}
