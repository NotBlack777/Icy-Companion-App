package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class TokenRedactorTest {
    @Test
    fun `blank token leaves text unchanged`() {
        assertEquals("hello world", TokenRedactor.redact("hello world", ""))
    }

    @Test
    fun `token is replaced everywhere`() {
        val token = "ghp_secret123"
        val text = "failed with $token and again $token"
        assertEquals("failed with [redacted] and again [redacted]", TokenRedactor.redact(text, token))
    }
}