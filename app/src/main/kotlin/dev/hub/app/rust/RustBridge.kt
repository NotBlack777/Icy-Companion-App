package dev.hub.app.rust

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

    fun safePing(): String? =
        if (!loaded) null else try { ping() } catch (e: Throwable) { loadError = e.toString(); null }
}
