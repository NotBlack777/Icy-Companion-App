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
    fun `a credential flag hides the argument after it`() {
        val redacted = SecretRedactor.redactArgv(
            listOf("curl", "--user", "alice:hunter2", "https://example.test"),
        )
        assertEquals(listOf("curl", "--user", "[redacted]", "https://example.test"), redacted)
        assertFalse(redacted.any { it.contains("hunter2") })
    }

    @Test
    fun `short credential flags are handled too`() {
        val redacted = SecretRedactor.redactArgv(listOf("tool", "-p", "s3cret"))
        assertEquals(listOf("tool", "-p", "[redacted]"), redacted)
    }

    @Test
    fun `an inline credential flag hides its own value`() {
        val redacted = SecretRedactor.redactArgv(listOf("tool", "--password=hunter2"))
        assertEquals(listOf("tool", "--password=[redacted]"), redacted)
    }

    @Test
    fun `the whole authorization value is removed before the generic key value pass`() {
        val redacted = SecretRedactor.redact("Authorization: Bearer abc.def.ghi")
        assertEquals("Authorization: [redacted]", redacted)
        assertFalse(redacted.contains("abc.def.ghi"))
    }

    @Test
    fun `basic authorization keeps no credential`() {
        val redacted = SecretRedactor.redactArgv(
            listOf("curl", "-H", "Authorization: Basic YTpiOnBhc3M="),
        )
        assertEquals(listOf("curl", "-H", "Authorization: [redacted]"), redacted)
    }

    @Test
    fun `a quoted secret value is masked as one unit`() {
        val redacted = SecretRedactor.redact("PASSWORD='two words'")
        assertEquals("PASSWORD=[redacted]", redacted)
        assertFalse(redacted.contains("two words"))
    }

    @Test
    fun `a double quoted secret value is masked too`() {
        val redacted = SecretRedactor.redact("token=\"a b c\"")
        assertEquals("token=[redacted]", redacted)
        assertFalse(redacted.contains("a b c"))
    }

    @Test
    fun `ordinary command text survives`() {
        val text = "cat /etc/os-release"
        assertEquals(text, SecretRedactor.redact(text))
        assertFalse(SecretRedactor.redact(text).contains("[redacted]"))
    }
}