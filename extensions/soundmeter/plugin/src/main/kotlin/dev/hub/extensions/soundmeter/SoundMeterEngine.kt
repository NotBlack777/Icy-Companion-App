package dev.hub.extensions.soundmeter

import kotlin.math.log10
import kotlin.math.sqrt

/** Pure sound-level helpers. They are JVM-testable without a microphone. */
object SoundMeterEngine {
    /** Root mean square of [count] samples. */
    fun rms(samples: ShortArray, count: Int = samples.size): Double {
        if (count <= 0) return 0.0
        var sum = 0.0
        for (i in 0 until count.coerceAtMost(samples.size)) {
            val value = samples[i].toDouble()
            sum += value * value
        }
        return sqrt(sum / count.coerceAtMost(samples.size).coerceAtLeast(1))
    }

    /** Converts an RMS value to dBFS. A silent signal reports -60 dBFS. */
    fun dbFromRms(rms: Double, reference: Double = Short.MAX_VALUE.toDouble()): Double {
        if (rms <= 0.0 || reference <= 0.0) return -60.0
        val db = 20.0 * log10(rms / reference)
        return db.coerceIn(-60.0, 0.0)
    }

    /** Smooths a new dB value with the previous one. */
    fun smooth(previousDb: Double, newDb: Double, alpha: Double = 0.35): Double =
        previousDb + alpha * (newDb - previousDb)

    /** Turns a dBFS value into a 0..1 meter fill. */
    fun meterFill(db: Double): Float =
        ((db + 60.0) / 60.0).toFloat().coerceIn(0f, 1f)
}
