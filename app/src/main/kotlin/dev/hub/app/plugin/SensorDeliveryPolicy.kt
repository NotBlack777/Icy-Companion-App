package dev.hub.app.plugin

/**
 * The two questions a sensor stream asks, in one place so a revocation can be tested without an
 * Android `SensorManager`: may the stream start, and may this event be delivered?
 */
object SensorDeliveryPolicy {

    /** A stream may only start while the permission is approved and the plugin is not paused. */
    fun mayStart(permitted: Boolean, paused: Boolean): Boolean = permitted && !paused

    /** Every event is checked as it arrives, so a revoked permission stops an open listener. */
    fun mayDeliver(permitted: Boolean): Boolean = permitted
}
