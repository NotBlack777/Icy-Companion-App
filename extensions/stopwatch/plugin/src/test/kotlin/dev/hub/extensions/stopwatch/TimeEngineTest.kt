package dev.hub.extensions.stopwatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeEngineTest {

    @Test
    fun `stopwatch counts while running and freezes while paused`() {
        var state = StopwatchState().start(1_000L)
        assertTrue(state.running)
        assertEquals(2_500L, state.elapsedMs(3_500L))
        state = state.pause(3_500L)
        assertFalse(state.running)
        assertEquals(2_500L, state.elapsedMs(10_000L))
        state = state.start(10_000L)
        assertEquals(4_000L, state.elapsedMs(11_500L))
    }

    @Test
    fun `stopwatch start twice and pause when stopped do nothing`() {
        val started = StopwatchState().start(1_000L)
        assertEquals(started, started.start(2_000L))
        val stopped = StopwatchState()
        assertEquals(stopped, stopped.pause(5_000L))
        assertEquals(0L, stopped.elapsedMs(5_000L))
    }

    @Test
    fun `stopwatch lap records totals and splits`() {
        var state = StopwatchState().start(1_000L)
        state = state.lap(3_500L)
        state = state.lap(4_000L)
        state = state.lap(4_000L)
        assertEquals(listOf(2_500L, 3_000L, 3_000L), state.laps)
        assertEquals(2_500L, lapSplitMs(state.laps, 0))
        assertEquals(500L, lapSplitMs(state.laps, 1))
        assertEquals(0L, lapSplitMs(state.laps, 2))
        assertEquals(0L, lapSplitMs(state.laps, 9))
    }

    @Test
    fun `stopwatch lap at zero does nothing and reset clears everything`() {
        val fresh = StopwatchState().start(1_000L)
        assertTrue(fresh.lap(1_000L).laps.isEmpty())
        val used = fresh.lap(2_000L).pause(2_500L)
        val reset = used.reset()
        assertEquals(StopwatchState(), reset)
        assertFalse(reset.running)
        assertTrue(reset.laps.isEmpty())
    }

    @Test
    fun `stopwatch ignores a clock that moves backwards`() {
        val state = StopwatchState().start(5_000L)
        assertEquals(0L, state.elapsedMs(4_000L))
    }

    @Test
    fun `countdown counts down, pauses, resumes and finishes at zero`() {
        var state = CountdownState(totalMs = 60_000L)
        assertEquals(60_000L, state.remainingMs(0L))
        state = state.start(1_000L)
        assertEquals(59_000L, state.remainingMs(2_000L))
        state = state.pause(2_000L)
        assertFalse(state.running)
        assertEquals(59_000L, state.remainingMs(9_000L))
        state = state.start(9_000L)
        assertEquals(58_000L, state.remainingMs(10_000L))
        state = state.tick(67_000L)
        assertTrue(state.running)
        assertEquals(1_000L, state.remainingMs(67_000L))
        state = state.tick(68_000L)
        assertTrue(state.finished)
        assertFalse(state.running)
        assertEquals(0L, state.remainingMs(100_000L))
    }

    @Test
    fun `a finished countdown does not start again until reset`() {
        val finished = CountdownState(totalMs = 60_000L).start(0L).tick(60_000L)
        assertEquals(finished, finished.start(70_000L))
        val reset = finished.reset(180_000L)
        assertFalse(reset.finished)
        assertEquals(180_000L, reset.totalMs)
        assertEquals(180_000L, reset.remainingMs(500L))
    }

    @Test
    fun `reset clamps the timer between 1 minute and 1 hour`() {
        assertEquals(MIN_TIMER_MS, CountdownState().reset(1_000L).totalMs)
        assertEquals(MIN_TIMER_MS, CountdownState().reset(-5L).totalMs)
        assertEquals(MAX_TIMER_MS, CountdownState().reset(99_000_000L).totalMs)
        assertEquals(600_000L, CountdownState().reset(600_000L).totalMs)
    }

    @Test
    fun `timer adjustment steps by 30 seconds inside the limits`() {
        assertEquals(90_000L, adjustTimerTotal(60_000L, TIMER_STEP_MS))
        assertEquals(60_000L, adjustTimerTotal(60_000L, -TIMER_STEP_MS))
        assertEquals(MAX_TIMER_MS, adjustTimerTotal(MAX_TIMER_MS, TIMER_STEP_MS))
        assertEquals(MIN_TIMER_MS, adjustTimerTotal(MIN_TIMER_MS, -TIMER_STEP_MS))
        assertEquals(listOf(60_000L, 180_000L, 300_000L, 600_000L, 900_000L), TIMER_PRESETS_MS)
    }

    @Test
    fun `stopwatch text uses centiseconds and hours when needed`() {
        assertEquals("00:00.00", formatStopwatch(0L))
        assertEquals("00:00.00", formatStopwatch(-50L))
        assertEquals("00:01.23", formatStopwatch(1_239L))
        assertEquals("00:59.99", formatStopwatch(59_999L))
        assertEquals("01:00.00", formatStopwatch(60_000L))
        assertEquals("1:02:03.45", formatStopwatch(3_723_450L))
    }

    @Test
    fun `timer text rounds partial seconds up and supports hours`() {
        assertEquals("00:00", formatCountdown(0L))
        assertEquals("00:01", formatCountdown(1L))
        assertEquals("00:01", formatCountdown(1_000L))
        assertEquals("01:01", formatCountdown(60_001L))
        assertEquals("05:00", formatCountdown(300_000L))
        assertEquals("1:00:00", formatCountdown(3_600_000L))
        assertEquals("00:00", formatCountdown(-10L))
    }

    @Test
    fun `timer labels read naturally`() {
        assertEquals("1 min", formatTimerLabel(60_000L))
        assertEquals("5 min", formatTimerLabel(300_000L))
        assertEquals("30 s", formatTimerLabel(30_000L))
        assertEquals("1 min 30 s", formatTimerLabel(90_000L))
    }

    @Test
    fun `default timer is five minutes`() {
        val state = CountdownState()
        assertEquals(DEFAULT_TIMER_MS, state.totalMs)
        assertEquals(300_000L, state.remainingMs(0L))
    }
}
