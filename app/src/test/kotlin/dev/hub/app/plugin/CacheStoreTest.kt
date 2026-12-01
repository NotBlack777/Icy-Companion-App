package dev.hub.app.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheStoreTest {

    private class FakeSession(override val extensionId: String) : CacheableSession {
        var pauseCalls = 0
        var resumeCalls = 0
        var disposeCalls = 0
        val disposed: Boolean get() = disposeCalls > 0

        override fun onCached() {
            pauseCalls++
        }

        override fun onRestored() {
            resumeCalls++
        }

        override fun dispose() {
            disposeCalls++
        }
    }

    private val mb = 1024L * 1024L

    private fun store(limitMb: Int = 100) = CacheStore<FakeSession> { limitMb * mb }

    @Test
    fun `a parked extension is paused and stays loaded`() {
        val session = FakeSession("compass")
        val result = store().park("compass", "Compass", "\uD83E\uDDED", 10 * mb, session)

        assertTrue(result.cached)
        assertEquals(1, session.pauseCalls)
        assertEquals(0, session.resumeCalls)
        assertFalse(session.disposed)
        assertEquals("compass", result.info?.id)
    }

    @Test
    fun `taking a cached extension resumes it and empties the cache`() {
        val session = FakeSession("compass")
        val cached = store()
        cached.park("compass", "Compass", "\uD83E\uDDED", 10 * mb, session)

        assertSame(session, cached.take("compass"))
        assertEquals(1, session.resumeCalls)
        assertFalse(session.disposed)
        assertTrue(cached.snapshot.value.entries.isEmpty())
    }

    @Test
    fun `parking over the limit evicts and disposes the oldest extension`() {
        val cached = store(limitMb = 100)
        val old = FakeSession("old")
        val newer = FakeSession("newer")
        val incoming = FakeSession("incoming")

        cached.park("old", "Old", "1", 40 * mb, old)
        cached.park("newer", "Newer", "2", 40 * mb, newer)
        val result = cached.park("incoming", "Incoming", "3", 40 * mb, incoming)

        assertTrue(result.cached)
        assertEquals(listOf("old"), result.evicted.map { it.id })
        assertTrue(old.disposed)
        assertFalse(newer.disposed)
        assertFalse(incoming.disposed)
        assertEquals(setOf("newer", "incoming"), cached.snapshot.value.ids)
    }

    @Test
    fun `an extension bigger than the limit is closed instead of cached`() {
        val session = FakeSession("huge")
        val cached = store(limitMb = 32)
        val result = cached.park("huge", "Huge", "x", 64 * mb, session)

        assertFalse(result.cached)
        assertTrue(session.disposed)
        assertTrue(result.evicted.isEmpty())
        assertTrue(cached.snapshot.value.entries.isEmpty())
    }

    @Test
    fun `removing or clearing the cache disposes the sessions`() {
        val first = FakeSession("first")
        val second = FakeSession("second")
        val cached = store()
        cached.park("first", "First", "1", 5 * mb, first)
        cached.park("second", "Second", "2", 5 * mb, second)

        assertTrue(cached.remove("first"))
        assertTrue(first.disposed)
        assertFalse(second.disposed)
        assertFalse(cached.remove("first"))

        assertEquals(1, cached.clear())
        assertTrue(second.disposed)
        assertTrue(cached.snapshot.value.entries.isEmpty())
        assertTrue(cached.snapshot.value.ids.isEmpty())
    }

    @Test
    fun `parking the same id twice drops the older session`() {
        val first = FakeSession("same")
        val second = FakeSession("same")
        val cached = store()
        cached.park("same", "Same", "1", 5 * mb, first)
        cached.park("same", "Same", "1", 5 * mb, second)

        assertTrue(first.disposed)
        assertFalse(second.disposed)
        assertEquals(1, cached.snapshot.value.entries.size)
    }

    @Test
    fun `taking an id that is not cached returns null`() {
        assertNull(store().take("missing"))
    }
}
