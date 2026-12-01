package dev.hub.app.plugin

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensorDeliveryPolicyTest {

    @Test
    fun `stream starts only while approved and not paused`() {
        assertTrue(SensorDeliveryPolicy.mayStart(permitted = true, paused = false))
        assertFalse(SensorDeliveryPolicy.mayStart(permitted = true, paused = true))
    }

    @Test
    fun `a revoked permission never starts a stream`() {
        assertFalse(SensorDeliveryPolicy.mayStart(permitted = false, paused = false))
        assertFalse(SensorDeliveryPolicy.mayStart(permitted = false, paused = true))
    }

    @Test
    fun `events are dropped as soon as the permission is revoked`() {
        assertTrue(SensorDeliveryPolicy.mayDeliver(permitted = true))
        assertFalse(SensorDeliveryPolicy.mayDeliver(permitted = false))
    }
}
