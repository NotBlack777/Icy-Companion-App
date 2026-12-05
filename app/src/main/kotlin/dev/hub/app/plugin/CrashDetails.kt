package dev.hub.app.plugin

import dev.hub.app.data.CrashInfo
import dev.hub.app.data.SecretRedactor

/**
 * Turns a caught failure into the small, safe record the registry keeps.
 *
 * A plugin's exception message can contain anything the plugin put in it, including a token or a
 * file path with a username, so everything goes through [SecretRedactor] before it is stored. The
 * record is also bounded: 8 frames and short strings keep the registry small no matter how deep a
 * stack trace is, and the UI never has to render a wall of text.
 */
object CrashDetails {

    const val MAX_MESSAGE_CHARS = 300
    const val MAX_FRAMES = 8
    const val MAX_FRAME_CHARS = 160
    const val MAX_EXCEPTION_CHARS = 120

    /** Records what a caught [error] was, or an unknown failure when there is no throwable. */
    fun capture(
        error: Throwable?,
        version: String,
        timestamp: Long = System.currentTimeMillis(),
    ): CrashInfo {
        val cause = unwrap(error)
        val type = cause?.let {
            it::class.java.simpleName.ifBlank { it::class.java.name }
        } ?: "Unknown error"
        return CrashInfo(
            exception = bounded(type, MAX_EXCEPTION_CHARS, redact = false),
            message = bounded(cause?.message ?: "", MAX_MESSAGE_CHARS, redact = true),
            frames = cause?.stackTrace
                ?.take(MAX_FRAMES)
                ?.map { bounded("$it", MAX_FRAME_CHARS, redact = true) }
                .orEmpty(),
            timestamp = timestamp,
            version = version,
        )
    }

    /**
     * Unwraps common reflection/callable wrappers so the stored record names the real failing
     * code, not the reflection bridge. The redaction and size limits still apply to the unwrapped
     * cause.
     */
    private fun unwrap(error: Throwable?): Throwable? = error?.let {
        when (it) {
            is java.lang.reflect.InvocationTargetException -> it.targetException
            is java.util.concurrent.ExecutionException -> it.cause
            is java.lang.reflect.UndeclaredThrowableException -> it.cause
            else -> it
        }
    }

    /**
     * What Hub can say when it finds the session marker left behind: the process died while the
     * extension was open. There is no Java stack trace in that case, only this.
     */
    fun processDeath(version: String, timestamp: Long = System.currentTimeMillis()): CrashInfo =
        CrashInfo(
            exception = "Process died",
            message = "Hub's process was killed while this extension was open: a native crash, or " +
                "Android ran out of memory.",
            frames = emptyList(),
            timestamp = timestamp,
            version = version,
        )

    /** The text behind "Copy crash details": redacted already, and no command arguments. */
    fun reportText(extensionName: String, crash: CrashInfo): String = buildString {
        appendLine("$extensionName crash")
        if (crash.version.isNotBlank()) appendLine("Version: ${crash.version}")
        appendLine("Time: ${formatTimestamp(crash.timestamp)}")
        appendLine("${crash.exception}${if (crash.message.isBlank()) "" else ": ${crash.message}"}")
        crash.frames.forEach { appendLine("  at $it") }
    }.trimEnd()

    private fun bounded(text: String, max: Int, redact: Boolean): String {
        val cleaned = if (redact) SecretRedactor.redact(text) else text
        val singleLine = cleaned.replace('\n', ' ').replace('\r', ' ').trim()
        return if (singleLine.length <= max) singleLine else singleLine.take(max - 1).trimEnd() + "…"
    }

    private fun formatTimestamp(timestamp: Long): String = java.text.SimpleDateFormat(
        "yyyy-MM-dd HH:mm:ss",
        java.util.Locale.US,
    ).format(java.util.Date(timestamp))
}
