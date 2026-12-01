package dev.hub.app.plugin

import dev.hub.app.data.CacheEviction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The part of a plugin session the cache needs. Kept tiny and free of Android types so the LRU
 * bookkeeping can be tested on a plain JVM with a fake session.
 */
interface CacheableSession {

    val extensionId: String

    /** Pause the plugin: release sensors, stop timers, stop using the CPU. */
    fun onCached()

    /** Take the plugin out of the cache. The host calls this when it is about to draw it again. */
    fun onRestored()

    /** Throw the plugin away for good. */
    fun dispose()
}

/** What Settings and the home screen need to show about one cached extension. */
data class CachedExtensionInfo(
    val id: String,
    val name: String,
    val icon: String,
    /** Always an estimate, see [ExtensionCache]. */
    val approxBytes: Long,
)

data class CacheSnapshot(val entries: List<CachedExtensionInfo> = emptyList()) {
    val totalBytes: Long get() = entries.sumOf { it.approxBytes }
    val ids: Set<String> get() = entries.mapTo(HashSet()) { it.id }
}

/**
 * [cached] is false when the extension was too big for the limit and had to be closed instead of
 * parked. [evicted] lists the extensions dropped to make room, oldest first.
 */
data class ParkResult(
    val cached: Boolean,
    val evicted: List<CachedExtensionInfo>,
    val info: CachedExtensionInfo?,
)

/**
 * Keeps plugin sessions loaded but paused, least recently used first, and drops the oldest ones
 * when the total estimate goes over the limit. All plugin callbacks run outside the lock.
 */
class CacheStore<S : CacheableSession>(private val limitBytes: () -> Long) {

    private class Entry<S : CacheableSession>(val info: CachedExtensionInfo, val session: S)

    private val entries = LinkedHashMap<String, Entry<S>>()
    private val lock = Any()
    private val state = MutableStateFlow(CacheSnapshot())

    val snapshot: StateFlow<CacheSnapshot> = state

    /** Removes a cached session, resumes it and hands it back so the host can draw it again. */
    fun take(id: String): S? {
        var session: S? = null
        synchronized(lock) {
            val entry = entries.remove(id)
            if (entry != null) {
                session = entry.session
                publishLocked()
            }
        }
        val taken = session ?: return null
        taken.onRestored()
        return taken
    }

    /**
     * Pauses [session] and keeps it as the most recently used entry, evicting older ones when the
     * estimate no longer fits. A session that does not fit at all is disposed instead.
     */
    fun park(id: String, name: String, icon: String, approxBytes: Long, session: S): ParkResult {
        val info = CachedExtensionInfo(id, name, icon, approxBytes.coerceAtLeast(0L))
        val evicted = mutableListOf<CachedExtensionInfo>()
        val dropped = mutableListOf<S>()
        var cached = false
        synchronized(lock) {
            val limit = limitBytes().coerceAtLeast(1L)
            val existing = entries.values.filter { it.info.id != id }
            val plan = CacheEviction.plan(
                existing = existing.map { it.info.id to it.info.approxBytes },
                incomingBytes = info.approxBytes,
                limitBytes = limit,
            )
            if (plan.keepIncoming) {
                for (evictId in plan.evictIds) {
                    val entry = entries.remove(evictId) ?: continue
                    evicted += entry.info
                    dropped += entry.session
                }
                entries.remove(id)?.let { dropped += it.session }
                entries[id] = Entry(info, session)
                cached = true
            }
            publishLocked()
        }
        dropped.forEach { runCatching { it.dispose() } }
        if (!cached) {
            runCatching { session.dispose() }
            return ParkResult(cached = false, evicted = evicted, info = null)
        }
        session.onCached()
        return ParkResult(cached = true, evicted = evicted, info = info)
    }

    /** Drops one cached session. Returns true when it was cached. */
    fun remove(id: String): Boolean {
        var session: S? = null
        synchronized(lock) {
            val entry = entries.remove(id)
            if (entry != null) {
                session = entry.session
                publishLocked()
            }
        }
        val removed = session ?: return false
        runCatching { removed.dispose() }
        return true
    }

    /** Drops every cached session and returns how many there were. */
    fun clear(): Int {
        val removed = mutableListOf<S>()
        synchronized(lock) {
            entries.values.forEach { removed += it.session }
            entries.clear()
            publishLocked()
        }
        removed.forEach { runCatching { it.dispose() } }
        return removed.size
    }

    private fun publishLocked() {
        state.value = CacheSnapshot(entries.values.map { it.info })
    }
}
