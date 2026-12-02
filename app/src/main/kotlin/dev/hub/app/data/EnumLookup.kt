package dev.hub.app.data

/**
 * Looks up an enum constant by its [Enum.name], falling back to [default] when [id] is null or
 * unknown. Shared by the settings enums so each one does not repeat the same lookup.
 */
inline fun <reified T : Enum<T>> enumFromId(id: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == id } ?: default
