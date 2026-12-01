package dev.hub.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TokenMigrationPolicyTest {

    @Test
    fun `legacy token is dropped only after a confirmed encrypted write`() {
        assertTrue(canDropLegacyToken(writeSucceeded = true, readBack = "ghp_abc", token = "ghp_abc"))
    }

    @Test
    fun `a failed write keeps the legacy token for retry`() {
        assertFalse(canDropLegacyToken(writeSucceeded = false, readBack = "ghp_abc", token = "ghp_abc"))
    }

    @Test
    fun `a read back that does not match keeps the legacy token`() {
        assertFalse(canDropLegacyToken(writeSucceeded = true, readBack = "", token = "ghp_abc"))
    }
}
