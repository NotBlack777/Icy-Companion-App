package dev.hub.app.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores the saved GitHub token encrypted at rest using an Android Keystore-backed key.
 *
 * The plaintext value never leaves this class: callers only ever receive the decrypted string,
 * and nothing here logs or includes the token in any message.
 */
class SecureTokenStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs by lazy {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            FILE_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    fun read(): String = runCatching { prefs.getString(KEY, "").orEmpty() }.getOrDefault("")

    /**
     * Encrypts and durably writes the token.
     *
     * Failures (keystore initialization, encryption, the disk write) are thrown rather than
     * swallowed, and `commit` reports whether the value really reached the disk. The migration
     * relies on both: a token that was not stored must not cost the user their saved copy.
     */
    suspend fun write(token: String) = withContext(Dispatchers.IO) {
        val durable = prefs.edit().putString(KEY, token).commit()
        if (!durable) throw IOException("Could not save the GitHub token to encrypted storage.")
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        val durable = prefs.edit().remove(KEY).commit()
        if (!durable) throw IOException("Could not clear the saved GitHub token.")
    }

    companion object {
        private const val FILE_NAME = "hub_secure_token"
        private const val KEY = "github_token"
    }
}