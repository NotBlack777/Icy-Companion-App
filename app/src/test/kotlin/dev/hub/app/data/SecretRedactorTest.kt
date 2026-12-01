package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SecretRedactorTest {

    @Test
    fun `saved token is removed`() {
        val token = "ghp_abcdefghijklmnopqrstuvwxyz123456"
        assertEquals("ran [redacted]", SecretRedactor.redact("ran $token", token))
    }

    @Test
    fun `url credentials are removed`() {
        val redacted = SecretRedactor.redact("https://alice:secret@example.com/path")
        assertEquals("https://[redacted]@example.com/path", redacted)
    }

    @Test
    fun `emails are removed`() {
        assertEquals("contact [redacted-email]", SecretRedactor.redact("contact alice@example.com"))
    }

    @Test
    fun `usernames in home paths are removed`() {
        assertEquals("/home/[redacted]/work", SecretRedactor.redact("/home/alice/work"))
        assertEquals("/Users/[redacted]/work", SecretRedactor.redact("/Users/alice/work"))
    }

    @Test
    fun `secret key value pairs are removed`() {
        assertEquals("token=[redacted]", SecretRedactor.redact("token=abc123"))
        assertEquals("password: [redacted]", SecretRedactor.redact("password: hunter2"))
    }

    @Test
    fun `argv helper redacts every argument`() {
        val redacted = SecretRedactor.redactArgv(listOf("cat", "/home/alice/secret.txt", "token=abc"))
        assertEquals(listOf("cat", "/home/[redacted]/secret.txt", "token=[redacted]"), redacted)
    }

    @Test
    fun `ordinary command text survives`() {
        val text = "cat /etc/os-release"
        assertEquals(text, SecretRedactor.redact(text))
        assertFalse(SecretRedactor.redact(text).contains("[redacted]"))
    }
}