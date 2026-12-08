package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {

    @Test
    fun `off never asks for the lock`() {
        assertFalse(lockRequired(AppLockScope.OFF, usesRoot = true))
        assertFalse(lockRequired(AppLockScope.OFF, usesRoot = false))
    }

    @Test
    fun `the whole-app lock always asks`() {
        assertTrue(lockRequired(AppLockScope.APP, usesRoot = false))
        assertTrue(lockRequired(AppLockScope.APP, usesRoot = true))
    }

    @Test
    fun `the root lock asks only for root extensions`() {
        assertTrue(lockRequired(AppLockScope.ROOT_EXTENSIONS, usesRoot = true))
        assertFalse(lockRequired(AppLockScope.ROOT_EXTENSIONS, usesRoot = false))
    }

    @Test
    fun `root is matched whatever its case or spacing`() {
        assertTrue(usesRootPermission(listOf("ROOT")))
        assertTrue(usesRootPermission(listOf(" camera ", " root")))
        assertFalse(usesRootPermission(listOf("cameras", "files")))
        assertFalse(usesRootPermission(emptyList()))
    }

    @Test
    fun `an unknown saved scope falls back to off`() {
        assertEquals(AppLockScope.OFF, AppLockScope.fromId(null))
        assertEquals(AppLockScope.OFF, AppLockScope.fromId("OLD"))
        assertEquals(AppLockScope.APP, AppLockScope.fromId("APP"))
    }
}
