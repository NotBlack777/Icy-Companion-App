package dev.hub.app.data

/**
 * The link Hub shares for an extension, and the reader that turns a pasted link back into an
 * install input. A plain repository link still works, so older links and a hand-typed
 * `owner/repo` keep installing exactly as before.
 */
object ShareLinks {

    /** Scheme and path Hub uses for its own links. */
    const val PREFIX = "hub://extension/"

    /** `hub://extension/owner/repo`, or null when this extension has no repository to share. */
    fun extensionLink(repo: String?): String? {
        val slug = repo?.trim()?.trim('/')?.takeIf { it.isNotEmpty() } ?: return null
        return PREFIX + slug
    }

    /** The text to put in the share sheet: the link plus a short explanation. */
    fun shareText(name: String, repo: String?): String? =
        extensionLink(repo)?.let { "Install $name with Hub: $it" }

    /**
     * Strips a Hub link down to the repository input the installer understands. Anything else
     * (a GitHub URL, `owner/repo`, an unrelated string) is returned trimmed but unchanged, so the
     * installer's own validation still explains what is wrong.
     */
    fun installInput(input: String): String {
        val trimmed = input.trim()
        if (!trimmed.startsWith(PREFIX, ignoreCase = true)) return trimmed
        return trimmed.substring(PREFIX.length).trim().trimEnd('/')
    }
}
