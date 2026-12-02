package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionUsageLogTest {

    private fun event(index: Int, foreground: Boolean = true) = PermissionUsageEvent(
        capability = "sensors",
        timestamp = index.toLong(),
        foreground = foreground,
    )

    @Test
    fun `events keep their order and the newest is last`() {
        val list = (1..3).fold(emptyList<PermissionUsageEvent>()) { acc, i -> appendUsage(acc, event(i)) }
        assertEquals(listOf(1L, 2L, 3L), list.map { it.timestamp })
    }

    @Test
    fun `the ring buffer keeps only the newest hundred events`() {
        val list = (1..150).fold(emptyList<PermissionUsageEvent>()) { acc, i -> appendUsage(acc, event(i)) }
        assertEquals(PermissionUsageLog.MAX_EVENTS, list.size)
        assertEquals(51L, list.first().timestamp)
        assertEquals(150L, list.last().timestamp)
    }

    @Test
    fun `a smaller bound is honoured for tests and callers`() {
        val list = (1..5).fold(emptyList<PermissionUsageEvent>()) { acc, i ->
            appendUsage(acc, event(i), max = 2)
        }
        assertEquals(listOf(4L, 5L), list.map { it.timestamp })
    }

    @Test
    fun `background use is recorded as such`() {
        val list = appendUsage(emptyList(), event(1, foreground = false))
        assertFalse(list.single().foreground)
        assertTrue(appendUsage(list, event(2)).last().foreground)
    }
}
