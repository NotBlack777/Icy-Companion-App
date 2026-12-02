package dev.hub.app.store

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class StoreCacheTest {

    @Test
    fun writeThenReadReturnsBodyWhenUrlMatches() {
        val file = File.createTempFile("store-cache", ".txt")
        file.deleteOnExit()
        val cache = StoreCache(file)
        kotlinx.coroutines.runBlocking {
            cache.write("https://example.com/store.json", "{\"title\":\"Hub\"}")
            val body = cache.read("https://example.com/store.json")
            assertEquals("{\"title\":\"Hub\"}", body)
        }
    }

    @Test
    fun readReturnsNullWhenUrlDiffers() {
        val file = File.createTempFile("store-cache", ".txt")
        file.deleteOnExit()
        val cache = StoreCache(file)
        kotlinx.coroutines.runBlocking {
            cache.write("https://a.example/store.json", "body")
            assertNull(cache.read("https://b.example/store.json"))
        }
    }

    @Test
    fun readReturnsNullWhenFileMissing() {
        val file = File.createTempFile("store-cache", ".txt")
        file.delete()
        val cache = StoreCache(file)
        kotlinx.coroutines.runBlocking {
            assertNull(cache.read("https://example.com/store.json"))
        }
    }

    @Test
    fun writeOverwritesPreviousContent() {
        val file = File.createTempFile("store-cache", ".txt")
        file.deleteOnExit()
        val cache = StoreCache(file)
        kotlinx.coroutines.runBlocking {
            cache.write("https://example.com/store.json", "old")
            cache.write("https://example.com/store.json", "new")
            assertEquals("new", cache.read("https://example.com/store.json"))
        }
    }

    @Test
    fun bodyWithNewlinesIsPreserved() {
        val file = File.createTempFile("store-cache", ".txt")
        file.deleteOnExit()
        val cache = StoreCache(file)
        val body = "{\n  \"title\": \"Hub\"\n}"
        kotlinx.coroutines.runBlocking {
            cache.write("https://example.com/store.json", body)
            assertEquals(body, cache.read("https://example.com/store.json"))
        }
    }
}
