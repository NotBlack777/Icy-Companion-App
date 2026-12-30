package dev.hub.app.rust

import dev.hub.app.plugin.PluginSessionMarker
import java.io.File

object RustBridge {

    @Volatile
    var loaded: Boolean = false
        private set

    @Volatile
    var loadError: String? = null
        private set

    /**
     * Marker file written while a Rust call is in progress. If Hub starts and finds it still
     * present, the previous launch died inside native code; Rust mode is turned off then.
     */
    @Volatile
    var crashMarker: PluginSessionMarker? = null

    init {
        try {
            System.loadLibrary("hub_rust")
            loaded = true
        } catch (error: Throwable) {
            loadError = error.toString()
        }
    }

    @JvmStatic
    external fun ping(): String

    @JvmStatic
    external fun sha256(input: ByteArray): ByteArray

    @JvmStatic
    external fun storeSearch(
        names: Array<String>,
        authors: Array<String>,
        repos: Array<String>,
        descriptions: Array<String>,
        addedAt: Array<String>,
        releaseDates: Array<String>,
        query: String,
        sort: Int,
    ): IntArray

    @JvmStatic
    external fun effectSimulation(iterations: Int, layers: Int, density: Float): Double

    /** Debug-only native hook. It aborts the process, so the crash marker stays for the next start. */
    @JvmStatic
    external fun crashOnPurpose()

    /** Writes the crash marker before the native abort. Used only by the debug screen. */
    fun crashOnPurposeForTest(): Boolean {
        if (!loaded) return false
        markRustCall()
        return try {
            crashOnPurpose()
            true
        } finally {
            clearRustCall()
        }
    }

    fun safePing(): String? =
        if (!loaded) null else try {
            markRustCall()
            ping()
        } catch (e: Throwable) {
            loadError = e.toString()
            null
        } finally {
            clearRustCall()
        }

    fun markRustCall() {
        crashMarker?.mark("rust")
    }

    fun clearRustCall() {
        crashMarker?.clear()
    }

    @Suppress("unused")
    fun crashMarkerFile(root: File): File = File(root, ".rust-crash")
}
