package dev.hub.app.github

/** An error whose message is already written for the user. */
open class HubException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * A release that Hub refused because of its signature: missing, invalid, or signed by a key that
 * does not match the one pinned for that extension. Auto-update treats this as "needs review"
 * rather than a plain failure.
 */
class UntrustedExtensionException(message: String) : HubException(message)
