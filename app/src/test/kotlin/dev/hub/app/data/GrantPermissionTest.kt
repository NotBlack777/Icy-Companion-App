package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class GrantPermissionTest {

    @Test
    fun `a revoked permission can be granted again`() {
        val revoked = revokeFrom(listOf("camera", "sensors"), "camera")
        // The grant is appended; the permission page draws the manifest's own order.
        assertEquals(listOf("sensors", "camera"), grantInto(revoked, "camera"))
    }

    @Test
    fun `granting one that is already saved does not duplicate it`() {
        assertEquals(listOf("camera", "sensors"), grantInto(listOf("camera", "sensors"), "CAMERA"))
    }

    @Test
    fun `blank and padded ids are handled`() {
        assertEquals(listOf("camera", "vibrate"), grantInto(listOf("camera"), " vibrate "))
        assertEquals(listOf("camera"), grantInto(listOf("camera"), "   "))
    }

    @Test
    fun `grant and revoke round-trip leaves the original set`() {
        val start = listOf("microphone", "location", "root")
        val after = grantInto(revokeFrom(start, "location"), "location")
        assertEquals(start.sorted(), after.sorted())
    }
}
