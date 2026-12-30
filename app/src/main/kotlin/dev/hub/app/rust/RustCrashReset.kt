package dev.hub.app.rust

import dev.hub.app.plugin.PluginSessionMarker

/**
 * Turns Rust mode off when the previous launch died inside a Rust call.
 *
 * The marker is written before each Rust call and cleared after it returns. A marker that is still
 * present at startup means the process died in native code, so [disableRustMode] is called.
 */
object RustCrashReset {

    suspend fun resetIfNeeded(
        marker: PluginSessionMarker,
        disableRustMode: suspend () -> Unit,
    ): Boolean {
        if (marker.pending() == null) return false
        disableRustMode()
        marker.clear()
        return true
    }
}
