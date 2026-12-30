package dev.hub.app.rust

import dev.hub.app.plugin.PluginSessionMarker
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RustCrashResetTest {

    @Test
    fun `no marker leaves Rust mode alone`() = runBlocking {
        val marker = PluginSessionMarker(File.createTempFile("rust-crash", ".marker"))
        var disabled = false
        val reset = RustCrashReset.resetIfNeeded(marker) { disabled = true }
        assertFalse(reset)
        assertFalse(disabled)
    }

    @Test
    fun `a pending marker disables Rust mode and clears the marker`() = runBlocking {
        val file = File.createTempFile("rust-crash", ".marker")
        val marker = PluginSessionMarker(file)
        marker.mark("rust")
        var disabled = false
        val reset = RustCrashReset.resetIfNeeded(marker) { disabled = true }
        assertTrue(reset)
        assertTrue(disabled)
        assertEquals(null, marker.pending())
    }
}
