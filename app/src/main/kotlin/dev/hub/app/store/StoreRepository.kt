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
) {

    suspend fun load(): StoreIndex {
        val url = settings.current().storeUrl
        val text = try {
            github.fetchText(url)
        } catch (e: HubException) {
            throw HubException("Could not load the extension store.\n\n${e.message}")
        }
        return try {
            json.decodeFromString(StoreIndex.serializer(), text)
        } catch (_: Exception) {
            throw HubException(
                "The store file is not valid store JSON.\n\nExpected {\"title\": \"...\", \"extensions\": [{\"name\": \"...\", \"repo\": \"owner/repo\"}]}.\n\nURL: $url",
            )
        }
    }
}
