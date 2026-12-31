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

/** When Hub asks for the phone's lock again after the user leaves it. */
enum class LockTimeout(val seconds: Long, val label: String, val description: String) {
    IMMEDIATE(0, "Right away", "as soon as you leave Hub"),
    ONE_MINUTE(60, "After 1 minute", "after 1 minute away"),
    FIVE_MINUTES(300, "After 5 minutes", "after 5 minutes away"),
    NEVER(-1, "Only when Hub restarts", "only when Hub restarts");

    companion object {
        fun fromId(id: String?): LockTimeout = entries.firstOrNull { it.name == id } ?: ONE_MINUTE
    }
}

/** True when Hub was in the background long enough to ask for the lock again. */
fun relockAfterBackground(backgroundAt: Long?, now: Long, timeoutSeconds: Long): Boolean {
    if (timeoutSeconds < 0 || backgroundAt == null) return false
    return now - backgroundAt >= timeoutSeconds * 1000L
}

/** True when an extension's approved permissions include root. */
fun usesRootPermission(permissions: List<String>): Boolean =
    permissions.any { it.trim().equals("root", ignoreCase = true) }
