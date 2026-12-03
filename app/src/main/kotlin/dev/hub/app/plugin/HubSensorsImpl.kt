package dev.hub.app.plugin

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import dev.hub.sdk.HubPermission
import dev.hub.sdk.HubSensors
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Sensors are only reachable when the plugin declared and got the `sensors` permission.
 *
 * Every open stream is tracked here so [pause] can unregister all of them at once and [resume]
 * can arm them again. A paused plugin therefore stops draining the battery while Hub is in the
 * background or the plugin sits in the cache, and its collectors keep working when it comes back.
 */
class HubSensorsImpl(
    context: Context,
    private val approvedProvider: () -> Set<HubPermission>,
    /** Called once when a new stream actually starts, for the permission usage log. */
    private val onStreamStarted: () -> Unit = {},
) : HubSensors {

    private val manager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val permitted: Boolean get() = HubPermission.SENSORS in approvedProvider()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val openStreams = mutableSetOf<Registration>()

    @Volatile
    private var paused = false

    private class Registration(
        val listener: SensorEventListener,
        val sensor: Sensor,
        val samplingPeriodUs: Int,
    ) {
        @Volatile
        var registered = false
    }

    override fun hasSensor(type: Int): Boolean {
        if (!permitted) return false
        return runCatching { manager?.getDefaultSensor(type) != null }.getOrDefault(false)
    }

    override fun stream(type: Int, samplingPeriodUs: Int): Flow<FloatArray> {
        val sensorManager = manager ?: return emptyFlow()
        if (!permitted) return emptyFlow()
        val sensor = runCatching { sensorManager.getDefaultSensor(type) }.getOrNull() ?: return emptyFlow()
        return callbackFlow {
            // A collection started while the plugin is paused or after the permission was
            // revoked gets nothing. Existing collections are re-armed by resume(), so this only
            // affects new ones.
            if (!SensorDeliveryPolicy.mayStart(permitted, paused)) {
                close()
                return@callbackFlow
            }
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    // A listener that was registered before the revoke stops delivering at once.
                    if (!SensorDeliveryPolicy.mayDeliver(permitted)) return
                    trySend(event.values.copyOf())
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            val registration = Registration(listener, sensor, samplingPeriodUs)
            synchronized(lock) { openStreams += registration }
            if (!register(registration)) {
                synchronized(lock) { openStreams -= registration }
                close()
            } else {
                onStreamStarted()
            }
            awaitClose {
                unregister(registration)
                synchronized(lock) { openStreams -= registration }
            }
        }
    }

    /**
     * Stops every open stream when the `sensors` permission is no longer approved, so a revoked
     * permission reaches listeners that were registered while it was still granted.
     */
    fun onPermissionsChanged() {
        if (permitted) return
        val open = synchronized(lock) { openStreams.toList() }
        open.forEach { unregister(it) }
    }

    /** Unregisters every open sensor stream. Called whenever the plugin is paused. */
    fun pause() {
        paused = true
        val open = synchronized(lock) { openStreams.toList() }
        open.forEach { unregister(it) }
    }

    /** Re-arms the streams that were open before [pause]. Called when the plugin resumes. */
    fun resume() {
        if (!paused) return
        paused = false
        val open = synchronized(lock) { openStreams.toList() }
        open.forEach { register(it) }
    }

    private fun register(registration: Registration): Boolean {
        // resume() must not re-arm a stream whose permission was revoked while it was paused.
        if (!SensorDeliveryPolicy.mayStart(permitted, paused = false)) return false
        val sensorManager = manager ?: return false
        val registered = runCatching {
            sensorManager.registerListener(
                registration.listener,
                registration.sensor,
                registration.samplingPeriodUs,
                0,
                mainHandler,
            )
        }.getOrDefault(false)
        registration.registered = registered
        return registered
    }

    private fun unregister(registration: Registration) {
        if (!registration.registered) return
        registration.registered = false
        runCatching { manager?.unregisterListener(registration.listener) }
    }
}
