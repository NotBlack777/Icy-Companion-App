package dev.hub.sdk

import android.hardware.Sensor
import android.hardware.SensorManager
import kotlinx.coroutines.flow.Flow

/** Sensor access. Streams are cold: reading the flow opens the sensor, cancelling closes it. */
interface HubSensors {

    /** True when the device has a sensor of this [Sensor] type. */
    fun hasSensor(type: Int): Boolean

    /** Convenience for [hasSensor] with [Sensor.TYPE_ROTATION_VECTOR]. */
    fun hasRotationVector(): Boolean = hasSensor(Sensor.TYPE_ROTATION_VECTOR)

    /**
     * Values from the sensor, exactly as [android.hardware.SensorEventListener.onSensorChanged]
     * reports them. Registration happens when collection starts and stops when it is cancelled.
     */
    fun stream(
        type: Int = Sensor.TYPE_ROTATION_VECTOR,
        samplingPeriodUs: Int = SensorManager.SENSOR_DELAY_GAME,
    ): Flow<FloatArray>
}
