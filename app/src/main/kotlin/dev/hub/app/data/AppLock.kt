package dev.hub.app.data

/** What Hub asks a screen lock for before showing something. Off by default. */
enum class AppLockScope(val label: String, val description: String) {
    OFF("Off", "Hub opens straight away."),
    APP("Whole app", "Ask for the phone's lock when Hub opens."),
    ROOT_EXTENSIONS("Extensions that use root", "Ask only before opening an extension with root access.");

    companion object {
        fun fromId(id: String?): AppLockScope = entries.firstOrNull { it.name == id } ?: OFF
    }
}

/** True when the phone's lock must be confirmed before Hub (or this extension) is shown. */
fun lockRequired(scope: AppLockScope, usesRoot: Boolean): Boolean = when (scope) {
    AppLockScope.OFF -> false
    AppLockScope.APP -> true
    AppLockScope.ROOT_EXTENSIONS -> usesRoot
}

/** True when an extension's approved permissions include root. */
fun usesRootPermission(permissions: List<String>): Boolean =
    permissions.any { it.trim().equals("root", ignoreCase = true) }
