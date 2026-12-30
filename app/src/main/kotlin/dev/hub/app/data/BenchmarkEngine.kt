package dev.hub.app.data

import dev.hub.app.performance.EffectTask
import dev.hub.app.rust.RustBridge
import dev.hub.app.performance.HashTask
import dev.hub.app.performance.KotlinEffectTask
import dev.hub.app.performance.KotlinHashTask
import dev.hub.app.performance.KotlinStoreSearchTask
import dev.hub.app.performance.RustEffectTask
import dev.hub.app.performance.RustHashTask
import dev.hub.app.performance.RustStoreSearchTask
import dev.hub.app.performance.StoreSearchTask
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
    fun hashFile(sizeBytes: Int, rustMode: Boolean = false): Long {
        val input = ByteArray(sizeBytes.coerceAtLeast(0))
        val task: HashTask = if (rustMode && RustBridge.loaded) RustHashTask else KotlinHashTask
        val start = System.nanoTime()
        task.sha256(input)
        return (System.nanoTime() - start) / 1_000_000
    }

    /** Runs [iterations] store searches over [entries] and returns elapsed milliseconds. */
    fun storeSearch(entries: List<StoreEntry>, query: String, iterations: Int, rustMode: Boolean = false): Long {
        val task: StoreSearchTask = if (rustMode && RustBridge.loaded) RustStoreSearchTask else KotlinStoreSearchTask
        val start = System.nanoTime()
        repeat(iterations.coerceAtLeast(1)) {
            task.search(entries, query, StoreSort.NAME)
        }
        return (System.nanoTime() - start) / 1_000_000
    }

    /**
     * Runs a CPU-heavy stand-in for the background effect draw: particle counts, trig and
     * hashing for [iterations] frames and [layers] effect layers.
     */
    fun effectSimulation(iterations: Int, layers: Int, density: Float, rustMode: Boolean = false): Long {
        val task: EffectTask = if (rustMode && RustBridge.loaded) RustEffectTask else KotlinEffectTask
        val start = System.nanoTime()
        task.run(iterations, layers, density)
        return (System.nanoTime() - start) / 1_000_000
    }

    private fun hash01(index: Int, salt: Int): Float {
        var x = index * 374761393 + salt * 668265263
        x = (x xor (x ushr 13)) * 1274126177
        return (x and 0x7fffffff) / 2147483647f
    }
}
