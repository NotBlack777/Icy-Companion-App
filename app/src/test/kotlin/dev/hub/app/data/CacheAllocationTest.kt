package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CacheAllocationTest {

    @Test
    fun `one press of an arrow moves by sixteen megabytes`() {
        assertEquals(144, CacheLimits.stepMb(128, +1))
        assertEquals(112, CacheLimits.stepMb(128, -1))
        assertEquals(116, CacheLimits.stepMb(100, +1))
        assertEquals(84, CacheLimits.stepMb(100, -1))
    }

    @Test
    fun `the arrows stop at the range ends`() {
        assertEquals(CacheLimits.MIN_MB, CacheLimits.stepMb(CacheLimits.MIN_MB, -1))
        assertEquals(CacheLimits.MAX_MB, CacheLimits.stepMb(CacheLimits.MAX_MB, +1))
    }

    @Test
    fun `an out of range stored value is clamped before stepping`() {
        assertEquals(CacheLimits.MIN_MB + CacheLimits.STEP_MB, CacheLimits.stepMb(-500, +1))
        assertEquals(CacheLimits.MAX_MB, CacheLimits.stepMb(99_999, +1))
    }

    @Test
    fun `the slider snaps to its own steps`() {
        assertEquals(32, CacheLimits.snapMb(32))
        assertEquals(48, CacheLimits.snapMb(41))
        assertEquals(48, CacheLimits.snapMb(48))
        assertEquals(96, CacheLimits.snapMb(100))
        assertEquals(CacheLimits.MAX_MB, CacheLimits.snapMb(1_000))
        assertEquals(CacheLimits.MIN_MB, CacheLimits.snapMb(0))
    }

    @Test
    fun `every snapped value is reachable by the arrows`() {
        var value = CacheLimits.MIN_MB
        var presses = 0
        while (value < CacheLimits.MAX_MB) {
            value = CacheLimits.stepMb(value, +1)
            presses++
        }
        assertEquals("32 MB to 512 MB in 16 MB steps", 30, presses)
        assertEquals(CacheLimits.MAX_MB, value)
    }

    @Test
    fun `the usage bar is empty, partial and full`() {
        assertEquals(0f, CacheLimits.usageFraction(0, 100 * 1024L * 1024L))
        assertEquals(0f, CacheLimits.usageFraction(50_000_000L, 0))
        assertEquals(0.5f, CacheLimits.usageFraction(64L * 1024 * 1024, 128L * 1024 * 1024))
        // A cache larger than a freshly lowered limit must not overflow the bar.
        assertEquals(1f, CacheLimits.usageFraction(500L * 1024 * 1024, 32L * 1024 * 1024))
    }
}
