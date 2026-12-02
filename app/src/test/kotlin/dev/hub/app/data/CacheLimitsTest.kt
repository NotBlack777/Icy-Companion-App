package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheLimitsTest {

    private val mb = 1024L * 1024L

    @Test
    fun `auto limit is a fraction of free ram`() {
        // 4 GiB free -> 256 MiB, which is the automatic ceiling.
        assertEquals(256, CacheLimits.autoLimitMb(4096L * mb))
        // 1 GiB free -> 64 MiB.
        assertEquals(64, CacheLimits.autoLimitMb(1024L * mb))
    }

    @Test
    fun `auto limit never drops below the minimum or above the maximum`() {
        assertEquals(CacheLimits.MIN_MB, CacheLimits.autoLimitMb(64L * mb))
        assertEquals(CacheLimits.MAX_AUTO_MB, CacheLimits.autoLimitMb(64_000L * mb))
        assertTrue(CacheLimits.MAX_AUTO_MB <= CacheLimits.MAX_MB)
    }

    @Test
    fun `auto limit falls back when the device reports no memory`() {
        assertEquals(CacheLimits.DEFAULT_MB, CacheLimits.autoLimitMb(0L))
        assertEquals(CacheLimits.DEFAULT_MB, CacheLimits.autoLimitMb(-1L))
    }

    @Test
    fun `manual limits are clamped into the allowed range`() {
        assertEquals(CacheLimits.MIN_MB, CacheLimits.clampMb(0))
        assertEquals(CacheLimits.MIN_MB, CacheLimits.clampMb(CacheLimits.MIN_MB - 1))
        assertEquals(200, CacheLimits.clampMb(200))
        assertEquals(CacheLimits.MAX_MB, CacheLimits.clampMb(CacheLimits.MAX_MB + 1))
        assertEquals(CacheLimits.MAX_MB, CacheLimits.clampMb(Int.MAX_VALUE))
    }

    @Test
    fun `limits are converted to bytes with the clamp applied`() {
        assertEquals(CacheLimits.MIN_MB * mb, CacheLimits.bytes(1))
        assertEquals(200 * mb, CacheLimits.bytes(200))
        assertEquals(CacheLimits.MAX_MB * mb, CacheLimits.bytes(999_999))
    }

    @Test
    fun `a remembered choice keeps or closes the extension`() {
        assertEquals(CacheBehavior.ALWAYS, CacheLimits.rememberedBehavior(keepInCache = true))
        assertEquals(CacheBehavior.NEVER, CacheLimits.rememberedBehavior(keepInCache = false))
        assertEquals(CacheBehavior.ASK, CacheBehavior.fromId(null))
        assertEquals(CacheBehavior.NEVER, CacheBehavior.fromId("NEVER"))
    }

    @Test
    fun `eviction drops the oldest entries first`() {
        val plan = CacheEviction.plan(
            existing = listOf("oldest" to 30 * mb, "middle" to 30 * mb, "newest" to 30 * mb),
            incomingBytes = 50 * mb,
            limitBytes = 100 * mb,
        )
        assertTrue(plan.keepIncoming)
        assertEquals(listOf("oldest", "middle"), plan.evictIds)
    }

    @Test
    fun `eviction keeps everything when the incoming entry fits`() {
        val plan = CacheEviction.plan(
            existing = listOf("a" to 10 * mb),
            incomingBytes = 10 * mb,
            limitBytes = 100 * mb,
        )
        assertTrue(plan.keepIncoming)
        assertTrue(plan.evictIds.isEmpty())
    }

    @Test
    fun `an entry bigger than the whole limit is not cached`() {
        val plan = CacheEviction.plan(
            existing = listOf("a" to 10 * mb),
            incomingBytes = 200 * mb,
            limitBytes = 100 * mb,
        )
        assertFalse(plan.keepIncoming)
        assertTrue(plan.evictIds.isEmpty())
    }

    @Test
    fun `eviction may drop everything and still fit`() {
        val plan = CacheEviction.plan(
            existing = listOf("a" to 90 * mb, "b" to 90 * mb),
            incomingBytes = 20 * mb,
            limitBytes = 100 * mb,
        )
        assertTrue(plan.keepIncoming)
        assertEquals(listOf("a", "b"), plan.evictIds)
    }

    @Test
    fun `stepping changes the limit by one step and stays in range`() {
        assertEquals(CacheLimits.MIN_MB + CacheLimits.STEP_MB, CacheLimits.stepMb(CacheLimits.MIN_MB, 1))
        assertEquals(CacheLimits.MIN_MB, CacheLimits.stepMb(CacheLimits.MIN_MB, -1))
        assertEquals(CacheLimits.MAX_MB, CacheLimits.stepMb(CacheLimits.MAX_MB, 1))
        assertEquals(CacheLimits.MAX_MB - CacheLimits.STEP_MB, CacheLimits.stepMb(CacheLimits.MAX_MB, -1))
        assertEquals(128, CacheLimits.stepMb(112, 1))
    }

    @Test
    fun `direction is clamped to plus or minus one`() {
        assertEquals(CacheLimits.stepMb(100, 5), CacheLimits.stepMb(100, 1))
        assertEquals(CacheLimits.stepMb(100, -5), CacheLimits.stepMb(100, -1))
    }

    @Test
    fun `snapping lands on the nearest step`() {
        assertEquals(CacheLimits.MIN_MB, CacheLimits.snapMb(CacheLimits.MIN_MB))
        assertEquals(CacheLimits.MIN_MB + CacheLimits.STEP_MB, CacheLimits.snapMb(CacheLimits.MIN_MB + CacheLimits.STEP_MB / 2 + 1))
        assertEquals(CacheLimits.MIN_MB + CacheLimits.STEP_MB, CacheLimits.snapMb(CacheLimits.MIN_MB + CacheLimits.STEP_MB / 2))
        assertEquals(CacheLimits.MAX_MB, CacheLimits.snapMb(CacheLimits.MAX_MB + 1000))
        assertEquals(CacheLimits.MIN_MB, CacheLimits.snapMb(0))
    }

    @Test
    fun `usage fraction is zero for empty or invalid input`() {
        assertEquals(0f, CacheLimits.usageFraction(0L, 100L))
        assertEquals(0f, CacheLimits.usageFraction(50L, 0L))
        assertEquals(0f, CacheLimits.usageFraction(50L, -1L))
    }

    @Test
    fun `usage fraction clamps to the zero to one range`() {
        assertEquals(0.5f, CacheLimits.usageFraction(50L, 100L), 0.0001f)
        assertEquals(1f, CacheLimits.usageFraction(200L, 100L), 0.0001f)
    }
}
