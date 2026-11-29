package dev.hub.sdk

import android.Manifest

/**
 * The permissions a plugin can declare in `manifest.json` → `permissions`.
 *
 * Declaring one is not enough: Hub's own manifest already holds the Android permissions, and the
 * user approves each plugin permission individually when installing. A plugin can only ever use
 * what is in [HubContext.approvedPermissions].
 */
enum class HubPermission(
    val id: String,
    val androidPermissions: List<String>,
    val title: String,
    val description: String,
) {
    CAMERA(
        id = "camera",
        androidPermissions = listOf(Manifest.permission.CAMERA),
        title = "Camera",
        description = "Take photos and record video with the device camera.",
    ),
    LOCATION(
        id = "location",
        androidPermissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ),
        title = "Location",
        description = "Read your approximate and precise location.",
    ),
    MICROPHONE(
        id = "microphone",
        androidPermissions = listOf(Manifest.permission.RECORD_AUDIO),
        title = "Microphone",
        description = "Record audio with the device microphone.",
    ),
    VIBRATE(
        id = "vibrate",
        androidPermissions = emptyList(),
        title = "Vibrate",
        description = "Use the vibration motor for haptic feedback.",
    ),
    SENSORS(
        id = "sensors",
        androidPermissions = emptyList(),
        title = "Sensors",
        description = "Read motion and orientation sensors such as the rotation vector.",
    ),
    NOTIFICATIONS(
        id = "notifications",
        androidPermissions = listOf(Manifest.permission.POST_NOTIFICATIONS),
        title = "Notifications",
        description = "Post notifications on Android 13 and newer. Requires Android 13+.",
    ),
    WAKE_LOCK(
        id = "wake_lock",
        androidPermissions = listOf(Manifest.permission.WAKE_LOCK),
        title = "Keep awake",
        description = "Keep the screen on while this plugin is open.",
    ),
    ROOT(
        id = "root",
        androidPermissions = emptyList(),
        title = "Superuser (root)",
        description = "Run commands as root. This gives the extension total control of the device: " +
            "it can read and change anything, including your data and system files. " +
            "Only approve this for extensions whose code you trust.",
    ),
    ;

    companion object {
        private val byId = entries.associateBy { it.id }

        /** All permission ids, for manifest validation and error messages. */
        val ids: List<String> = entries.map { it.id }

        /** Resolve a manifest permission id, or null when the plugin asked for something unknown. */
        fun fromId(id: String): HubPermission? = byId[id.lowercase().trim()]
    }
}
