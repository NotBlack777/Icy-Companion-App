package dev.hub.app.data

import dev.hub.app.root.RootAuditEntry
import dev.hub.sdk.HubSdk

/**
 * Builds the plain-text diagnostics file shared by the "Share diagnostics" button.
 *
 * Everything that might contain a secret is passed through [SecretRedactor] before it is written,
 * and the caller only ever hands the result to the system share/save dialog. Nothing is sent over
 * the network by this code.
 */
object DiagnosticsReport {

    data class Environment(
        val hubVersion: String,
        val sdkVersion: String = HubSdk.VERSION,
        val apiLevel: Int = HubSdk.API_LEVEL,
        val androidVersion: String,
        val sdkInt: Int,
        val abis: List<String>,
    )

    fun build(
        environment: Environment,
        extensions: List<InstalledExtension>,
        rootLog: List<RootAuditEntry>,
    ): String = buildString {
        appendLine("Hub diagnostics")
        appendLine("Hub version: ${environment.hubVersion}")
        appendLine("Plugin SDK: ${environment.sdkVersion} (API level ${environment.apiLevel})")
        appendLine("Android: ${environment.androidVersion} (SDK ${environment.sdkInt})")
        appendLine("ABIs: ${environment.abis.joinToString(", ").ifBlank { "unknown" }}")
        appendLine()
        appendLine("Installed extensions (${extensions.size}):")
        if (extensions.isEmpty()) {
            appendLine("  none")
        } else {
            extensions.forEach { extension ->
                appendLine("  ${extension.id} ${extension.name} v${extension.version}")
                appendLine("    enabled: ${extension.enabled}")
                appendLine("    launch crashes: ${extension.launchCrashes}")
                appendLine("    permissions: ${extension.permissions.joinToString(", ").ifBlank { "none" }}")
            }
        }
        appendLine()
        appendLine("Recent root commands (${rootLog.size}):")
        if (rootLog.isEmpty()) {
            appendLine("  none")
        } else {
            rootLog.take(20).forEach { entry ->
                appendLine("  ${entry.extensionId} exit ${entry.exitCode} ${formatTime(entry.timestamp)}")
                appendLine("    ${SecretRedactor.redactArgv(entry.argv).joinToString(" ")}")
            }
        }
    }.let { SecretRedactor.redact(it) }

    private fun formatTime(timestamp: Long): String = java.text.SimpleDateFormat(
        "yyyy-MM-dd HH:mm:ss",
        java.util.Locale.US,
    ).format(java.util.Date(timestamp))
}