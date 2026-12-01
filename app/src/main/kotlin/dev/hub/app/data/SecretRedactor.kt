package dev.hub.app.data

/**
 * Removes secrets from text that is about to be logged, audited or exported. The redactor is
 * deliberately conservative: it strips the obvious secret shapes and leaves ordinary command
 * output alone.
 */
object SecretRedactor {

    fun redact(text: String, token: String = ""): String {
        var result = text
        if (token.isNotBlank()) {
            result = result.replace(token, "[redacted]")
        }
        URL_USERINFO.replace(result, "$1[redacted]@").let { result = it }
        KEY_VALUE.replace(result) { match ->
            match.groupValues[1] + match.groupValues[2] + "[redacted]"
        }.let { result = it }
        result = EMAIL.replace(result, "[redacted-email]")
        result = USER_PATH.replace(result, "${'$'}1[redacted]")
        result = BEARER.replace(result, "Bearer [redacted]")
        result = PREFIXED_TOKEN.replace(result, "[redacted]")
        result = LONG_TOKEN.replace(result, "[redacted]")
        return result
    }

    fun redactArgv(argv: List<String>, token: String = ""): List<String> =
        argv.map { redact(it, token) }

    private val URL_USERINFO = Regex("""(?i)([a-z][a-z0-9+.-]*://)[^/\s:@]+:[^/\s@]+@""")
    private val KEY_VALUE = Regex(
        """(?i)\b(password|passwd|pwd|token|secret|api[_-]?key|access[_-]?key|private[_-]?key|client[_-]?secret|authorization)\b(\s*[:=]\s*)([^\s,;]+)""",
    )
    private val EMAIL = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val USER_PATH = Regex("""(?i)(/home/|/Users/|C:\\Users\\)([^/\s\\]+)""")
    private val BEARER = Regex("""(?i)\bBearer\s+[A-Za-z0-9._-]{8,}""")
    private val PREFIXED_TOKEN = Regex("""(?i)\b(ghp|github_pat|glpat|sk|pk|rk|token|secret|password)[A-Za-z0-9_-]{8,}\b""")
    private val LONG_TOKEN = Regex("""[A-Za-z0-9_-]{24,}""")
}