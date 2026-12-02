package dev.hub.app.install

import android.os.Build
import dev.hub.app.data.ExtensionManifest
import dev.hub.sdk.HubSdk

/**
 * Checks whether an extension can run on this device before it is installed. Returns a plain-language
 * reason when something is incompatible, or null when the install may proceed.
 */
object CompatibilityChecker {

    data class Device(
        val sdkInt: Int = Build.VERSION.SDK_INT,
        val supportedAbis: List<String> = Build.SUPPORTED_ABIS.toList(),
    )

    fun check(
        manifest: ExtensionManifest,
        apkMinSdk: Int?,
        apkNativeAbis: List<String>,
        device: Device = Device(),
    ): String? {
        // Hub/SDK version gate (also enforced in the installer, but repeated here for clarity).
        if (!isVersionAtLeast(HubSdk.VERSION, manifest.minHubVersion)) {
            return "${manifest.name} ${manifest.version} needs Hub ${manifest.minHubVersion} or newer. " +
                "This device runs Hub ${HubSdk.VERSION}. Update Hub and try again."
        }
        // Device API level: enforce both the manifest's declared minimum and the APK's own
        // minimum, whichever is higher. A missing APK minimum falls back to the manifest's.
        val requiredSdk = apkMinSdk?.let { maxOf(manifest.minSdk, it) } ?: manifest.minSdk
        if (requiredSdk > device.sdkInt) {
            return "${manifest.name} ${manifest.version} needs Android API $requiredSdk or newer. " +
                "This device runs API ${device.sdkInt}."
        }
        // Native libraries ABI.
        if (apkNativeAbis.isNotEmpty()) {
            val supported = device.supportedAbis.toSet()
            if (apkNativeAbis.none { it in supported }) {
                return "${manifest.name} ${manifest.version} has no build for this device's processor " +
                    "(${device.supportedAbis.firstOrNull() ?: "unknown"})."
            }
        }
        // Unknown permission ids are already rejected by ManifestValidator; nothing extra here.
        return null
    }

    private fun isVersionAtLeast(hubVersion: String, required: String): Boolean =
        dev.hub.app.data.isVersionAtLeast(hubVersion, required)


}