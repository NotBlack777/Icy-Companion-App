package dev.hub.app.install

import dev.hub.app.data.ExtensionManifest
import dev.hub.app.data.parseVersionOrNull
import dev.hub.sdk.HubPermission

/** Field-level checks on a plugin manifest. Returns human-readable problems, empty when valid. */
object ManifestValidator {

    private val ID = Regex("^[a-z][a-z0-9]{0,31}(?:[._-][a-z0-9]{1,32}){0,6}$")
    // Hub keeps `<id>.staging` and `<id>.previous` beside the live directory of `<id>`, so an id
    // with those suffixes would collide with another extension's install directory.
    private val RESERVED_ID_SUFFIX = Regex(".*[.](staging|previous|rollback)$")
    private val ENTRY_CLASS = Regex("^[A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)+$")

    fun validate(manifest: ExtensionManifest): List<String> {
        val problems = mutableListOf<String>()

        if (!ID.matches(manifest.id)) {
            problems += "id must be lowercase letters, digits, dots, dashes or underscores and start with a letter (got \"${manifest.id}\")."
        } else if (RESERVED_ID_SUFFIX.matches(manifest.id)) {
            problems += "id must not end with .staging, .previous or .rollback: Hub uses those names for its own temporary directories."
        }
        if (manifest.name.isBlank() || manifest.name.length > 48) {
            problems += "name must be between 1 and 48 characters."
        }
        if (parseVersionOrNull(manifest.version) == null) {
            problems += "version must look like 1.2.3 (got \"${manifest.version}\")."
        }
        if (!ENTRY_CLASS.matches(manifest.entryClass)) {
            problems += "entryClass must be a fully qualified class name such as com.example.MyExtension."
        }
        if (manifest.icon.length > 16) {
            problems += "icon must be short: an emoji or one or two characters."
        }
        if (manifest.author.length > 64) {
            problems += "author must be 64 characters or fewer."
        }
        if (manifest.description.length > 400) {
            problems += "description must be 400 characters or fewer."
        }
        if (parseVersionOrNull(manifest.minHubVersion) == null) {
            problems += "minHubVersion must look like 1.0.0 (got \"${manifest.minHubVersion}\")."
        }

        val unknown = manifest.permissionIds.filter { HubPermission.fromId(it) == null }
        if (unknown.isNotEmpty()) {
            problems += "unknown permissions: ${unknown.joinToString()}. Supported permissions are ${HubPermission.ids.joinToString()}."
        }
        if (manifest.permissionIds.size > 12) {
            problems += "a plugin may request at most 12 permissions."
        }

        return problems
    }
}
