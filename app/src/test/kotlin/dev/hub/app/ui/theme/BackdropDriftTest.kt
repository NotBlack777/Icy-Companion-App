package dev.hub.app.ui.theme

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackdropDriftTest {

    @Test
    fun `no elapsed time moves nothing`() {
        assertEquals(0f, advanceBackdropDrift(0f, 0f), 0.0001f)
        assertEquals(1.5f, advanceBackdropDrift(1.5f, 0f), 0.0001f)
    }

    @Test
    fun `one full period returns to the start`() {
        val start = 0.7f
        val after = advanceBackdropDrift(start, BACKDROP_PERIOD_SECONDS)
        assertTrue("after=$after start=$start", abs(after - start) < 0.001f)
    }

    @Test
    fun `many ticks stay inside one loop`() {
        var angle = 0f
        repeat(10_000) { angle = advanceBackdropDrift(angle, 0.083f) }
        assertTrue("angle=$angle", angle >= 0f && angle < TWO_PI)
    }

    @Test
    fun `negative elapsed time does not move backwards`() {
        assertEquals(0.5f, advanceBackdropDrift(0.5f, -10f), 0.0001f)
    }
}
