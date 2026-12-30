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
 * 5. leaving the screen pauses the plugin. If the user keeps it in cache it stays loaded, paused
 *    and sensor-free, and the next open calls [onResume] again **without** a new [onCreate]
 * 6. [onDestroy] is called when the plugin is closed for good, always after [onPause], or when
 *    Hub itself goes away. A cached plugin is not destroyed until it is removed or evicted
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

    /**
     * The plugin is no longer visible: Hub went to the background, or the user left the screen.
     * Stop timers and background work here; sensor streams are already unregistered by Hub.
     */
    fun onPause() {}

    /**
     * The plugin is visible again: Hub came back to the foreground, or a cached plugin was
     * reopened. Called again after every [onPause], never after [onDestroy].
     */
    fun onResume() {}

    /**
     * The plugin is closed for good, always after [onPause]. Release everything still held here;
     * it must be safe to release twice.
     */
    fun onDestroy() {}
}
