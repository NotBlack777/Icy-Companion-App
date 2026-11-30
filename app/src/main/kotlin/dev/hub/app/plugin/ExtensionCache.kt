package dev.hub.app.plugin

import dev.hub.app.data.InstalledExtension
import kotlinx.coroutines.flow.StateFlow

/**
 * Owns the plugin sessions Hub keeps loaded after the user leaves their screen.
 *
 * At most one session is [active] (the one on screen). Every other session lives in
 * [CacheStore] paused and sensor-free. The cache is memory only: when Android kills the process
 * it is gone and every extension starts closed again on the next launch.
 */
class ExtensionCache(
    private val runtime: PluginRuntime,
    limitBytes: () -> Long,
) {

    private val store = CacheStore<PluginSession>(limitBytes)

    /** The session currently on screen, if any. */
    var active: PluginSession? = null
        private set

    val snapshot: StateFlow<CacheSnapshot> = store.snapshot

    /**
     * Returns the session for [record], resuming it from the cache when it is still loaded.
     * Everything inside is cheap; the expensive class loading only happens on a real open.
     */
    fun open(record: InstalledExtension, onClose: () -> Unit): PluginRuntime.OpenResult {
        store.take(record.id)?.let { cached ->
            active = cached
            return PluginRuntime.OpenResult.Ready(cached)
        }
        val before = usedHeapBytes()
        val result = runtime.open(record, onClose)
        if (result is PluginRuntime.OpenResult.Ready) {
            // Heap growth is measured around the load, so it is an estimate. The floor covers the
            // class loader and dex mapping that exist even when the heap does not visibly grow.
            result.session.approxBytes = (usedHeapBytes() - before).coerceAtLeast(MIN_SESSION_BYTES)
            active = result.session
        }
        return result
    }

    /** Pauses the on-screen session without deciding yet whether to cache or close it. */
    fun pauseActive() {
        active?.onCached()
    }

    /** Pauses the on-screen session and keeps it in the cache. */
    fun parkActive(record: InstalledExtension): ParkResult? {
        val session = active ?: return null
        session.onCached()
        active = null
        return store.park(record.id, record.name, record.icon, session.approxBytes, session)
    }

    /** Pauses and disposes the on-screen session. */
    fun closeActive() {
        val session = active ?: return
        active = null
        session.onCached()
        session.dispose()
    }

    /** Forgets one extension: closes it when it is on screen, otherwise drops it from the cache. */
    fun drop(id: String): Boolean {
        if (active?.extensionId == id) closeActive()
        return store.remove(id)
    }

    fun clear(): Int = store.clear()

    fun isCached(id: String): Boolean = store.snapshot.value.ids.contains(id)

    private fun usedHeapBytes(): Long {
        val runtime = Runtime.getRuntime()
        return runtime.totalMemory() - runtime.freeMemory()
    }

    companion object {
        /** Lower bound for the per-extension estimate, in bytes (1.5 MiB). */
        const val MIN_SESSION_BYTES = 1_500_000L
    }
}
