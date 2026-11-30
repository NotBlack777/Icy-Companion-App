package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionFootprintTest {

    @Test
    fun `a load that reused Hub classes is not reported as megabytes`() {
        // The old fixed floor was 1.5 MB, which is where the compass's "1.4 MB" came from.
        assertEquals(SessionFootprint.BASE_BYTES, SessionFootprint.estimate(0))
        assertEquals(131_072L, SessionFootprint.estimate(0))
        assertTrue(SessionFootprint.estimate(0) < 200_000L)
    }

    @Test
    fun `a shrinking heap falls back to the class loader cost`() {
        assertEquals(SessionFootprint.BASE_BYTES, SessionFootprint.estimate(-8_000_000))
    }

    @Test
    fun `real growth is kept and rounded up`() {
        // 40_000 bytes of real growth would round to nothing useful, so the floor applies.
        assertEquals(SessionFootprint.BASE_BYTES, SessionFootprint.estimate(40_000))
        assertEquals(200_704L, SessionFootprint.estimate(200_000))
        assertEquals(2_097_152L, SessionFootprint.estimate(2_097_152))
    }

    @Test
    fun `every estimate is a whole number of kilobytes`() {
        listOf(-1L, 0L, 1L, 131_073L, 999_999L, 5_000_001L).forEach { growth ->
            assertEquals(0L, SessionFootprint.estimate(growth) % SessionFootprint.GRANULARITY_BYTES)
        }
    }
}
