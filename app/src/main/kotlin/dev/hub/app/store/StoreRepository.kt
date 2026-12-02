package dev.hub.app.store

import dev.hub.app.data.SettingsRepository
import dev.hub.app.data.StoreIndex
import dev.hub.app.github.GitHubClient
import dev.hub.app.github.HubException
import kotlinx.serialization.json.Json

/** Loads the curated store JSON that lives in the repository the user edits. */
class StoreRepository(
    private val github: GitHubClient,
    private val settings: SettingsRepository,
    private val json: Json,
    private val cache: StoreCache,
) {

    suspend fun load(): StoreIndex {
        val url = settings.current().storeUrl
        val text = try {
            github.fetchText(url)
        } catch (e: HubException) {
            // Offline (or any network failure): try the last good catalog for this URL.
            val cached = cache.read(url)
            if (cached != null) {
                return try {
                    json.decodeFromString(StoreIndex.serializer(), cached)
                } catch (_: Exception) {
                    throw e
                }
            }
            throw HubException("Could not load the extension store.\n\n${e.message}")
        }
        // Best-effort: remember this catalog so it can be shown offline next time.
        cache.write(url, text)
        return try {
            json.decodeFromString(StoreIndex.serializer(), text)
        } catch (_: Exception) {
            throw HubException(
                "The store file is not valid store JSON.\n\nExpected {\"title\": \"...\", \"extensions\": [{\"name\": \"...\", \"repo\": \"owner/repo\"}]}.\n\nURL: $url",
            )
        }
    }
}
