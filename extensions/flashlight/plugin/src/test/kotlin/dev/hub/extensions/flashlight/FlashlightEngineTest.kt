package dev.hub.extensions.flashlight

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashlightEngineTest {

    @Test
    fun `a device without flash or permission cannot toggle`() {
        assertFalse(FlashlightEngine.canToggle(hasFlash = false, permissionGranted = true))
        assertFalse(FlashlightEngine.canToggle(hasFlash = true, permissionGranted = false))
        assertTrue(FlashlightEngine.canToggle(hasFlash = true, permissionGranted = true))
    }

    @Test
    fun `toggle flips the torch state`() {
        assertTrue(FlashlightEngine.nextState(false))
        assertFalse(FlashlightEngine.nextState(true))
    }

    @Test
    fun `status text explains every state`() {
        assertEquals("Camera permission is needed to control the torch.", FlashlightEngine.statusText(false, false, false, null))
        assertEquals("This device has no flashlight.", FlashlightEngine.statusText(false, true, false, null))
        assertEquals("Flashlight is on.", FlashlightEngine.statusText(true, true, true, null))
        assertEquals("Flashlight is off.", FlashlightEngine.statusText(true, true, false, null))
        assertEquals("boom", FlashlightEngine.statusText(true, true, false, "boom"))
    }
}
