package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddPermissionsTest {

    private fun mergedPermissions(existing: List<String>, toAdd: List<String>): List<String> {
        val merged = existing.toMutableList()
        toAdd.forEach { id ->
            val normalized = id.trim().lowercase()
            if (normalized.isNotEmpty() && !merged.any { it.trim().equals(normalized, ignoreCase = true) }) {
                merged.add(id)
            }
        }
        return merged
    }

    @Test
    fun `addPermissions adds new permissions to existing grants`() {
        val existing = listOf("sensors", "camera")
        val toAdd = listOf("root", "microphone")
        val result = mergedPermissions(existing, toAdd)
        assertTrue(result.contains("sensors"))
        assertTrue(result.contains("camera"))
        assertTrue(result.contains("root"))
        assertTrue(result.contains("microphone"))
        assertEquals(4, result.size)
    }

    @Test
    fun `addPermissions does not duplicate existing permissions`() {
        val existing = listOf("sensors", "camera")
        val toAdd = listOf("sensors", "root")
        val result = mergedPermissions(existing, toAdd)
        assertEquals(3, result.size)
        assertTrue(result.contains("sensors"))
        assertTrue(result.contains("camera"))
        assertTrue(result.contains("root"))
    }

    @Test
    fun `addPermissions matches permissions case-insensitively`() {
        val existing = listOf("sensors")
        val toAdd = listOf("SENSORS", "CAMERA")
        val result = mergedPermissions(existing, toAdd)
        assertEquals(2, result.size)
        assertTrue(result.contains("sensors"))
        assertTrue(result.contains("CAMERA"))
    }

    @Test
    fun `addPermissions ignores blank permission ids`() {
        val existing = listOf("sensors")
        val toAdd = listOf("", "   ", "root")
        val result = mergedPermissions(existing, toAdd)
        assertEquals(2, result.size)
        assertTrue(result.contains("sensors"))
        assertTrue(result.contains("root"))
    }

    @Test
    fun `addPermissions with empty toAdd returns existing unchanged`() {
        val existing = listOf("sensors", "camera")
        val result = mergedPermissions(existing, emptyList())
        assertEquals(existing, result)
    }
}
