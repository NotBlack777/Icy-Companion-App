package dev.hub.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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

    suspend fun record(extensionId: String, capability: String, foreground: Boolean) {
        val event = PermissionUsageEvent(
            capability = capability.trim().lowercase(),
            timestamp = System.currentTimeMillis(),
            foreground = foreground,
        )
        store.edit { prefs ->
            val all = decode(prefs).toMutableMap()
            all[extensionId] = appendUsage(all[extensionId].orEmpty(), event)
            prefs[HubKeys.PERMISSION_USAGE] = json.encodeToString(UsageFile.serializer(), UsageFile(all))
        }
    }

    suspend fun clear(extensionId: String) {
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
    }
}

/** Appends one event and drops the oldest so at most [max] are kept. */
internal fun appendUsage(
    saved: List<PermissionUsageEvent>,
    event: PermissionUsageEvent,
    max: Int = PermissionUsageLog.MAX_EVENTS,
): List<PermissionUsageEvent> = (saved + event).takeLast(max)
