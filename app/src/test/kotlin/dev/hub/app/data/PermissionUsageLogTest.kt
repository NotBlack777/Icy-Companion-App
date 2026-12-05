package dev.hub.app.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionUsageLogTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun `clear invalidates queued writes and allows subsequent ones`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val store = PreferenceDataStoreFactory.create(scope = scope) { File(temp.root, "usage.preferences_pb") }
            val log = PermissionUsageLog(store, Json)
            val old = log.generation("plugin")
            log.record("plugin", "camera", true, old, "request")
            log.clear("plugin")
            log.record("plugin", "camera", true, old, "request")
            assertTrue(log.eventsFor("plugin").isEmpty())
            log.record("plugin", "camera", true, log.generation("plugin"), "request")
            assertEquals("request", log.eventsFor("plugin").single().kind)
        } finally {
            scope.cancel()
        }
    }

    private fun event(index: Int, foreground: Boolean = true) = PermissionUsageEvent(
        capability = "sensors",
        timestamp = index.toLong() * PermissionUsageLog.COALESCE_WINDOW_MS,
        foreground = foreground,
    )

    @Test
    fun `events keep their order and the newest is last`() {
        val list = (1..3).fold(emptyList<PermissionUsageEvent>()) { acc, i -> appendUsage(acc, event(i)) }
        assertEquals(listOf(1L, 2L, 3L).map { it * PermissionUsageLog.COALESCE_WINDOW_MS }, list.map { it.timestamp })
    }

    @Test
    fun `the ring buffer keeps only the newest hundred events`() {
        val list = (1..150).fold(emptyList<PermissionUsageEvent>()) { acc, i -> appendUsage(acc, event(i)) }
        assertEquals(PermissionUsageLog.MAX_EVENTS, list.size)
        assertEquals(51L * PermissionUsageLog.COALESCE_WINDOW_MS, list.first().timestamp)
        assertEquals(150L * PermissionUsageLog.COALESCE_WINDOW_MS, list.last().timestamp)
    }

    @Test
    fun `a smaller bound is honoured for tests and callers`() {
        val list = (1..5).fold(emptyList<PermissionUsageEvent>()) { acc, i ->
            appendUsage(acc, event(i), max = 2)
        }
        assertEquals(listOf(4L, 5L).map { it * PermissionUsageLog.COALESCE_WINDOW_MS }, list.map { it.timestamp })
    }

    @Test
    fun `a matching event inside the window replaces the earlier entry`() {
        val old = event(1)
        val other = old.copy(capability = "camera")
        val background = old.copy(foreground = false)
        val newest = old.copy(timestamp = old.timestamp + 1)
        assertEquals(listOf(other, background, newest), appendUsage(listOf(old, other, background), newest))
    }

    @Test
    fun `background use is recorded as such`() {
        val list = appendUsage(emptyList(), event(1, foreground = false))
        assertFalse(list.single().foreground)
        assertTrue(appendUsage(list, event(2)).last().foreground)
    }
}
