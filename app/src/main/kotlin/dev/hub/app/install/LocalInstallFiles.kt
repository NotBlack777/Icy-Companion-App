package dev.hub.app.install

import dev.hub.app.github.GitHubClient

/**
 * Limits and checks for a build picked on this device. The files come from a content URI, so the
 * size is bounded before anything is copied, exactly like a downloaded release.
 */
object LocalInstallFiles {

    const val MAX_APK_BYTES: Long = GitHubClient.MAX_PLUGIN_BYTES
    const val MAX_MANIFEST_BYTES: Long = 512L * 1024

    /**
     * Checks the two picked files before they are read. An unknown size (-1) is allowed: the copy
     * still stops at the limit. Returns a message for the user, or null when both look usable.
     */
    fun problem(
        apkName: String?,
        manifestName: String?,
        apkBytes: Long,
        manifestBytes: Long,
    ): String? {
        if (apkName.isNullOrBlank()) {
            return "That file has no name, so Hub cannot tell it is an APK. Pick the .apk again."
        }
        if (!apkName.endsWith(".apk", ignoreCase = true)) {
            return "Pick the compiled plugin file (a .apk). Hub read \"$apkName\"."
        }
        if (manifestName.isNullOrBlank() || !manifestName.endsWith(".json", ignoreCase = true)) {
            return "Pick the manifest.json that belongs to that plugin. Hub read " +
                "\"${manifestName ?: "a file without a name"}\"."
        }
        if (apkBytes > MAX_APK_BYTES) {
            return "That APK is too large (${apkBytes / 1_048_576} MB). Hub limits plugins to " +
                "${MAX_APK_BYTES / 1_048_576} MB."
        }
        if (manifestBytes > MAX_MANIFEST_BYTES) {
            return "That manifest.json is larger than Hub expects."
        }
        return null
    }

    /**
     * Local builds carry no `extension.sig`, so they are only allowed while Developer mode is on.
     * Checked before any file is opened, not only in the screen that offers the picker.
     */
    fun developerModeProblem(developerMode: Boolean): String? =
        if (developerMode) {
            null
        } else {
            "Installing a local APK needs Developer mode.\n\nTurn on Settings → Extensions → " +
                "Developer mode, then pick the file again."
        }
}
