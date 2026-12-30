package dev.hub.app.rust

/**
 * Loads the Rust crate built in CI and exposes its JNI calls. A missing library is not fatal:
 * Phase 5 turns this into a user-facing Rust mode toggle with a Kotlin fallback.
 */
object RustBridge {

    @Volatile
    var loaded: Boolean = false
        private set

    @Volatile
    var loadError: String? = null
        private set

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

    /** Returns the native reply, or null when the library is unavailable or the call fails. */
    fun safePing(): String? =
        if (!loaded) {
            null
        } else {
            try {
                ping()
            } catch (error: Throwable) {
                loadError = error.toString()
                null
            }
        }
}
