package dev.hub.app.performance

import dev.hub.app.data.StoreEntry
import dev.hub.app.data.StoreSort
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ParityTest {

    @Test
    fun `hash results match`() {
        val input = ByteArray(1024) { (it * 37).toByte() }
        assertArrayEquals(KotlinHashTask.sha256(input), RustHashTask.sha256(input))
    }

    @Test
    fun `store search results match for every sort`() {
        val entries = List(50) { i ->
            StoreEntry(
                name = "Extension $i",
                author = "Author ${i % 7}",
                repo = "owner/repo-$i",
                description = "description $i",
                addedAt = if (i % 3 == 0) "2024-01-${(i % 28) + 1}" else "",
            )
        }
        val releaseDates = entries.associate { it.repo to "2024-02-${(it.name.length % 28) + 1}" }
        for (sort in StoreSort.entries) {
            val kotlin = KotlinStoreSearchTask.search(entries, "extension", sort, releaseDates)
            val rust = RustStoreSearchTask.search(entries, "extension", sort, releaseDates)
            assertEquals(kotlin, rust)
        }
    }

    @Test
    fun `effect results match`() {
        assertEquals(
            KotlinEffectTask.run(4, 2, 0.6f),
            RustEffectTask.run(4, 2, 0.6f),
            0.0,
        )
    }
}
