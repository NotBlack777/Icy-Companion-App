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

/** Sensors are only reachable when the plugin declared and got the `sensors` permission. */
class HubSensorsImpl(
    context: Context,
    private val approved: Set<HubPermission>,
) : HubSensors {

    private val manager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val permitted: Boolean = HubPermission.SENSORS in approved

    override fun hasSensor(type: Int): Boolean {
        if (!permitted) return false
        return runCatching { manager?.getDefaultSensor(type) != null }.getOrDefault(false)
    }

    override fun stream(type: Int, samplingPeriodUs: Int): Flow<FloatArray> {
        val sensorManager = manager ?: return emptyFlow()
        if (!permitted) return emptyFlow()
        val sensor = runCatching { sensorManager.getDefaultSensor(type) }.getOrNull() ?: return emptyFlow()
        return callbackFlow {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    trySend(event.values.copyOf())
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            val registered = sensorManager.registerListener(
                listener,
                sensor,
                samplingPeriodUs,
                0,
                Handler(Looper.getMainLooper()),
            )
            if (!registered) close()
            awaitClose { sensorManager.unregisterListener(listener) }
        }
    }
}
