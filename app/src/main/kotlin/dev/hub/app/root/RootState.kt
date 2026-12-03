package dev.hub.app.root

import dev.hub.app.root.RootManager.Status

/**
 * What Settings can say about Hub's *own* superuser access.
 *
 * This is separate from the per-extension `root` permission: it only describes whether Hub itself
 * could run `su`. It is deliberately richer than [Status], because "not granted" used to cover
 * "no root on this device", "never asked yet" and "the answer timed out", which sent people
 * looking for a prompt that never came.
 */
enum class RootState {
    /** No such thing as root here (no su binary and no root manager). */
    NOT_AVAILABLE,

    /** Root exists, but the superuser app has not allowed Hub yet. */
    NOT_ALLOWED,

    /** A request is on screen in the superuser app. */
    WAITING,

    /** `su -c id` succeeded. */
    ALLOWED,

    /** The user refused in the superuser app, or the answer was a refusal. */
    DENIED,

    /** su could not run, or never answered (timeout, cancelled before an answer). */
    CHECK_FAILED,
}

/** A state plus the plain-language reason behind it, if any. */
data class RootCheck(
    val state: RootState,
    val reason: String? = null,
)

/**
 * The state Hub can report without running `su` at all: whether an `su` binary is present and
 * whether a known root manager app is installed.
 */
internal fun passiveRootState(suPresent: Boolean, managerInstalled: Boolean): RootState =
    if (suPresent) RootState.NOT_ALLOWED else RootState.NOT_AVAILABLE

/** The reason text for a passive check, which never runs su. */
internal fun passiveRootReason(suPresent: Boolean, managerInstalled: Boolean): String = when {
    suPresent -> "An su binary is present. Tap Check root to ask your superuser app."
    managerInstalled -> "A root manager is installed but no su binary was found."
    else -> "No su binary was found, so this device does not seem to be rooted."
}

/**
 * Turns the result of a `su -c id` attempt into a state.
 *
 * [started] is false when the process could not be launched at all, which means there is no
 * usable su rather than a refusal. A timeout is reported separately so the UI can offer Try again
 * instead of pretending the user answered.
 */
internal fun rootStateFromProbe(
    started: Boolean,
    exitCode: Int,
    stdout: String,
    stderr: String,
    timedOut: Boolean = false,
): RootCheck {
    if (!started) {
        return RootCheck(RootState.NOT_AVAILABLE, "Hub could not run su on this device.")
    }
    if (exitCode == 0 && stdout.contains("uid=0")) return RootCheck(RootState.ALLOWED)
    // A timeout is passed explicitly by run(), not inferred from stderr text. This ensures the
    // UI shows timeout (CHECK_FAILED), never DENIED, for a timeout.
    if (timedOut) {
        return RootCheck(
            RootState.CHECK_FAILED,
            "Your superuser app did not answer in time. Tap Check root to ask again.",
        )
    }
    val text = (stderr + "\n" + stdout).lowercase()
    if (text.contains("no such file") || text.contains("not found")) {
        return RootCheck(RootState.NOT_AVAILABLE, "The su binary could not be run.")
    }
    return RootCheck(RootState.DENIED, "Your superuser app did not allow Hub.")
}

/** The coarse status the extension command gate uses. Never widened by a check. */
internal fun rootStateStatus(state: RootState): Status = when (state) {
    RootState.ALLOWED -> Status.GRANTED
    RootState.DENIED -> Status.DENIED
    RootState.NOT_AVAILABLE -> Status.UNAVAILABLE
    RootState.NOT_ALLOWED, RootState.WAITING, RootState.CHECK_FAILED -> Status.UNKNOWN
}

/**
 * Whether Hub may run `su` at startup.
 *
 * Only ever when the user already allowed Hub before: a check that has never succeeded must not
 * make a root-manager prompt appear just because Hub was opened. This is the rule the old build
 * broke in the other direction (it always said "not granted" and never asked at all).
 */
internal fun shouldVerifyQuietly(rootWasGranted: Boolean): Boolean = rootWasGranted

/** True when the state still needs an answer, so the UI shows Check root / Try again. */
internal fun RootState.canAskAgain(): Boolean =
    this == RootState.NOT_ALLOWED ||
        this == RootState.DENIED ||
        this == RootState.CHECK_FAILED ||
        this == RootState.NOT_AVAILABLE

/** Headline for the Root status row. */
fun RootState.headline(): String = when (this) {
    RootState.NOT_AVAILABLE -> "Root not available on this device"
    RootState.NOT_ALLOWED -> "Root available, not allowed for Hub yet"
    RootState.WAITING -> "Waiting for your answer in your superuser app…"
    RootState.ALLOWED -> "Root allowed"
    RootState.DENIED -> "Root denied by you"
    RootState.CHECK_FAILED -> "Root check failed or timed out"
}

/**
 * What to do after a successful check. Turning the extension switch on is the user's decision, so
 * a granted check only points at it.
 */
fun RootState.followUp(): String? = when (this) {
    RootState.ALLOWED -> "Root is available. Turn on 'Allow root' to let extensions use it."
    RootState.NOT_ALLOWED -> "Tap Check root and answer the request in your superuser app."
    RootState.DENIED -> "Hub will not ask again by itself. Tap Check root when you want to retry."
    RootState.CHECK_FAILED -> "Tap Check root to try again."
    RootState.NOT_AVAILABLE -> null
    RootState.WAITING -> null
}
