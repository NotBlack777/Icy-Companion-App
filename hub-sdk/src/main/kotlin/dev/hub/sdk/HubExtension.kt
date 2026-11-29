package dev.hub.sdk

import androidx.compose.runtime.Composable

/**
 * The single entry point every Hub plugin implements.
 *
 * A plugin is a compiled Android app APK whose `classes.dex` is loaded by Hub with a
 * [dalvik.system.DexClassLoader] whose parent is Hub's own class loader. That means the plugin
 * must compile against these classes with `compileOnly` and must not package them: at runtime
 * they resolve from the Hub process, which is also how plugins share Hub's Compose and Kotlin
 * runtime without shipping their own copy.
 *
 * Lifecycle:
 * 1. the class named in `manifest.json` → `entryClass` is instantiated with its no-arg constructor
 * 2. [onCreate] is called once, on the main thread
 * 3. [Content] is composed inside Hub's window, fullscreen
 * 4. [onResume] / [onPause] mirror the host lifecycle while the plugin is on screen
 * 5. [onDestroy] is called when the plugin is closed or Hub goes away
 *
 * Any exception thrown from these methods is caught by Hub and shown as an error screen instead of
 * crashing the host. A plugin that throws during launch twice is disabled automatically.
 */
interface HubExtension {

    /** Called once before the first composition. Keep it fast; do heavy work lazily. */
    fun onCreate(ctx: HubContext)

    /** The plugin UI. Draw it with normal Compose; it fills the whole window. */
    @Composable
    fun Content()

    /** Hub moved to the background while this plugin was open. */
    fun onPause() {}

    /** Hub came back to the foreground with this plugin still open. */
    fun onResume() {}

    /** The plugin was closed. Release sensors, timers and other resources here. */
    fun onDestroy() {}
}
