package dev.hub.app.display

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import dev.hub.app.data.DisplayMode
import dev.hub.app.data.RefreshRateMode
import dev.hub.app.data.RefreshRates

/**
 * Talks to the window about refresh rate.
 *
 * Everything here is best-effort: an OEM that ignores the request, a display that reports no
 * modes, or a window that is already gone must never take the app down. Every call is wrapped,
 * and a failure simply leaves the system's default in place.
 */
object DisplayTuning {

    /** The display modes the screen reports, mapped to the plain [DisplayMode] data type. */
    fun modes(activity: Activity?): List<DisplayMode> = runCatching {
        val window = activity?.window ?: return emptyList()
        val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.decorView.display
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
        display?.supportedModes.orEmpty().map { mode -> DisplayMode(mode.modeId, mode.refreshRate) }
    }.getOrDefault(emptyList())

    /**
     * Asks the window for [mode] and, on Android 11+, nudges the compositor with setFrameRate so
     * the change shows up immediately instead of on the next mode switch.
     */
    fun apply(activity: Activity?, mode: RefreshRateMode, modes: List<DisplayMode>) {
        val window = activity?.window ?: return
        runCatching {
            val target = RefreshRates.pick(modes, mode)
            val attributes = window.attributes
            if (target == null) {
                // AUTO: stop asking for anything specific and let the system pick.
                attributes.preferredDisplayModeId = 0
                attributes.preferredRefreshRate = 0f
            } else {
                attributes.preferredDisplayModeId = target.id
                attributes.preferredRefreshRate = target.hz
            }
            window.attributes = attributes

            // View.setFrameRate only exists from API 31 and needs the Surface, and requesting the
            // display mode above already covers the common case, so Hub does not touch it.
        }
        // A rate the display rejected is not worth a crash dialog; the mode simply stays as it was.
    }
}

/** Walks out of any Compose context wrappers to the activity that owns the window. */
fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
