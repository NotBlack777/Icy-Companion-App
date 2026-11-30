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
 * Every open stream is registered here so [pause] can unregister all of them at once. That is
 * what stops a plugin from draining the battery with a sensor while Hub is in the background or
 * the plugin sits in the cache.
 */
class HubSensorsImpl(
    context: Context,
    private val approved: Set<HubPermission>,
) : HubSensors {

    private val manager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val permitted: Boolean = HubPermission.SENSORS in approved

    private val lock = Any()
    private val openStreams = mutableSetOf<Registration>()

    @Volatile
    private var paused = false

    /** One collection of [stream]. Releasing it ends that collection and unregisters the sensor. */
    private class Registration(val release: () -> Unit)

    override fun hasSensor(type: Int): Boolean {
        if (!permitted) return false
        return runCatching { manager?.getDefaultSensor(type) != null }.getOrDefault(false)
    }

    override fun stream(type: Int, samplingPeriodUs: Int): Flow<FloatArray> {
        val sensorManager = manager ?: return emptyFlow()
        if (!permitted) return emptyFlow()
        val sensor = runCatching { sensorManager.getDefaultSensor(type) }.getOrNull() ?: return emptyFlow()
        return callbackFlow {
            if (paused) {
                close()
                return@callbackFlow
            }
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    trySend(event.values.copyOf())
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            val registration = Registration {
                runCatching { sensorManager.unregisterListener(listener) }
                close()
            }
            synchronized(lock) { openStreams += registration }
            val registered = sensorManager.registerListener(
                listener,
                sensor,
                samplingPeriodUs,
                0,
                Handler(Looper.getMainLooper()),
            )
            if (!registered) {
                synchronized(lock) { openStreams -= registration }
                close()
            }
            awaitClose {
                sensorManager.unregisterListener(listener)
                synchronized(lock) { openStreams -= registration }
            }
        }
    }

    /**
     * Unregisters every open sensor stream and refuses new ones until [resume]. Called when the
     * plugin is paused (screen left, Hub backgrounded or the plugin parked in the cache).
     */
    fun pause() {
        paused = true
        val open = synchronized(lock) {
            openStreams.toList().also { openStreams.clear() }
        }
        open.forEach { runCatching { it.release() } }
    }

    /** Allows the plugin to open sensor streams again. */
    fun resume() {
        paused = false
    }
}
