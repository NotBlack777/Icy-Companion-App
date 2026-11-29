package dev.hub.app.plugin

import java.io.File

/**
 * A tiny file written when a plugin launches and cleared once it has drawn its first frames.
 *
 * If Hub starts and finds the marker still present, the previous launch died inside that plugin
 * (native crash, ANR kill, OOM) and the plugin gets a strike. Two strikes disable it.
 */
class PluginSessionMarker(private val file: File) {

    fun mark(extensionId: String) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(extensionId)
        }
    }

    fun clear() {
        runCatching { file.delete() }
    }

    fun pending(): String? = runCatching {
        if (file.isFile) file.readText().trim().ifBlank { null } else null
    }.getOrNull()
}
