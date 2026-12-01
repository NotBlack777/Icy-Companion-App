package dev.hub.app.root

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import dev.hub.app.data.HubKeys
import dev.hub.app.data.SecretRedactor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class RootAuditEntry(
    val extensionId: String,
    val extensionName: String,
    val argv: List<String>,
    val exitCode: Int,
    val timestamp: Long,
)

/** The last [MAX_ENTRIES] root commands, shown in Settings → Security. */
class RootAuditLog(
    private val store: DataStore<Preferences>,
    private val json: Json,
) {

    val entries: Flow<List<RootAuditEntry>> = store.data.map { decode(it[HubKeys.ROOT_LOG]) }

    suspend fun record(extensionId: String, extensionName: String, argv: List<String>, exitCode: Int) {
        val entry = RootAuditEntry(
            extensionId = extensionId,
            extensionName = extensionName,
            argv = SecretRedactor.redactArgv(argv).map { it.take(200) }.take(16),
            exitCode = exitCode,
            timestamp = System.currentTimeMillis(),
        )
        store.edit { prefs ->
            val current = decode(prefs[HubKeys.ROOT_LOG])
            val updated = (listOf(entry) + current).take(MAX_ENTRIES)
            prefs[HubKeys.ROOT_LOG] = json.encodeToString(updated)
        }
    }

    suspend fun clear() = store.edit { it.remove(HubKeys.ROOT_LOG) }

    private fun decode(raw: String?): List<RootAuditEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString<List<RootAuditEntry>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    companion object {
        const val MAX_ENTRIES = 100
    }
}
