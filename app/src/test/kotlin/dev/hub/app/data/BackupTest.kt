package dev.hub.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {

    @Test
    fun `a backup round trips with the right passphrase`() {
        val backup = SettingsBackup(
            theme = "DARK",
            palette = "OCEAN",
            storeUrl = "https://example.test/store.json",
            allowRoot = false,
            appLock = "APP",
            appLockTimeout = "FIVE_MINUTES",
            pinnedIds = listOf("notes"),
            rootConsents = mapOf("notes" to "allowed"),
        )
        val text = BackupCrypto.encrypt(BackupCodec.encode(backup), "correct horse".toCharArray())
        val opened = BackupCodec.decode(BackupCrypto.decrypt(text, "correct horse".toCharArray()))
        assertEquals(backup.copy(exportedAt = opened.exportedAt), opened)
    }

    @Test
    fun `a wrong passphrase does not open the backup`() {
        val text = BackupCrypto.encrypt("hello", "right".toCharArray())
        val result = runCatching { BackupCrypto.decrypt(text, "wrong".toCharArray()) }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is BackupException)
    }

    @Test
    fun `changing the file breaks the backup`() {
        val text = BackupCrypto.encrypt("hello", "pass".toCharArray())
        val tampered = text.replaceFirst("\"data\":\"", "\"data\":\"A")
        assertTrue(runCatching { BackupCrypto.decrypt(tampered, "pass".toCharArray()) }.isFailure)
    }

    @Test
    fun `an empty passphrase or a foreign file is refused`() {
        assertTrue(runCatching { BackupCrypto.encrypt("hello", CharArray(0)) }.isFailure)
        assertTrue(runCatching { BackupCrypto.decrypt("not json", "x".toCharArray()) }.isFailure)
        assertTrue(runCatching { BackupCrypto.decrypt("{\"format\":\"other\"}", "x".toCharArray()) }.isFailure)
        assertTrue(runCatching { BackupCrypto.decrypt("x".repeat(BackupCrypto.MAX_FILE_BYTES + 1), "x".toCharArray()) }.isFailure)
    }

    @Test
    fun `a newer backup format is refused with a clear reason`() {
        val result = runCatching {
            BackupCodec.decode("{\"format\": 99, \"hubVersion\": \"9.0.0\"}")
        }
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("newer Hub version") == true)
    }

    @Test
    fun `the backup has no token field and defaults are safe`() {
        val backup = SettingsBackup()
        val text = BackupCodec.encode(backup)
        assertFalse(text.contains("githubToken", ignoreCase = true))
        assertFalse(text.contains("token", ignoreCase = true))
        assertEquals(SettingsBackup.FORMAT, backup.format)
        assertEquals("OFF", backup.appLock)
    }
}
