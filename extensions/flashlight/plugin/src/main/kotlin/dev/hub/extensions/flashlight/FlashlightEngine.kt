package dev.hub.extensions.flashlight

/** Small testable rules for the flashlight state. */
object FlashlightEngine {
    /** Whether the torch can be turned on right now. */
    fun canToggle(hasFlash: Boolean, permissionGranted: Boolean): Boolean =
        hasFlash && permissionGranted

    /** The torch state after a successful toggle request. */
    fun nextState(currentlyOn: Boolean): Boolean = !currentlyOn

    fun statusText(hasFlash: Boolean, permissionGranted: Boolean, isOn: Boolean, error: String?): String =
        when {
            error != null -> error
            !permissionGranted -> "Camera permission is needed to control the torch."
            !hasFlash -> "This device has no flashlight."
            isOn -> "Flashlight is on."
            else -> "Flashlight is off."
        }
}
