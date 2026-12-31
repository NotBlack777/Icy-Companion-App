package dev.hub.app.data

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Settings-only backup. It never contains the GitHub token, installed APK files, the extension
 * registry or logs: a restored backup can only change preferences, never add code or a secret.
 */
@Serializable
data class SettingsBackup(
    val format: Int = FORMAT,
    val exportedAt: Long = 0L,
    val hubVersion: String = "",
    val theme: String = ThemeMode.SYSTEM.name,
    val palette: String = HubPalette.AURORA.name,
    val themePacks: Map<String, String> = emptyMap(),
    val activeThemePackId: String = "",
    val backgroundEffects: Boolean = true,
    val safeMode: Boolean = false,
    val storeUrl: String = "",
    val allowRoot: Boolean = false,
    val autoUpdate: Boolean = true,
    val advancedMode: Boolean = false,
    val developerMode: Boolean = false,
    val appLock: String = AppLockScope.OFF.name,
    val appLockTimeout: String = LockTimeout.ONE_MINUTE.name,
    val cacheAuto: Boolean = true,
    val cacheLimitMb: Int = CacheLimits.DEFAULT_MB,
    val cacheChoices: Map<String, String> = emptyMap(),
    val pinnedIds: List<String> = emptyList(),
    val homeOrder: List<String> = emptyList(),
    val refreshRate: String = RefreshRateMode.MAX.name,
    val extensionRefreshRates: Map<String, String> = emptyMap(),
    val showFps: Boolean = false,
    val rustMode: Boolean = false,
    val appAutoCheck: Boolean = true,
    val appUpdateNotifications: Boolean = true,
    val appUpdateBeta: Boolean = false,
    val rootConsents: Map<String, String> = emptyMap(),
) {
    companion object {
        const val FORMAT = 1
    }
}

class BackupException(message: String) : Exception(message)

/**
 * Passphrase encryption for a backup file: PBKDF2-HMAC-SHA256 derives a 256-bit key and
 * AES-GCM protects the payload. The file holds a version tag, salt, nonce and ciphertext only.
 */
object BackupCrypto {

    const val MAGIC = "hub-backup-v1"
    const val MAX_FILE_BYTES = 512 * 1024
    private const val ITERATIONS = 210_000
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    @Serializable
    private data class Envelope(
        val format: String = MAGIC,
        val salt: String = "",
        val iv: String = "",
        val data: String = "",
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()

    fun encrypt(payload: String, passphrase: CharArray): String {
        if (passphrase.isEmpty()) throw BackupException("Enter a passphrase to protect the backup.")
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(passphrase, salt), GCMParameterSpec(TAG_BITS, iv))
        val encrypted = cipher.doFinal(payload.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder()
        return json.encodeToString(
            Envelope.serializer(),
            Envelope(
                salt = encoder.encodeToString(salt),
                iv = encoder.encodeToString(iv),
                data = encoder.encodeToString(encrypted),
            ),
        )
    }

    fun decrypt(text: String, passphrase: CharArray): String {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_FILE_BYTES) {
            throw BackupException("That file is too large to be a Hub backup.")
        }
        val envelope = try {
            json.decodeFromString(Envelope.serializer(), text)
        } catch (_: Exception) {
            throw BackupException("That file is not a Hub backup.")
        }
        if (envelope.format != MAGIC) throw BackupException("That backup uses an unsupported format.")
        val decoder = Base64.getDecoder()
        val salt = try { decoder.decode(envelope.salt) } catch (_: Exception) { null }
        val iv = try { decoder.decode(envelope.iv) } catch (_: Exception) { null }
        val data = try { decoder.decode(envelope.data) } catch (_: Exception) { null }
        if (salt == null || iv == null || data == null || salt.size != SALT_BYTES || iv.size != IV_BYTES) {
            throw BackupException("That backup file is damaged.")
        }
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(passphrase, salt), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(data), Charsets.UTF_8)
        } catch (_: Exception) {
            throw BackupException("Could not open the backup. Check the passphrase and try again.")
        }
    }

    private fun key(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, ITERATIONS, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return SecretKeySpec(bytes, "AES")
        } finally {
            spec.clearPassword()
        }
    }
}

object BackupCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(backup: SettingsBackup): String = json.encodeToString(SettingsBackup.serializer(), backup)

    fun decode(text: String): SettingsBackup {
        val backup = try {
            json.decodeFromString(SettingsBackup.serializer(), text)
        } catch (_: Exception) {
            throw BackupException("The backup settings are not readable.")
        }
        if (backup.format != SettingsBackup.FORMAT) {
            throw BackupException("That backup was made by a newer Hub version (format ${backup.format}).")
        }
        return backup
    }
}
