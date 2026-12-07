package dev.hub.app.plugin

import dev.hub.app.data.InstalledExtension
import dev.hub.app.data.SessionFootprint
import dev.hub.sdk.HubPermission
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    private var activeSession: PluginSession? = null

    private val _activeId = MutableStateFlow<String?>(null)

    /** The id of the extension on screen, used for its refresh-rate override. */
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    /** The session currently on screen, if any. */
    var active: PluginSession?
        get() = activeSession
        private set(value) {
            activeSession = value
            _activeId.value = value?.extensionId
        }

    val snapshot: StateFlow<CacheSnapshot> = store.snapshot

    /**
     * Returns the session for [record], resuming it from the cache when it is still loaded.
     * Everything inside is cheap; the expensive class loading only happens on a real open.
     */
    fun open(record: InstalledExtension, onClose: () -> Unit): PluginRuntime.OpenResult {
        store.take(record.id)?.let { cached ->
            // The code on disk is replaced by an update, so a session from an older version (or a
            // different entry class) is closed instead of being drawn under the new name. The
            // approved permissions are compared too: a session parked before a revoke (or held
            // aside by the leave dialog) must not come back with the revoked access still live.
            if (cached.extension.version == record.version &&
                cached.extension.entryClass == record.entryClass &&
                cached.hubContext.approvedPermissions == approvedFor(record)
            ) {
                active = cached
                return PluginRuntime.OpenResult.Ready(cached)
            }
            discard(cached)
        }
        val before = usedHeapBytes()
        val result = runtime.open(record, onClose)
        if (result is PluginRuntime.OpenResult.Ready) {
            // Heap growth is measured around the load, so it is an estimate. A plugin that reuses
            // classes Hub already has grows the heap by almost nothing, and the old flat 1.5 MB
            // floor reported a small game as 1.4 MB; SessionFootprint keeps the number honest.
            result.session.approxBytes = SessionFootprint.estimate(usedHeapBytes() - before)
            active = result.session
        }
        return result
    }

    /**
     * Pauses the on-screen session and hands it over, so the caller can decide to cache or close
     * it. Nothing is drawn while the answer is pending, and the plugin is already paused.
     */
    fun detachActive(): PluginSession? {
        val session = active ?: return null
        active = null
        session.onCached()
        return session
    }

    /** Keeps a detached session in the cache. */
    fun park(record: InstalledExtension, session: PluginSession): ParkResult =
        store.park(record.id, record.name, record.icon, session.approxBytes, session)

    /** Closes a detached session for good. */
    fun discard(session: PluginSession) {
        session.onCached()
        session.dispose()
    }

    /** Pauses and disposes the on-screen session. */
    fun closeActive() {
        detachActive()?.let { discard(it) }
    }

    /** Closes the session only when it is still the one on screen (used when a screen goes away). */
    fun closeIfActive(session: PluginSession) {
        if (active === session) closeActive()
    }

    /** Forgets one extension: closes it when it is on screen, otherwise drops it from the cache. */
    fun drop(id: String): Boolean {
        if (active?.extensionId == id) closeActive()
        return store.remove(id)
    }

    /** Drops a cached (not on-screen) session so it reopens with fresh permissions. */
    fun dropCached(id: String): Boolean {
        if (active?.extensionId == id) return false
        return store.remove(id)
    }

    fun clear(): Int = store.clear()

    /** The permissions a freshly opened session of [record] would get, from the saved record. */
    private fun approvedFor(record: InstalledExtension): Set<HubPermission> =
        record.permissions.mapNotNull { HubPermission.fromId(it) }.toSet()

    fun isCached(id: String): Boolean = store.snapshot.value.ids.contains(id)

    private fun usedHeapBytes(): Long {
        val runtime = Runtime.getRuntime()
        return runtime.totalMemory() - runtime.freeMemory()
    }
}
