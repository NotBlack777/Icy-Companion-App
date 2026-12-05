package dev.hub.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One capability use: what was used, when, and whether the extension was on screen. */
@Serializable
data class PermissionUsageEvent(
    /** A [dev.hub.sdk.HubPermission.id]; never an argument, a command or any content. */
    val capability: String,
    val timestamp: Long,
    val foreground: Boolean,
    val kind: String = "unknown",
)

@Serializable
private data class UsageFile(val events: Map<String, List<PermissionUsageEvent>> = emptyMap())

/**
 * A bounded record of which capabilities each extension actually used.
 *
 * Only the capability id matters here: no command arguments, no values, no URLs are ever written,
 * so the log can be shown to the user without leaking anything a plugin handled. Each extension
 * keeps its last [MAX_EVENTS] uses as a ring buffer, which bounds both the stored size and what the
 * permission page has to render.
 */
class PermissionUsageLog(
    private val store: DataStore<Preferences>,
    private val json: Json,
) {

    val events: Flow<Map<String, List<PermissionUsageEvent>>> = store.data
        .map { decode(it) }
        .distinctUntilChanged()

    suspend fun eventsFor(extensionId: String): List<PermissionUsageEvent> =
        decode(store.data.first())[extensionId].orEmpty()

    private val gates = ConcurrentHashMap<String, Mutex>()
    private val generations = ConcurrentHashMap<String, Long>()
    private val recent = ConcurrentHashMap<Triple<String, String, Boolean>, Pair<Long, Long>>()

    /** Called before launching the asynchronous write, so a clear can invalidate queued writes. */
    fun generation(extensionId: String): Long = generations[extensionId] ?: 0L

    suspend fun record(extensionId: String, capability: String, foreground: Boolean, generation: Long, kind: String) {
        gates.computeIfAbsent(extensionId) { Mutex() }.withLock {
            if (generation != generation(extensionId)) return
            val key = Triple(extensionId, capability.trim().lowercase(), foreground)
            val now = System.currentTimeMillis()
            val last = recent[key]
            if (last != null && last.first == generation && now - last.second in 0 until COALESCE_WINDOW_MS) return
            recordLocked(extensionId, capability, foreground, now, kind)
            recent[key] = generation to now
        }
    }

    private suspend fun recordLocked(extensionId: String, capability: String, foreground: Boolean, now: Long, kind: String) {
        val event = PermissionUsageEvent(
            capability = capability.trim().lowercase(),
            timestamp = now,
            foreground = foreground,
            kind = kind,
        )
        store.edit { prefs ->
            val all = decode(prefs).toMutableMap()
            all[extensionId] = appendUsage(all[extensionId].orEmpty(), event)
            prefs[HubKeys.PERMISSION_USAGE] = json.encodeToString(UsageFile.serializer(), UsageFile(all))
        }
    }

    suspend fun clear(extensionId: String) {
        gates.computeIfAbsent(extensionId) { Mutex() }.withLock {
        generations[extensionId] = generation(extensionId) + 1
        recent.keys.removeAll { it.first == extensionId }
        store.edit { prefs ->
            val all = decode(prefs)
            if (!all.containsKey(extensionId)) return@edit
            val next = all - extensionId
            if (next.isEmpty()) {
                prefs.remove(HubKeys.PERMISSION_USAGE)
            } else {
                prefs[HubKeys.PERMISSION_USAGE] =
                    json.encodeToString(UsageFile.serializer(), UsageFile(next))
            }
        }
        }
    }

    private fun decode(prefs: Preferences): Map<String, List<PermissionUsageEvent>> {
        val raw = prefs[HubKeys.PERMISSION_USAGE] ?: return emptyMap()
        return try {
            json.decodeFromString(UsageFile.serializer(), raw).events
        } catch (_: Exception) {
            emptyMap() // A broken log must never stop Hub from starting.
        }
    }

    companion object {
        const val MAX_EVENTS = 100
        const val COALESCE_WINDOW_MS = 60_000L
    }
}

/** Appends one event and drops the oldest so at most [max] are kept. */
internal fun appendUsage(
    saved: List<PermissionUsageEvent>,
    event: PermissionUsageEvent,
    max: Int = PermissionUsageLog.MAX_EVENTS,
): List<PermissionUsageEvent> = (saved.filterNot {
    it.capability == event.capability && it.foreground == event.foreground &&
        event.timestamp - it.timestamp in 0 until PermissionUsageLog.COALESCE_WINDOW_MS
} + event).takeLast(max)
