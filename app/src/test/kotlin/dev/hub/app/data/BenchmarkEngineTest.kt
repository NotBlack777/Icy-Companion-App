package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkEngineTest {

    @Test
    fun `frame stats handles an empty run`() {
        val stats = BenchmarkEngine.frameStats(LongArray(0))
        assertEquals(0, stats.frames)
        assertEquals(0.0, stats.averageMs, 0.0001)
        assertEquals(0, stats.jankyFrames)
    }

    @Test
    fun `frame stats counts slow frames as janky`() {
        val stats = BenchmarkEngine.frameStats(longArrayOf(10_000_000L, 20_000_000L))
        assertEquals(2, stats.frames)
        assertEquals(1, stats.jankyFrames)
        assertTrue(stats.maxMs >= 20.0)
    }

    @Test
    fun `hashing returns a positive duration`() {
        val ms = BenchmarkEngine.hashFile(64 * 1024)
        assertTrue(ms >= 0)
    }

    @Test
    fun `store search runs and returns a duration`() {
        val entries = List(100) { i ->
            StoreEntry(name = "Extension $i", author = "Author", repo = "owner/repo-$i", description = "desc $i")
        }
        val ms = BenchmarkEngine.storeSearch(entries, "extension", 5)
        assertTrue(ms >= 0)
    }

    @Test
    fun `effect simulation runs and returns a duration`() {
        val ms = BenchmarkEngine.effectSimulation(2, 2, 0.5f)
        assertTrue(ms >= 0)
    }
}
