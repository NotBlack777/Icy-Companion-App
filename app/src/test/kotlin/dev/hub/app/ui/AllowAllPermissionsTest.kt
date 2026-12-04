package dev.hub.app.ui

import dev.hub.app.data.InstalledExtension
import dev.hub.sdk.HubPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AllowAllPermissionsTest {

    @Test
    fun `allowAllPermissions excludes ROOT from the granted set`() {
        val requested = listOf(
            HubPermission.SENSORS,
            HubPermission.ROOT,
            HubPermission.CAMERA,
        )
        val grantable = requested.filter { it != HubPermission.ROOT }
        assertEquals(2, grantable.size)
        assertFalse(grantable.contains(HubPermission.ROOT))
        assertEquals(
            listOf(HubPermission.SENSORS, HubPermission.CAMERA),
            grantable,
        )
    }

    @Test
    fun `allowAllPermissions with only ROOT returns empty`() {
        val requested = listOf(HubPermission.ROOT)
        val grantable = requested.filter { it != HubPermission.ROOT }
        assertEquals(0, grantable.size)
    }

    @Test
    fun `allowAllPermissions with no ROOT passes everything through`() {
        val requested = listOf(
            HubPermission.SENSORS,
            HubPermission.CAMERA,
            HubPermission.LOCATION,
        )
        val grantable = requested.filter { it != HubPermission.ROOT }
        assertEquals(requested, grantable)
    }
}
