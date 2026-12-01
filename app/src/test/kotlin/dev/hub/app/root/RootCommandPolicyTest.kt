package dev.hub.app.root

import dev.hub.app.data.HubSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RootCommandPolicyTest {

    @Test
    fun `allowed when every gate is open`() {
        val decision = RootCommandPolicy.evaluate(
            settings = HubSettings(allowRoot = true),
            hasRootPermission = true,
            rootAvailable = true,
            argv = listOf("id"),
            timeoutMs = 10_000L,
        )
        assertTrue(decision.allowed)
        assertEquals(10_000L, decision.timeoutMs)
    }

    @Test
    fun `missing extension approval is refused`() {
        val decision = RootCommandPolicy.evaluate(
            settings = HubSettings(allowRoot = true),
            hasRootPermission = false,
            rootAvailable = true,
            argv = listOf("id"),
            timeoutMs = 10_000L,
        )
        assertFalse(decision.allowed)
        assertTrue(decision.reason!!.contains("approved"))
    }

    @Test
    fun `global switch off is refused`() {
        val decision = RootCommandPolicy.evaluate(
            settings = HubSettings(allowRoot = false),
            hasRootPermission = true,
            rootAvailable = true,
            argv = listOf("id"),
            timeoutMs = 10_000L,
        )
        assertFalse(decision.allowed)
        assertTrue(decision.reason!!.contains("turned off"))
    }

    @Test
    fun `safe mode is refused`() {
        val decision = RootCommandPolicy.evaluate(
            settings = HubSettings(allowRoot = true, safeMode = true),
            hasRootPermission = true,
            rootAvailable = true,
            argv = listOf("id"),
            timeoutMs = 10_000L,
        )
        assertFalse(decision.allowed)
        assertTrue(decision.reason!!.contains("Safe mode"))
    }

    @Test
    fun `unavailable root is refused`() {
        val decision = RootCommandPolicy.evaluate(
            settings = HubSettings(allowRoot = true),
            hasRootPermission = true,
            rootAvailable = false,
            argv = listOf("id"),
            timeoutMs = 10_000L,
        )
        assertFalse(decision.allowed)
        assertTrue(decision.reason!!.contains("not available"))
    }

    @Test
    fun `empty command is refused`() {
        val decision = RootCommandPolicy.evaluate(
            settings = HubSettings(allowRoot = true),
            hasRootPermission = true,
            rootAvailable = true,
            argv = emptyList(),
            timeoutMs = 10_000L,
        )
        assertFalse(decision.allowed)
        assertTrue(decision.reason!!.contains("No command"))
    }

    @Test
    fun `timeout is clamped to the supported range`() {
        assertEquals(1_000L, RootCommandPolicy.clampTimeout(100L))
        assertEquals(60_000L, RootCommandPolicy.clampTimeout(120_000L))
        assertEquals(5_000L, RootCommandPolicy.clampTimeout(5_000L))
    }
}