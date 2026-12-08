package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StorageUsageTest {

    @Test
    fun `total adds data and cache`() {
        assertEquals(3_000L, StorageUsage(dataBytes = 2_000, cacheBytes = 1_000).totalBytes)
        assertEquals(0L, StorageUsage().totalBytes)
    }

    @Test
    fun `rows list the biggest extension first`() {
        val rows = storageRows(
            mapOf(
                "small" to StorageUsage(dataBytes = 10),
                "big" to StorageUsage(cacheBytes = 5_000),
                "medium" to StorageUsage(dataBytes = 300),
            ),
        )
        assertEquals(listOf("big", "medium", "small"), rows.map { it.first })
    }

    @Test
    fun `equal sizes fall back to the id so the order is stable`() {
        val rows = storageRows(
            mapOf(
                "b" to StorageUsage(dataBytes = 1),
                "a" to StorageUsage(dataBytes = 1),
            ),
        )
        assertEquals(listOf("a", "b"), rows.map { it.first })
    }
}
