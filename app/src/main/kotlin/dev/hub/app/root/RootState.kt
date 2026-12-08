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

/**
 * A root manager app Hub can look for, with the name people know it by.
 *
 * [prompts] is true when the manager normally shows its own request popup. KernelSU, KernelSU
 * Next, SukiSU and APatch usually show nothing, so Settings has to explain where to allow Hub.
 */
data class RootManagerApp(
    val packageName: String,
    val name: String,
    val prompts: Boolean,
)

/**
 * Every root manager Hub looks for. The `<queries>` block in AndroidManifest.xml lists the same
 * packages: on Android 11+ the package manager hides apps Hub does not ask about.
 */
val KNOWN_ROOT_MANAGERS: List<RootManagerApp> = listOf(
    RootManagerApp("com.topjohnwu.magisk", "Magisk", prompts = true),
    RootManagerApp("io.github.vvb2060.magisk", "Magisk Alpha", prompts = true),
    RootManagerApp("me.weishu.kernelsu", "KernelSU", prompts = false),
    RootManagerApp("com.rifsxd.ksunext", "KernelSU Next", prompts = false),
    RootManagerApp("com.sukisu.ultra", "SukiSU", prompts = false),
    RootManagerApp("me.bmax.apatch", "APatch", prompts = false),
    RootManagerApp("eu.chainfire.supersu", "SuperSU", prompts = true),
    RootManagerApp("com.koushikdutta.superuser", "Superuser", prompts = true),
)

/** What the last Check root really did, so Details can explain a missing prompt. */
data class RootCheckDetails(
    /** The su path that was run, or `su` when Hub asked PATH to find it. */
    val launcher: String,
    val command: String,
    val exitCode: Int,
    val timedOut: Boolean,
    val manager: RootManagerApp?,
    /** stderr after [dev.hub.app.data.SecretRedactor]; already safe to copy. */
    val error: String?,
)

/** A state plus the plain-language reason behind it, if any. */
data class RootCheck(
    val state: RootState,
    val reason: String? = null,
    val details: RootCheckDetails? = null,
)

/** The `su` name ProcessBuilder resolves through PATH when no file is visible. */
internal const val SU_FALLBACK = "su"

/** What one Check root run executes: the launcher and the command. */
internal data class RootRequestPlan(val launcher: String, val command: String)

/**
 * Plans the Check root request.
 *
 * There is no early return: a hidden su file (KernelSU, KernelSU Next, SukiSU, APatch, a hidden
 * Magisk) only means Hub cannot see the path, so a missing path still launches bare `su` and lets
 * the root manager decide whether to show a prompt or answer silently. This function takes no
 * settings on purpose: Check root asks even while the Allow root switch is off, because the
 * switch gates extension commands ([RootManager.isAllowed]), not this request.
 */
internal fun rootRequestPlan(foundSuPath: String?): RootRequestPlan =
    RootRequestPlan(launcher = foundSuPath ?: SU_FALLBACK, command = "id")

/** Details never grow past this, so the copied text stays short enough to read on a phone. */
const val ROOT_DETAILS_MAX_CHARS = 500

/**
 * The text behind Copy details: what ran, the exit code, a timeout, the manager and the error.
 * Never longer than [ROOT_DETAILS_MAX_CHARS]; [RootCheckDetails.error] is already redacted.
 */
fun rootCheckDetailsText(details: RootCheckDetails): String {
    val text = StringBuilder()
    text.append("Hub root check\n")
    text.append("run: ").append(details.launcher.ifBlank { "su" }).append(" -c ").append(details.command).append('\n')
    text.append("exit code: ")
    text.append(if (details.exitCode >= 0) details.exitCode.toString() else "none (su did not start)")
    text.append('\n')
    text.append("timed out: ").append(if (details.timedOut) "yes" else "no").append('\n')
    text.append("root manager: ")
    text.append(details.manager?.let { "${it.name} (${it.packageName})" } ?: "none detected")
    val error = details.error.orEmpty().trim()
    if (error.isNotEmpty()) {
        text.append('\n').append("error: ")
        val room = ROOT_DETAILS_MAX_CHARS - text.length
        if (room > 0) text.append(error.take(room))
    }
    return text.toString().take(ROOT_DETAILS_MAX_CHARS)
}

/**
 * The state Hub can report without running `su` at all.
 *
 * A passive check can never prove that root is missing: KernelSU, APatch and a hidden Magisk keep
 * `su` out of PATH, so a missing file only means "not seen yet". "Not available" therefore comes
 * only from a check that really tried to launch su and failed.
 */
internal fun passiveRootState(
    @Suppress("UNUSED_PARAMETER") suPresent: Boolean,
    @Suppress("UNUSED_PARAMETER") managerInstalled: Boolean,
): RootState = RootState.NOT_ALLOWED

/** The reason text for a passive check, which never runs su. */
internal fun passiveRootReason(suPresent: Boolean, managerName: String?): String = when {
    suPresent -> "An su binary is present. Tap Check root to ask your superuser app."
    managerName != null -> "$managerName is installed, but Hub can't see an su file. KernelSU and APatch hide it. Tap Check root to try anyway."
    else -> "Hub can't see an su file. KernelSU and APatch hide it. Tap Check root to try anyway."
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

/** Startup never runs a potentially prompting `su` probe. */
internal fun shouldVerifyQuietly(@Suppress("UNUSED_PARAMETER") rootWasGranted: Boolean): Boolean = false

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
