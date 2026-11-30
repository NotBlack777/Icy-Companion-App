package dev.hub.sdk

/** Version information about the SDK and the manifest format Hub understands. */
object HubSdk {

    /**
     * Hub's own version. A plugin's `minHubVersion` is compared against this string, so plugins
     * can refuse to load on an older host instead of failing at runtime.
     */
    const val VERSION: String = "1.0.0"

    /** Bumped when the plugin ABI changes. Plugins compiled against an older one still load. */
    const val API_LEVEL: Int = 1

    /** Standard asset name Hub looks for in a GitHub release. */
    const val MANIFEST_ASSET: String = "manifest.json"

    /** Detached Ed25519 signature over the APK, the manifest, the id and the version. */
    const val SIGNATURE_ASSET: String = "extension.sig"
}
