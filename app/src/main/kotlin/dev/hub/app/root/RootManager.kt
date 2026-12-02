package dev.hub.app.root

import android.content.Context
import dev.hub.app.data.HubSettings
import dev.hub.app.data.SecretRedactor
import dev.hub.sdk.RootResult
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
    @Suppress("unused") private val context: Context,
    private val settingsProvider: () -> HubSettings,
    private val audit: RootAuditLog,
) {

    enum class Status { UNKNOWN, GRANTED, DENIED, UNAVAILABLE }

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
                run(argv.map(::quote).joinToString(" "), liveDecision.timeoutMs)
            }
        }
        // A failed audit write must never turn a completed command into a failure.
        runCatching { audit.record(extensionId, extensionName, argv, if (started) result.exitCode else -1) }
        return result
    }

    private suspend fun run(command: String, timeoutMs: Long): RootResult = withContext(Dispatchers.IO) {
        coroutineScope {
            try {
                val process = ProcessBuilder("su", "-c", command).start()
                process.outputStream.close()
                val stdout = async { process.inputStream.bufferedReader().use { readLimited(it) } }
                val stderr = async { process.errorStream.bufferedReader().use { readLimited(it) } }
                val finished = process.waitFor(timeoutMs.coerceIn(1_000L, 60_000L), TimeUnit.MILLISECONDS)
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
                    RootResult(-1, out, err.ifBlank { "Command timed out after ${timeoutMs}ms." })
                } else {
                    RootResult(process.exitValue(), out, err)
                }
            } catch (e: Exception) {
                RootResult(-1, "", "Could not start su: ${e.message ?: e::class.java.simpleName}")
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
        val result = run("id", 8_000L)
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

        private const val PROBE_TTL_MS = 60_000L
        private const val MAX_OUTPUT_CHARS = 64 * 1024
    }
}
