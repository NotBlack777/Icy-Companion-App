package dev.hub.app.data

/**
 * Keeps the saved GitHub token out of logs, crash reports and error messages. Any text that might
 * contain the token should be passed through [redact] before it is logged or shown.
 */
object TokenRedactor {
    fun redact(text: String, token: String): String =
        if (token.isBlank()) text else text.replace(token, "[redacted]")
}