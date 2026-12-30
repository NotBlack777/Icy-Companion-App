package dev.hub.extensions.stopwatch

import java.util.Locale

/** Stopwatch state with the monotonic clock passed in, so every rule is JVM-testable. */
data class StopwatchState(
    val running: Boolean = false,
    val accumulatedMs: Long = 0L,
    val startedAtMs: Long = 0L,
    /** Total elapsed time at each lap, in the order the laps were taken. */
    val laps: List<Long> = emptyList(),
) {
    fun elapsedMs(nowMs: Long): Long {
        val live = if (running) (nowMs - startedAtMs).coerceAtLeast(0L) else 0L
        return (accumulatedMs + live).coerceAtLeast(0L)
    }

    fun start(nowMs: Long): StopwatchState =
        if (running) this else copy(running = true, startedAtMs = nowMs)

    fun pause(nowMs: Long): StopwatchState =
        if (!running) this else copy(running = false, accumulatedMs = elapsedMs(nowMs), startedAtMs = 0L)

    fun reset(): StopwatchState = StopwatchState()

    /** Adds the current total as a lap. A lap at zero does nothing. */
    fun lap(nowMs: Long): StopwatchState {
        val total = elapsedMs(nowMs)
        if (total <= 0L) return this
        return copy(laps = laps + total)
    }
}

/** Time between the previous lap and lap [index]. */
fun lapSplitMs(laps: List<Long>, index: Int): Long {
    if (index !in laps.indices) return 0L
    val previous = if (index == 0) 0L else laps[index - 1]
    return (laps[index] - previous).coerceAtLeast(0L)
}

/** Timer state with the same injected clock. [tick] marks it finished when time runs out. */
data class CountdownState(
    val totalMs: Long = DEFAULT_TIMER_MS,
    val remainingAtStartMs: Long = totalMs,
    val running: Boolean = false,
    val startedAtMs: Long = 0L,
    val finished: Boolean = false,
) {
    fun remainingMs(nowMs: Long): Long {
        if (finished) return 0L
        val live = if (running) (nowMs - startedAtMs).coerceAtLeast(0L) else 0L
        return (remainingAtStartMs - live).coerceIn(0L, totalMs)
    }

    fun start(nowMs: Long): CountdownState {
        if (running || finished) return this
        if (remainingAtStartMs <= 0L) return copy(finished = true)
        return copy(running = true, startedAtMs = nowMs)
    }

    fun pause(nowMs: Long): CountdownState =
        if (!running) this else copy(running = false, remainingAtStartMs = remainingMs(nowMs), startedAtMs = 0L)

    /** Call while running: stops and marks [finished] once no time is left. */
    fun tick(nowMs: Long): CountdownState {
        if (!running) return this
        return if (remainingMs(nowMs) <= 0L) {
            copy(running = false, remainingAtStartMs = 0L, startedAtMs = 0L, finished = true)
        } else {
            this
        }
    }

    /** Stops the timer and sets a new duration, clamped to the allowed range. */
    fun reset(totalMs: Long): CountdownState {
        val safe = totalMs.coerceIn(MIN_TIMER_MS, MAX_TIMER_MS)
        return CountdownState(totalMs = safe, remainingAtStartMs = safe)
    }
}

const val MIN_TIMER_MS = 60_000L
const val MAX_TIMER_MS = 3_600_000L
const val TIMER_STEP_MS = 30_000L
const val DEFAULT_TIMER_MS = 5 * 60_000L
val TIMER_PRESETS_MS: List<Long> = listOf(60_000L, 180_000L, 300_000L, 600_000L, 900_000L)

/** Adds or removes [deltaMs], keeping the timer between 1 minute and 1 hour. */
fun adjustTimerTotal(totalMs: Long, deltaMs: Long): Long =
    (totalMs + deltaMs).coerceIn(MIN_TIMER_MS, MAX_TIMER_MS)

/** Stopwatch text: `MM:SS.cc`, or `H:MM:SS.cc` after one hour. */
fun formatStopwatch(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val centis = (safe % 1000L) / 10L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
    } else {
        String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
    }
}

/** Timer text: `MM:SS`, or `H:MM:SS` after one hour. Partial seconds round up to the next second. */
fun formatCountdown(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = (safe + 999L) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/** Label for a preset or adjusted duration, for example "1 min" or "1 min 30 s". */
fun formatTimerLabel(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val totalSeconds = safe / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return when {
        seconds == 0L -> "$minutes min"
        minutes == 0L -> "$seconds s"
        else -> "$minutes min $seconds s"
    }
}
