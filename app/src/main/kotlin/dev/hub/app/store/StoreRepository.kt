package dev.hub.app.store

import dev.hub.app.data.SettingsRepository
import dev.hub.app.data.StoreIndex
import dev.hub.app.github.GitHubClient
import dev.hub.app.github.HubException
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One loaded store list, and whether it came from the last saved copy instead of the network. */
data class StoreLoad(val index: StoreIndex, val fromCache: Boolean = false)

/** The saved copy of the last valid store list, tied to the URL that produced it. */
@Serializable
data class CachedStore(val url: String, val savedAt: Long, val text: String = "")

/** Pure encode/decode for the offline store copy, so it can be tested on a plain JVM. */
object StoreCache {
    private val json = Json { ignoreUnknownKeys = true }

    fun encode(url: String, text: String, savedAt: Long): String =
        json.encodeToString(CachedStore.serializer(), CachedStore(url, savedAt, text))

    /** Returns the saved store text only when it was saved for the same [url]. */
    fun decode(raw: String?, url: String): String? {
        if (raw.isNullOrBlank()) return null
        val cached = try {
            json.decodeFromString(CachedStore.serializer(), raw)
        } catch (_: Exception) {
            return null
        }
        return cached.text.takeIf { cached.url == url && it.isNotBlank() }
    }
}

/** Loads the curated store JSON that lives in the repository the user edits. */
class StoreRepository(
    private val github: GitHubClient,
    private val settings: SettingsRepository,
    private val json: Json,
    private val cacheFile: File? = null,
) {

    /**
     * Tries the network first and saves every valid answer. When the network or the file fails,
     * the last valid list for the same URL is returned with [StoreLoad.fromCache] set, so the
     * Store still opens without a connection.
     */
    suspend fun load(): StoreLoad = withContext(Dispatchers.IO) {
        val url = settings.current().storeUrl
        val failure: HubException
        try {
            val text = try {
                github.fetchText(url)
            } catch (e: HubException) {
                throw HubException("Could not load the extension store.\n\n${e.message}")
            }
            val index = decode(text, url)
            runCatching {
                cacheFile?.let { file ->
                    file.parentFile?.mkdirs()
                    val temp = File(file.parentFile, "${file.name}.tmp")
                    temp.writeText(StoreCache.encode(url, text, System.currentTimeMillis()))
                    if (!temp.renameTo(file)) {
                        file.writeText(temp.readText())
                        temp.delete()
                    }
                }
            }
            return@withContext StoreLoad(index, fromCache = false)
        } catch (e: HubException) {
            failure = e
        }
        val cachedText = runCatching {
            cacheFile?.takeIf { it.isFile }?.readText()?.let { StoreCache.decode(it, url) }
        }.getOrNull()
        val cachedIndex = cachedText?.let { runCatching { decode(it, url) }.getOrNull() }
        if (cachedIndex != null) StoreLoad(cachedIndex, fromCache = true) else throw failure
    }

    private fun decode(text: String, url: String): StoreIndex = try {
        json.decodeFromString(StoreIndex.serializer(), text)
    } catch (_: Exception) {
        throw HubException(
            "The store file is not valid store JSON.\n\nExpected {\"title\": \"...\", \"extensions\": [{\"name\": \"...\", \"repo\": \"owner/repo\"}]}.\n\nURL: $url",
        )
    }
}
