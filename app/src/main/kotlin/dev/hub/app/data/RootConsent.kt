package dev.hub.app.data

/** What Hub should do before an extension with root access opens. */
enum class RootConsentDecision { NOT_NEEDED, ASK, ALLOWED, DENIED }

/**
 * First-use root consent. An extension that asks for root still needs the permission approved,
 * the global "Allow root" switch on, and a clear yes the first time it opens with root.
 */
fun rootConsentDecision(
    approvedPermissions: List<String>,
    allowRoot: Boolean,
    stored: String?,
): RootConsentDecision {
    if (!allowRoot) return RootConsentDecision.NOT_NEEDED
    if (!usesRootPermission(approvedPermissions)) return RootConsentDecision.NOT_NEEDED
    return when (stored?.trim()?.lowercase()) {
        "allowed" -> RootConsentDecision.ALLOWED
        "denied" -> RootConsentDecision.DENIED
        else -> RootConsentDecision.ASK
    }
}
