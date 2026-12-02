package dev.hub.app.data

/**
 * Removes secrets from text that is about to be logged, audited or exported. The redactor is
 * deliberately conservative: it strips the obvious secret shapes and leaves ordinary command
 * output alone.
 *
 * Command arguments are redacted with their neighbours in mind, because a credential is often
 * split across two arguments (`--user alice:hunter2`) or hidden behind a header scheme
 * (`Authorization: Basic YTpi`).
 */
object SecretRedactor {

    /**
     * Flags whose following argument is a credential. This is the one policy list for flags:
     * add a flag here when it takes a secret value, and [`redactArgv`] masks the argument after it.
     */
    val CREDENTIAL_FLAGS: Set<String> = setOf(
        "--user",
        "-u",
        "--password",
        "--passwd",
        "-p",
        "--token",
        "--access-token",
        "--refresh-token",
        "--secret",
        "--client-secret",
        "--api-key",
        "--apikey",
        "--auth",
        "--authorization",
    )

    private const val REDACTED = "[redacted]"

    fun redact(text: String, token: String = ""): String {
        var result = text
        if (token.isNotBlank()) {
            result = result.replace(token, REDACTED)
        }
        URL_USERINFO.replace(result, "$1[redacted]@").let { result = it }
        // The whole authorization value goes first: the generic key/value pass below would keep a
        // Bearer or Basic credential and only strip the scheme word in front of it.
        AUTHORIZATION_VALUE.replace(result) { match ->
            match.groupValues[1] + REDACTED
        }.let { result = it }
        KEY_VALUE.replace(result) { match ->
            match.groupValues[1] + match.groupValues[2] + REDACTED
        }.let { result = it }
        result = EMAIL.replace(result, "[redacted-email]")
        result = USER_PATH.replace(result, "${'$'}1[redacted]")
        result = BEARER.replace(result, "Bearer [redacted]")
        result = PREFIXED_TOKEN.replace(result, REDACTED)
        result = LONG_TOKEN.replace(result, REDACTED)
        return result
    }

    /**
     * Redacts a command line argument by argument. An argument that is a credential flag hides the
     * argument after it (`--user alice:hunter2`), and the inline form (`--user=alice:hunter2`)
     * hides its own value; everything else goes through [redact].
     */
    fun redactArgv(argv: List<String>, token: String = ""): List<String> {
        val redacted = ArrayList<String>(argv.size)
        var maskNext = false
        for (argument in argv) {
            if (maskNext) {
                redacted += REDACTED
                maskNext = false
                continue
            }
            val flag = flagName(argument)
            if (flag != null && isCredentialFlag(flag)) {
                if (argument.contains('=')) {
                    redacted += "$flag=$REDACTED"
                } else {
                    redacted += redact(argument, token)
                    maskNext = true
                }
                continue
            }
            redacted += redact(argument, token)
        }
        return redacted
    }

    private fun isCredentialFlag(name: String): Boolean =
        CREDENTIAL_FLAGS.any { it.equals(name, ignoreCase = true) }

    /** `--user` from `--user`, and `--user` from `--user=...`; null when it is not a flag. */
    private fun flagName(argument: String): String? {
        if (!argument.startsWith("-")) return null
        return argument.substringBefore('=')
    }

    private val URL_USERINFO = Regex("""(?i)([a-z][a-z0-9+.-]*://)[^/\s:@]+:[^/\s@]+@""")

    /** `Authorization: Bearer <value>` / `Authorization: Basic <value>`, scheme included. */
    private val AUTHORIZATION_VALUE = Regex(
        """(?i)\b(authorization\s*[:=]\s*)(?:(?:bearer|basic|digest|negotiate|token|bot)\s+)?[^\s"';,]+""",
    )

    /**
     * `key=value` / `key: value`, where the value may be quoted: `PASSWORD='two words'` is masked
     * as one unit instead of only its first word.
     */
    private val KEY_VALUE = Regex(
        """(?i)\b(password|passwd|pwd|token|secret|api[_-]?key|access[_-]?key|private[_-]?key|client[_-]?secret)\b(\s*['"]?\s*[:=]\s*['"]?\s*)('[^']*'|"[^"]*"|[^\s,;]+)""",
    )

    private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val USER_PATH = Regex("""(?i)(/home/|/Users/|C:\\Users\\)([^/\s\\]+)""")
    private val BEARER = Regex("""(?i)\bBearer\s+[A-Za-z0-9._-]{8,}""")
    private val PREFIXED_TOKEN = Regex("""(?i)\b(ghp|github_pat|glpat|sk|pk|rk|token|secret|password)[A-Za-z0-9_-]{8,}\b""")
    private val LONG_TOKEN = Regex("""[A-Za-z0-9_-]{24,}""")
}
