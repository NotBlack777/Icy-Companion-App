package dev.hub.app.root

import android.content.Context
import dev.hub.app.data.HubSettings
import dev.hub.app.data.SecretRedactor
import dev.hub.sdk.RootResult
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Runs commands through the device's `su` binary (Magisk, KernelSU, APatch and friends all accept
 * `su -c`).
 *
 * Root is opt-in three times over: the plugin declares the `root` permission, the user approves it
 * at install, and the global switch in Settings must be on. Every command is serialized, timed out
 * and written to the audit log.
 */
class RootManager(
    private val context: Context,
    private val settingsProvider: () -> HubSettings,
    private val audit: RootAuditLog,
) {

    enum class Status { UNKNOWN, GRANTED, DENIED, UNAVAILABLE }

    // ---------------------------------------------------------------- Hub's own root access

    /**
     * What Hub can say about its own root access without running `su`.
     *
     * Nothing here pops a superuser prompt: it only looks for an `su` binary and for a known root
     * manager app. The old status said "not granted" for every one of these cases.
     */
    fun passiveCheck(): RootCheck {
        val su = hasSuBinary()
        val manager = detectedManager()
        return RootCheck(passiveRootState(su, manager != null), passiveRootReason(su, manager?.name))
    }

    /** Startup only reads passive facts; even a previously granted rule may have been revoked. */
    suspend fun quietCheck(@Suppress("UNUSED_PARAMETER") rootWasGranted: Boolean): RootCheck =
        withContext(Dispatchers.IO) { passiveCheck() }

    /**
     * The Check root button: the only path that deliberately runs `su`, so the superuser app can
     * show its request. It is cancellable (the caller owns the coroutine) and uses a longer
     * timeout than the quiet check, because a person has to answer on screen.
     *
     * A refusal is never undone here, and a success never turns on the extension switch.
     */
    suspend fun requestAccess(): RootCheck = withContext(Dispatchers.IO) {
        // No passive preflight here on purpose: a hidden su file must never stop the request.
        // KernelSU, KernelSU Next, SukiSU and APatch keep su out of PATH, so Hub always asks
        // and lets the root manager decide whether to show a prompt or answer silently.
        val manager = detectedManager()
        val result = run(rootRequestPlan(findSuBinary()), ACTIVE_TIMEOUT_MS)
        val check = checkFrom(result, manager)
        remember(check)
        recordCheck(check)
        check
    }

    private fun checkFrom(probe: ProcessResult, manager: RootManagerApp?): RootCheck {
        val result = probe.result
        val state = rootStateFromProbe(
            started = !result.stderr.startsWith(START_FAILURE),
            exitCode = result.exitCode,
            stdout = result.stdout,
            stderr = result.stderr,
            timedOut = probe.timedOut,
        )
        // Details exist for every check, so the user can see why no prompt appeared.
        return state.copy(
            details = RootCheckDetails(
                launcher = probe.launcher,
                command = probe.command,
                exitCode = result.exitCode,
                timedOut = probe.timedOut,
                manager = manager,
                error = SecretRedactor.redact(result.stderr).trim(),
            ),
        )
    }

    private fun remember(check: RootCheck) {
        cachedStatus = rootStateStatus(check.state)
        detectedAt = System.currentTimeMillis()
    }

    /** One entry per check, with no command output: only the fact that `id` ran. */
    private suspend fun recordCheck(check: RootCheck) {
        runCatching {
            audit.record(
                extensionId = ROOT_CHECK_ID,
                extensionName = ROOT_CHECK_NAME,
                argv = listOf("id"),
                exitCode = if (check.state == RootState.ALLOWED) 0 else -1,
            )
        }
    }

    /** True when an `su` binary exists in PATH or a usual root location. Never executes it. */
    fun hasSuBinary(): Boolean = findSuBinary() != null

    private fun findSuBinary(): String? {
        val fromPath = System.getenv("PATH").orEmpty().split(File.pathSeparator)
        val dirs = (fromPath + SU_DIRECTORIES).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        return dirs.firstNotNullOfOrNull { dir ->
            runCatching {
                File(dir, "su").takeIf { it.isFile && it.canExecute() }?.absolutePath
            }.getOrNull()
        }
    }

    /** True when one of the common superuser apps is installed. Never runs anything. */
    fun rootManagerInstalled(): Boolean = detectedManager() != null

    /**
     * The root manager Hub can see right now, with the name people know it by, or null.
     *
     * Android 11+ only answers this for the packages in the manifest's `<queries>` block.
     * Never runs anything, so it is safe at startup.
     */
    fun detectedManager(): RootManagerApp? = KNOWN_ROOT_MANAGERS.firstOrNull { manager ->
        runCatching {
            context.packageManager.getPackageInfo(manager.packageName, 0)
            true
        }.getOrDefault(false)
    }

    private val mutex = Mutex()

    @Volatile
    private var cachedStatus: Status = Status.UNKNOWN

    @Volatile
    private var detectedAt: Long = 0L

    /** Cached probe of the su binary. Pass [force] after the user grants access in their root app. */
    suspend fun detect(force: Boolean = false): Status {
        val now = System.currentTimeMillis()
        if (!force && cachedStatus != Status.UNKNOWN && now - detectedAt < PROBE_TTL_MS) return cachedStatus
        val probed = probe()
        cachedStatus = probed
        detectedAt = now
        return probed
    }

    /** True when root is usable right now for this process. */
    fun isAllowed(): Boolean {
        val settings = settingsProvider()
        return settings.allowRoot && !settings.safeMode && cachedStatus == Status.GRANTED
    }

    /**
     * Runs one command through `su`.
     *
     * [hasRootPermission] and [blockedReason] are asked for the live state every time they are
     * needed, never captured once: approval can be revoked, or the extension paused, while the
     * request waits for [mutex]. The gate is therefore evaluated again once the lock is held, so a
     * queued command whose approval disappeared never reaches `su`.
     */
    suspend fun exec(
        extensionId: String,
        extensionName: String,
        argv: List<String>,
        timeoutMs: Long,
        hasRootPermission: () -> Boolean,
        blockedReason: () -> String? = { null },
    ): RootResult {
        // Policy checks that never touch `su`: the global switch, safe mode, the extension's own
        // approval, an empty command and the timeout bounds. A refusal is returned as a normal
        // result with a plain-language reason, so the plugin can react instead of crashing.
        val staticDecision = RootCommandPolicy.evaluateStart(
            settings = settingsProvider(),
            hasRootPermission = hasRootPermission(),
            rootAvailable = true,
            argv = argv,
            timeoutMs = timeoutMs,
            blockedReason = blockedReason(),
        )
        if (!staticDecision.allowed) {
            runCatching { audit.record(extensionId, extensionName, argv, -1) }
            return RootResult(-1, "", staticDecision.reason ?: "Superuser access is not available.")
        }

        val status = detect()
        val decision = RootCommandPolicy.evaluateStart(
            settings = settingsProvider(),
            hasRootPermission = hasRootPermission(),
            rootAvailable = status == Status.GRANTED,
            argv = argv,
            timeoutMs = timeoutMs,
            blockedReason = blockedReason(),
        )
        if (!decision.allowed) {
            runCatching { audit.record(extensionId, extensionName, argv, -1) }
            return RootResult(-1, "", decision.reason ?: "Superuser access is not available.")
        }

        var started = false
        val result = mutex.withLock {
            // The request may have queued behind another command while the user revoked the
            // permission or left the extension. Re-check the live state before touching `su`.
            val liveDecision = RootCommandPolicy.evaluateStart(
                settings = settingsProvider(),
                hasRootPermission = hasRootPermission(),
                rootAvailable = status == Status.GRANTED,
                argv = argv,
                timeoutMs = timeoutMs,
                blockedReason = blockedReason(),
            )
            if (!liveDecision.allowed) {
                RootResult(-1, "", liveDecision.reason ?: "Superuser access is not available.")
            } else {
                started = true
                run(argv.map(::quote).joinToString(" "), liveDecision.timeoutMs).result
            }
        }
        // A failed audit write must never turn a completed command into a failure.
        runCatching { audit.record(extensionId, extensionName, argv, if (started) result.exitCode else -1) }
        return result
    }

    private data class ProcessResult(
        val result: RootResult,
        val timedOut: Boolean = false,
        val launcher: String = "",
        val command: String = "",
    )

    /** Runs a [RootRequestPlan] from Check root, so the tested plan is the one that is used. */
    private suspend fun run(plan: RootRequestPlan, timeoutMs: Long): ProcessResult =
        run(plan.command, timeoutMs, plan.launcher)

    private suspend fun run(
        command: String,
        timeoutMs: Long,
        // A missing su file is not proof that su is missing, so launch the found path when there
        // is one, otherwise plain `su` through PATH. A real launch failure is reported by the
        // catch below, and only that means "not available".
        launcher: String = findSuBinary() ?: SU_FALLBACK,
    ): ProcessResult = withContext(Dispatchers.IO) {
        coroutineScope {
            var process: Process? = null
            try {
                process = ProcessBuilder(launcher, "-c", command).start()
                process.outputStream.close()
                val stdout = async { process.inputStream.bufferedReader().use { readLimited(it) } }
                val stderr = async { process.errorStream.bufferedReader().use { readLimited(it) } }
                val deadline = android.os.SystemClock.elapsedRealtime() + timeoutMs.coerceIn(1_000L, 60_000L)
                while (process.isAlive && android.os.SystemClock.elapsedRealtime() < deadline) {
                    delay(50)
                }
                val finished = !process.isAlive
                if (!finished) {
                    process.destroyForcibly()
                    // Closing the pipes releases the readers even when a descendant of `su` still
                    // holds them open, so the timeout really bounds this call.
                    runCatching { process.inputStream.close() }
                    runCatching { process.errorStream.close() }
                }
                val out = awaitOutput(stdout)
                val err = awaitOutput(stderr)
                if (!finished) {
                    ProcessResult(
                        RootResult(-1, out, err.ifBlank { "Command timed out after ${timeoutMs}ms." }),
                        timedOut = true,
                        launcher = launcher,
                        command = command,
                    )
                } else {
                    ProcessResult(
                        RootResult(process.exitValue(), out, err),
                        launcher = launcher,
                        command = command,
                    )
                }
            } catch (e: CancellationException) {
                // Cancellation-aware: destroy the process, close its pipes, and rethrow so the
                // caller (e.g. the root-check UI) can stop waiting.
                process?.destroyForcibly()
                runCatching { process?.inputStream?.close() }
                runCatching { process?.errorStream?.close() }
                throw e
            } catch (e: Exception) {
                ProcessResult(
                    RootResult(-1, "", "$START_FAILURE: ${e.message ?: e::class.java.simpleName}"),
                    launcher = launcher,
                    command = command,
                )
            }
        }
    }

    /**
     * The reader's output, or empty when a timeout closed its pipe. Only the expected [IOException]
     * is absorbed, so cancellation still propagates out of the caller.
     */
    private suspend fun awaitOutput(reader: Deferred<String>): String = try {
        reader.await()
    } catch (_: IOException) {
        ""
    }

    private fun readLimited(reader: java.io.BufferedReader): String {
        val builder = StringBuilder()
        val buffer = CharArray(4096)
        while (true) {
            val read = reader.read(buffer)
            if (read < 0) break
            // Keep draining after the cap so a chatty command is never blocked on a full pipe.
            val room = MAX_OUTPUT_CHARS - builder.length
            if (room <= 0) continue
            builder.append(buffer, 0, minOf(read, room))
        }
        return builder.toString()
    }

    private suspend fun probe(): Status {
        val result = run("id", 8_000L).result
        if (result.stderr.startsWith("Could not start su")) return Status.UNAVAILABLE
        return if (result.exitCode == 0 && result.stdout.contains("uid=0")) Status.GRANTED else Status.DENIED
    }

    /** Single-quotes one argument so the shell treats it as literal text. */
    private fun quote(argument: String): String = "'" + argument.replace("'", "'\\''") + "'"

    companion object {
        /**
         * Whether Hub may run the `su` probe at all. The probe can make a root manager show a
         * prompt, so Hub only asks while the user has turned superuser access on and safe mode is
         * off; anything else reports "unknown" without touching `su`.
         */
        fun mayProbe(settings: HubSettings): Boolean = settings.allowRoot && !settings.safeMode

        /** Marker [run] writes when the process could not be started at all. */
        private const val START_FAILURE = "Could not start su"

        /** Long enough for someone to read and answer the prompt in their superuser app. */
        const val ACTIVE_TIMEOUT_MS = 30_000L

        /** The startup check nobody asked for must not hang: it only confirms a known grant. */
        const val QUIET_TIMEOUT_MS = 8_000L

        const val ROOT_CHECK_ID = "hub"
        const val ROOT_CHECK_NAME = "Hub root check"

        private val SU_DIRECTORIES = listOf(
            "/system/bin",
            "/system/xbin",
            "/sbin",
            "/su/bin",
            "/debug_ramdisk",
            "/data/adb/ksu/bin",
            "/data/adb/ap/bin",
        )

        /** Same packages as the manifest's `<queries>` block and [KNOWN_ROOT_MANAGERS]. */
        private val ROOT_MANAGER_PACKAGES = KNOWN_ROOT_MANAGERS.map { it.packageName }

        private const val PROBE_TTL_MS = 60_000L
        private const val MAX_OUTPUT_CHARS = 64 * 1024
    }
}
