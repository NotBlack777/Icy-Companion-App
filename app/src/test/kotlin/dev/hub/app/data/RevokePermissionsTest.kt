package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RevokePermissionsTest {

    @Test
    fun `two revokes in a row keep both removed`() {
        val start = listOf("root", "sensors")
        val first = revokeFrom(start, "root")
        val second = revokeFrom(first, "sensors")
        assertEquals(listOf("sensors"), first)
        assertEquals(emptyList<String>(), second)
    }

    @Test
    fun `revoking the same permission twice is harmless`() {
        assertEquals(listOf("sensors"), revokeFrom(listOf("sensors"), "root"))
    }

    @Test
    fun `permission ids match regardless of case and unrelated ones survive`() {
        assertEquals(
            listOf("camera", "vibrate"),
            revokeFrom(listOf("camera", "ROOT", "vibrate"), "root"),
        )
    }
}
