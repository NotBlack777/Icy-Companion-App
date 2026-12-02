package dev.hub.app.root

import dev.hub.app.data.HubSettings

/**
 * The policy gate every root command passes through before `su` is touched.
 *
 * Keeping these checks in one place makes them testable without a device or a root manager:
 * the global switch, safe mode, the extension's own `root` permission, the device's root
 * availability and the timeout are all decided here. A blocked command becomes a normal
 * [dev.hub.sdk.RootResult] failure with a plain-language reason, never an exception, so
 * existing extensions keep running and simply see the refusal.
 */
object RootCommandPolicy {

    data class Evaluation(
        val allowed: Boolean,
        val reason: String? = null,
        val timeoutMs: Long,
    )

    fun clampTimeout(timeoutMs: Long): Long = timeoutMs.coerceIn(MIN_TIMEOUT_MS, MAX_TIMEOUT_MS)

    /**
     * The gate a command passes twice: once on entry and again when it actually starts, after any
     * wait for the queue. [blockedReason] carries the extension's live state (paused, revoked,
     * disposed), so a request that waited through a revocation is refused instead of running.
     */
    fun evaluateStart(
        settings: HubSettings,
        hasRootPermission: Boolean,
        rootAvailable: Boolean,
        argv: List<String>,
        timeoutMs: Long,
        blockedReason: String? = null,
    ): Evaluation {
        if (blockedReason != null) {
            return Evaluation(false, blockedReason, clampTimeout(timeoutMs))
        }
        return evaluate(settings, hasRootPermission, rootAvailable, argv, timeoutMs)
    }

    fun evaluate(
        settings: HubSettings,
        hasRootPermission: Boolean,
        rootAvailable: Boolean,
        argv: List<String>,
        timeoutMs: Long,
    ): Evaluation {
        val clamped = clampTimeout(timeoutMs)
        if (argv.isEmpty()) {
            return Evaluation(false, "No command was given.", clamped)
        }
        if (!hasRootPermission) {
            return Evaluation(false, "Superuser access was not approved for this extension.", clamped)
        }
        if (!settings.allowRoot) {
            return Evaluation(false, "Superuser access is turned off in Hub settings.", clamped)
        }
        if (settings.safeMode) {
            return Evaluation(false, "Safe mode is on, so superuser access is disabled.", clamped)
        }
        if (!rootAvailable) {
            return Evaluation(
                false,
                "Superuser access is not available. Approve the request in your root manager and try again.",
                clamped,
            )
        }
        return Evaluation(true, null, clamped)
    }
}

private const val MIN_TIMEOUT_MS = 1_000L
private const val MAX_TIMEOUT_MS = 60_000L