package dev.hub.app.data

import dev.hub.app.theme.EffectTypes
import java.io.File
import java.security.MessageDigest
import kotlin.math.cos
import kotlin.math.sin

/** One measured benchmark result shown on the benchmark screen. */
data class BenchmarkResult(
    val name: String,
    val durationMs: Long,
    val detail: String = "",
)

/** Pure, testable parts of the benchmark screen. */
object BenchmarkEngine {

    /** A small summary of a frame-time run. */
    data class FrameStats(
        val frames: Int,
        val averageMs: Double,
        val maxMs: Double,
        val jankyFrames: Int,
    )

    /** Turns nanosecond frame gaps into a readable summary. 16.67 ms is one 60 Hz frame. */
    fun frameStats(frameNanos: LongArray): FrameStats {
        if (frameNanos.isEmpty()) return FrameStats(0, 0.0, 0.0, 0)
        val ms = frameNanos.map { it / 1_000_000.0 }
        val average = ms.average()
        val max = ms.maxOrNull() ?: 0.0
        val janky = ms.count { it > 16.67 }
        return FrameStats(frameNanos.size, average, max, janky)
    }

    /** SHA-256 of [sizeBytes] bytes written to a temporary file. Returns elapsed milliseconds. */
    fun hashFile(sizeBytes: Int): Long {
        val file = File.createTempFile("hub-bench", ".bin")
        try {
            file.outputStream().use { out ->
                val chunk = ByteArray(64 * 1024)
                var written = 0
                while (written < sizeBytes) {
                    val n = minOf(chunk.size, sizeBytes - written)
                    out.write(chunk, 0, n)
                    written += n
                }
            }
            val start = System.nanoTime()
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest()
            return (System.nanoTime() - start) / 1_000_000
        } finally {
            file.delete()
        }
    }

    /** Runs [iterations] store searches over [entries] and returns elapsed milliseconds. */
    fun storeSearch(entries: List<StoreEntry>, query: String, iterations: Int): Long {
        val start = System.nanoTime()
        repeat(iterations.coerceAtLeast(1)) {
            StoreCatalog.arrange(entries, query, StoreSort.NAME)
        }
        return (System.nanoTime() - start) / 1_000_000
    }

    /**
     * Runs a CPU-heavy stand-in for the background effect draw: particle counts, trig and
     * hashing for [iterations] frames and [layers] effect layers.
     */
    fun effectSimulation(iterations: Int, layers: Int, density: Float): Long {
        val start = System.nanoTime()
        val safeLayers = layers.coerceIn(1, EffectTypes.MAX_LAYERS)
        val safeDensity = if (density.isNaN()) 0f else density.coerceIn(0f, 1f)
        val count = (EffectTypes.MAX_PARTICLES * safeDensity).toInt().coerceIn(0, EffectTypes.MAX_PARTICLES)
        var acc = 0.0
        repeat(iterations.coerceAtLeast(1)) { frame ->
            repeat(safeLayers) { layer ->
                repeat(count) { i ->
                    val a = hash01(i, layer + frame)
                    val b = hash01(i, layer + frame + 7)
                    acc += sin(a * 6.2831853f) * cos(b * 6.2831853f) + (i + layer + frame) * 0.000001
                }
            }
        }
        // Keep the result observable so the compiler cannot drop the loop.
        if (acc.isNaN()) throw IllegalStateException("benchmark failed")
        return (System.nanoTime() - start) / 1_000_000
    }

    private fun hash01(index: Int, salt: Int): Float {
        var x = index * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        return (x and 0x7fffffff) / 2147483647f
    }
}
