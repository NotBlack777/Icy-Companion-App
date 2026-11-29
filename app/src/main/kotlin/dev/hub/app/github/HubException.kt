package dev.hub.app.github

/** An error whose message is already written for the user. */
class HubException(message: String, cause: Throwable? = null) : Exception(message, cause)
