package dev.hub.app.store

import dev.hub.app.github.GitHubClient
import dev.hub.app.github.HubException
import dev.hub.app.theme.ThemePack
import dev.hub.app.theme.ThemePackInvalid
import dev.hub.app.theme.ThemePacks

/** Downloads and validates one Store theme pack. Themes are data: nothing here is executed. */
class ThemePackRepository(private val github: GitHubClient) {

    suspend fun load(url: String): ThemePack {
        val link = url.trim()
        if (!link.startsWith("https://")) {
            throw HubException("Theme links must start with https://.")
        }
        val text = try {
            github.fetchText(link, ThemePacks.MAX_BYTES.toLong())
        } catch (e: HubException) {
            throw HubException("Could not download the theme.\n\n${e.message}", e)
        }
        return try {
            ThemePacks.parse(text)
        } catch (e: ThemePackInvalid) {
            throw HubException("That theme was rejected: ${e.message}")
        }
    }
}
