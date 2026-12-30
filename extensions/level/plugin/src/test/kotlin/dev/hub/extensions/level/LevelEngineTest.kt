package dev.hub.extensions.level

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class LevelEngineTest {

    @Test
    fun `gravity straight up gives zero tilt`() {
        val (pitch, roll) = LevelEngine.tiltFromGravity(0f, 0f, 9.8f)
        assertEquals(0.0, pitch, 0.001)
        assertEquals(0.0, roll, 0.001)
    }

    @Test
    fun `gravity on its side gives about ninety degrees`() {
        val (pitch, roll) = LevelEngine.tiltFromGravity(9.8f, 0f, 0f)
        assertTrue(abs(pitch) > 89.0)
        assertEquals(0.0, roll, 0.001)
    }

    @Test
    fun `rotation vector produces tilt`() {
        val values = floatArrayOf(0f, 0f, 0f, 1f)
        val tilt = LevelEngine.tiltFromRotationVector(values)
        assertNotNull(tilt)
        assertTrue(abs(tilt!!.first) < 1.0)
        assertTrue(abs(tilt.second) < 1.0)
    }

    @Test
    fun `too few rotation values returns null`() {
        assertNull(LevelEngine.tiltFromRotationVector(floatArrayOf(1f, 2f)))
    }

    @Test
    fun `bubble offset is clamped to the circle`() {
        val (x, y) = LevelEngine.bubbleOffset(100.0, 100.0)
        assertTrue(x in -0.85f..0.85f)
        assertTrue(y in -0.85f..0.85f)
        assertEquals(0f, LevelEngine.bubbleOffset(0.0, 0.0).first, 0.0001f)
    }
}
