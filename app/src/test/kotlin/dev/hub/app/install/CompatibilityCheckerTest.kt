package dev.hub.app.install

import dev.hub.app.data.ExtensionManifest
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CompatibilityCheckerTest {
    private fun manifest(minSdk: Int = 26, minHubVersion: String = "1.0.0") =
        ExtensionManifest(id = "x", name = "X", version = "1.0.0", entryClass = "a.b.C", minHubVersion = minHubVersion, minSdk = minSdk)

    @Test
    fun `compatible device passes`() {
        val reason = CompatibilityChecker.check(
            manifest(),
            apkMinSdk = 26,
            apkNativeAbis = emptyList(),
            device = CompatibilityChecker.Device(sdkInt = 30, supportedAbis = listOf("arm64-v8a")),
        )
        assertNull(reason)
    }

    @Test
    fun `too old device is blocked`() {
        val reason = CompatibilityChecker.check(
            manifest(minSdk = 31),
            apkMinSdk = 31,
            apkNativeAbis = emptyList(),
            device = CompatibilityChecker.Device(sdkInt = 29, supportedAbis = listOf("arm64-v8a")),
        )
        assertNotNull(reason)
    }

    @Test
    fun `incompatible abi is blocked`() {
        val reason = CompatibilityChecker.check(
            manifest(),
            apkMinSdk = 26,
            apkNativeAbis = listOf("x86_64"),
            device = CompatibilityChecker.Device(sdkInt = 30, supportedAbis = listOf("arm64-v8a")),
        )
        assertNotNull(reason)
    }
}