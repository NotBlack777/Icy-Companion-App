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

@Serializable
private data class RegistryFile(val extensions: List<InstalledExtension> = emptyList())

/**
 * The extension registry. It lives in DataStore as one JSON document because the registry is tiny
 * (a few dozen rows at most) and always read as a whole for the home grid.
 */
class ExtensionRepository(
    private val store: DataStore<Preferences>,
    private val json: Json,
) {

    val extensions: Flow<List<InstalledExtension>> = store.data
        .map { decode(it) }
        .map { list -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }) }
        .distinctUntilChanged()

    suspend fun snapshot(): List<InstalledExtension> = decode(store.data.first())

    suspend fun get(id: String): InstalledExtension? = snapshot().firstOrNull { it.id == id }

    suspend fun upsert(extension: InstalledExtension) {
        store.edit { prefs ->
            val list = decode(prefs).toMutableList()
            val index = list.indexOfFirst { it.id == extension.id }
            if (index >= 0) list[index] = extension else list.add(extension)
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(RegistryFile.serializer(), RegistryFile(list))
        }
    }

    /**
     * Writes [extension] only if the stored record still matches what the caller verified against.
     *
     * [expectedPinnedKey] is the publisher key pinned when the install was prepared, and
     * [expectedRecordPresent] says whether that preview updated an existing record. A blank key
     * with an absent expectation means the id must still be uninstalled; a blank key with a
     * present expectation means the old record must still be unpinned. The check and the write
     * happen inside one DataStore edit, so a concurrent install or uninstall cannot slip between
     * them. Returns false when the registry no longer matches, in which case nothing was written.
     */
    suspend fun upsertIfPinMatches(
        extension: InstalledExtension,
        expectedPinnedKey: String?,
        expectedRecordPresent: Boolean,
    ): Boolean {
        var saved = false
        store.edit { prefs ->
            val list = decode(prefs)
            val current = list.firstOrNull { it.id == extension.id }
            if (!PublisherKeys.pinMatches(current, expectedPinnedKey, expectedRecordPresent)) return@edit
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(
                RegistryFile.serializer(),
                RegistryFile(list.filterNot { it.id == extension.id } + extension),
            )
            saved = true
        }
        return saved
    }

    /**
     * Puts [previous] back only while [current] is still the stored record. Used to undo a registry
     * write when the matching files could not be published, without clobbering a later change.
     */
    suspend fun restoreIfCurrent(current: InstalledExtension, previous: InstalledExtension?): Boolean {
        var restored = false
        store.edit { prefs ->
            val list = decode(prefs)
            val index = list.indexOfFirst { it.id == current.id }
            if (index < 0 || list[index] != current) return@edit
            val next = if (previous == null) {
                list.filterNot { it.id == current.id }
            } else {
                list.toMutableList().apply { set(index, previous) }
            }
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(RegistryFile.serializer(), RegistryFile(next))
            restored = true
        }
        return restored
    }

    suspend fun remove(id: String): InstalledExtension? {
        var removed: InstalledExtension? = null
        store.edit { prefs ->
            val list = decode(prefs)
            removed = list.firstOrNull { it.id == id }
            prefs[HubKeys.EXTENSIONS] =
                json.encodeToString(RegistryFile.serializer(), RegistryFile(list.filterNot { it.id == id }))
        }
        return removed
    }

    suspend fun setEnabled(id: String, enabled: Boolean) {
        update(id) {
            if (enabled) it.copy(enabled = true, launchCrashes = 0) else it.copy(enabled = false)
        }
    }

    /**
     * Records a launch failure. Two failures in a row disable the plugin so a broken extension
     * cannot trap the user in a crash loop. Returns the updated record.
     *
     * [crash] is what the details dialog shows. Passing null keeps the previous record instead of
     * erasing the only evidence of the last failure.
     */
    suspend fun recordLaunchCrash(id: String, crash: CrashInfo? = null): InstalledExtension? {
        var updated: InstalledExtension? = null
        store.edit { prefs ->
            val list = decode(prefs)
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) return@edit
            val current = list[index]
            val crashes = current.launchCrashes + 1
            val next = current.copy(
                launchCrashes = crashes,
                enabled = !(crashes >= MAX_LAUNCH_CRASHES),
                lastCrash = crash ?: current.lastCrash,
            )
            val mutable = list.toMutableList()
            mutable[index] = next
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(RegistryFile.serializer(), RegistryFile(mutable))
            updated = next
        }
        return updated
    }

    suspend fun clearLaunchCrashes(id: String) = update(id) { it.copy(launchCrashes = 0) }

    /** Replaces the approved permission list for one extension (used by revoke). */
    suspend fun setPermissions(id: String, permissions: List<String>) =
        update(id) { it.copy(permissions = permissions) }

    /**
     * Adds [permissionIds] to the existing saved grants for [id], keeping previously saved
     * permissions even if Android denies a re-request for some of them. Duplicate ids (matched
     * case-insensitively) are not added twice.
     */
    suspend fun addPermissions(id: String, permissionIds: List<String>): List<String>? {
        var saved: List<String>? = null
        store.edit { prefs ->
            val list = decode(prefs)
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) return@edit
            val current = list[index]
            val merged = current.permissions.toMutableList()
            permissionIds.forEach { id ->
                val normalized = id.trim().lowercase()
                if (normalized.isNotEmpty() && !merged.any { it.trim().equals(normalized, ignoreCase = true) }) {
                    merged.add(id)
                }
            }
            val next = current.copy(permissions = merged)
            val mutable = list.toMutableList()
            mutable[index] = next
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(RegistryFile.serializer(), RegistryFile(mutable))
            saved = next.permissions
        }
        return saved
    }

    /**
     * Removes one permission from the record as it is saved right now, inside a single serialized
     * write, and returns the permissions that were saved (null when the record is gone). Reading
     * the current record here, instead of trusting a snapshot taken when the dialog opened, means
     * two revokes in a row both stick.
     */
    suspend fun revokePermission(id: String, permissionId: String): List<String>? {
        var saved: List<String>? = null
        store.edit { prefs ->
            val list = decode(prefs)
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) return@edit
            val next = list[index].copy(
                permissions = revokeFrom(list[index].permissions, permissionId),
            )
            val mutable = list.toMutableList()
            mutable[index] = next
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(RegistryFile.serializer(), RegistryFile(mutable))
            saved = next.permissions
        }
        return saved
    }

    /**
     * Re-adds one permission the user turned back on, inside a single serialized write, and
     * returns the permissions that were saved (null when the record is gone).
     */
    suspend fun grantPermission(id: String, permissionId: String): List<String>? {
        var saved: List<String>? = null
        store.edit { prefs ->
            val list = decode(prefs)
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) return@edit
            val next = list[index].copy(
                permissions = grantInto(list[index].permissions, permissionId),
            )
            val mutable = list.toMutableList()
            mutable[index] = next
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(RegistryFile.serializer(), RegistryFile(mutable))
            saved = next.permissions
        }
        return saved
    }

    suspend fun setLatestVersion(id: String, version: String?) =
        update(id) { it.copy(latestVersion = version) }

    /** Turns the startup auto-updater on or off for one extension ("don't auto-update"). */
    suspend fun setAutoUpdate(id: String, enabled: Boolean) =
        update(id) { it.copy(autoUpdate = enabled) }

    /**
     * Replaces the record after a rollback, but only while it still matches what the rollback
     * verified against. Returns false when the extension was uninstalled or re-pinned meanwhile.
     *
     * Version-related fields (name, version, entryClass, icon, author, description, releaseTag,
     * installedAt, latestVersion) come from the rollback manifest. All other fields (autoUpdate,
     * enabled, permissions) are preserved from the CURRENT stored record, so a stale snapshot
     * (e.g. from the Home sheet) cannot overwrite the user's latest settings.
     *
     * Permissions are the intersection of the current stored record's approved permissions and the
     * manifest's requested permission IDs, so a revoked permission stays revoked.
     */
    suspend fun commitRollback(
        extension: InstalledExtension,
        manifestPermissionIds: List<String>,
        expectedPinnedKey: String?,
        rollbackTimestamp: Long,
    ): Boolean {
        var saved = false
        store.edit { prefs ->
            val list = decode(prefs)
            val current = list.firstOrNull { it.id == extension.id } ?: return@edit
            if (!PublisherKeys.pinMatches(current, expectedPinnedKey, expectedRecordPresent = true)) return@edit
            // Derive rolled-back permissions from the CURRENT stored record.
            val rolledBackPermissions = rollbackPermissions(current.permissions, manifestPermissionIds)
            // Preserve autoUpdate, enabled and other current fields; only update version-related
            // fields from the rollback manifest.
            val rolledBack = current.copy(
                name = extension.name,
                version = extension.version,
                entryClass = extension.entryClass,
                icon = extension.icon,
                permissions = rolledBackPermissions,
                author = extension.author,
                description = extension.description,
                releaseTag = null,
                installedAt = rollbackTimestamp,
                latestVersion = null,
            )
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(
                RegistryFile.serializer(),
                RegistryFile(list.filterNot { it.id == extension.id } + rolledBack),
            )
            saved = true
        }
        return saved
    }

    private suspend fun update(id: String, change: (InstalledExtension) -> InstalledExtension) {
        store.edit { prefs ->
            val list = decode(prefs)
            val index = list.indexOfFirst { it.id == id }
            if (index < 0) return@edit
            val mutable = list.toMutableList()
            mutable[index] = change(mutable[index])
            prefs[HubKeys.EXTENSIONS] = json.encodeToString(RegistryFile.serializer(), RegistryFile(mutable))
        }
    }

    private fun decode(prefs: Preferences): List<InstalledExtension> {
        val raw = prefs[HubKeys.EXTENSIONS] ?: return emptyList()
        return try {
            json.decodeFromString(RegistryFile.serializer(), raw).extensions
        } catch (_: Exception) {
            emptyList() // A corrupted registry must never prevent Hub from starting.
        }
    }

    companion object {
        const val MAX_LAUNCH_CRASHES = 2
    }
}

/** One permission removed, matched case-insensitively; the rest of the list is kept as it is. */
internal fun revokeFrom(saved: List<String>, permissionId: String): List<String> =
    saved.filterNot { it.equals(permissionId, ignoreCase = true) }

/**
 * One permission added back, matched case-insensitively. An id that is already saved (in any
 * casing) is not duplicated, and blank ids are ignored.
 */
internal fun grantInto(saved: List<String>, permissionId: String): List<String> {
    val id = permissionId.trim().lowercase()
    if (id.isEmpty() || saved.any { it.trim().equals(id, ignoreCase = true) }) return saved
    return saved + id
}

/**
 * What a rollback may keep: the permissions approved now that the older manifest also asks for.
 * A revoked permission is absent from [approved] and therefore stays revoked.
 */
internal fun rollbackPermissions(approved: List<String>, requested: List<String>): List<String> =
    approved.filter { id -> requested.any { it.equals(id, ignoreCase = true) } }

