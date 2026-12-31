package dev.hub.app.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StoreCacheTest {

    @Test
    fun `a saved store is returned for the same url`() {
        val raw = StoreCache.encode("https://example.test/store.json", "{\"extensions\":[]}", 123L)
        assertEquals("{\"extensions\":[]}", StoreCache.decode(raw, "https://example.test/store.json"))
    }

    @Test
    fun `a saved store from another url or a broken file is ignored`() {
        val raw = StoreCache.encode("https://example.test/old.json", "abc", 1L)
        assertNull(StoreCache.decode(raw, "https://example.test/new.json"))
        assertNull(StoreCache.decode("not json", "https://example.test/store.json"))
        assertNull(StoreCache.decode(null, "https://example.test/store.json"))
        assertNull(StoreCache.decode("", "https://example.test/store.json"))
    }
}
