package dev.hub.extensions.level

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.sqrt

/** Pure tilt helpers for the bubble level. */
object LevelEngine {
    /** Pitch and roll in degrees from a gravity/accelerometer vector. */
    fun tiltFromGravity(x: Float, y: Float, z: Float): Pair<Double, Double> {
        val roll = Math.toDegrees(atan2(y.toDouble(), z.toDouble()))
        val pitch = Math.toDegrees(atan2(-x.toDouble(), hypot(y.toDouble(), z.toDouble())))
        return pitch to roll
    }

    /**
     * Pitch and roll in degrees from an Android rotation vector (x, y, z, optional w).
     * The math is done here in plain Kotlin so it can be unit-tested on the JVM.
     */
    fun tiltFromRotationVector(values: FloatArray): Pair<Double, Double>? {
        if (values.size < 3) return null
        val x = values[0].toDouble()
        val y = values[1].toDouble()
        val z = values[2].toDouble()
        val w = if (values.size >= 4) values[3].toDouble() else sqrt((1.0 - x * x - y * y - z * z).coerceAtLeast(0.0))
        // Rotation matrix from the unit quaternion (x, y, z, w), row-major.
        val r10 = 2.0 * (x * y + z * w)
        val r11 = 1.0 - 2.0 * (x * x + z * z)
        val r20 = 2.0 * (x * z - y * w)
        val r21 = 2.0 * (y * z + x * w)
        val r22 = 1.0 - 2.0 * (x * x + y * y)
        val pitch = Math.toDegrees(asin((-r21).coerceIn(-1.0, 1.0)))
        val roll = Math.toDegrees(atan2(-r20, r22))
        return pitch to roll
    }

    /** Bubble position inside a unit circle for the given tilt. */
    fun bubbleOffset(pitch: Double, roll: Double, scale: Double = 0.04): Pair<Float, Float> {
        val x = (roll * scale).toFloat().coerceIn(-0.85f, 0.85f)
        val y = (pitch * scale).toFloat().coerceIn(-0.85f, 0.85f)
        return x to y
    }
}
