package dev.hub.app.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class UiFormatTest {

    @Test
    fun `formatBytes picks the right unit`() {
        assertEquals("0 B", formatBytes(0L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("1 KB", formatBytes(1024L))
        assertEquals("1.0 MB", formatBytes(1_048_576L))
        assertEquals("1.0 GB", formatBytes(1_073_741_824L))
    }

    @Test
    fun `formatBytes keeps one decimal for megabytes and gigabytes`() {
        assertEquals("1.5 MB", formatBytes(1_572_864L))
        assertEquals("2.0 GB", formatBytes(2_147_483_648L))
    }
}
