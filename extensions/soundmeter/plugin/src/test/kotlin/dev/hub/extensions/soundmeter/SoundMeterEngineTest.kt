package dev.hub.extensions.soundmeter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundMeterEngineTest {

    @Test
    fun `rms of silence is zero`() {
        val samples = ShortArray(8)
        assertEquals(0.0, SoundMeterEngine.rms(samples), 0.0001)
    }

    @Test
    fun `rms of a constant signal is its absolute value`() {
        val samples = ShortArray(4) { 1000 }
        assertEquals(1000.0, SoundMeterEngine.rms(samples), 0.0001)
    }

    @Test
    fun `silence becomes minus sixty dbfs`() {
        assertEquals(-60.0, SoundMeterEngine.dbFromRms(0.0), 0.0001)
    }

    @Test
    fun `full scale becomes zero dbfs`() {
        assertEquals(0.0, SoundMeterEngine.dbFromRms(Short.MAX_VALUE.toDouble()), 0.0001)
    }

    @Test
    fun `meter fill is clamped between zero and one`() {
        assertEquals(0f, SoundMeterEngine.meterFill(-100.0), 0.0001f)
        assertEquals(1f, SoundMeterEngine.meterFill(10.0), 0.0001f)
        assertTrue(SoundMeterEngine.meterFill(-30.0) in 0f..1f)
    }

    @Test
    fun `smoothing moves toward the new value`() {
        val smoothed = SoundMeterEngine.smooth(-60.0, 0.0, 0.5)
        assertEquals(-30.0, smoothed, 0.0001)
    }
}
