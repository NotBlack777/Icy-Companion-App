package dev.hub.app.github

/**
 * `owner/repo` as used by the GitHub API. Parsed from anything a user is likely to paste:
 * a browser URL, a URL with a `/tree/branch` suffix, an SSH clone URL or the bare slug.
 */
data class RepoRef(val owner: String, val repo: String) {

    val slug: String get() = "$owner/$repo"
    val htmlUrl: String get() = "https://github.com/$slug"

    override fun toString(): String = slug

    companion object {
        private val OWNER = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,38})$")
        private val REPO = Regex("^[A-Za-z0-9._-]{1,100}$")
        private val HOSTS = setOf("github.com", "www.github.com")

        /** Returns null when the input is not a GitHub repository reference. */
        fun parse(raw: String): RepoRef? {
            var value = raw.trim()
            if (value.isEmpty()) return null
            value = value.substringBefore('?').substringBefore('#').trimEnd('/')
            if (value.isEmpty()) return null

            value = value.removePrefix("git@github.com:")
            if (value.startsWith("ssh://")) value = value.removePrefix("ssh://git@github.com/")

            if (value.contains("://")) {
                val afterScheme = value.substringAfter("://")
                val host = afterScheme.substringBefore('/').substringBefore(':')
                if (host.lowercase() !in HOSTS) return null
                value = afterScheme.substringAfter('/', "")
            } else {
                val segments = value.split('/')
                if (segments.size >= 3 && segments.first().lowercase() in HOSTS) {
                    value = segments.drop(1).joinToString("/")
                }
            }

            value = value.removeSuffix(".git")
            val parts = value.split('/').filter { it.isNotBlank() }
            if (parts.size < 2) return null
            val owner = parts[0]
            val repo = parts[1]
            if (!OWNER.matches(owner) || !REPO.matches(repo)) return null
            return RepoRef(owner, repo)
        }
    }
}
