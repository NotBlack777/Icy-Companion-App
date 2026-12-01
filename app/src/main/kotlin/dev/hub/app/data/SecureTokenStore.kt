package dev.hub.app.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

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

    fun write(token: String) {
        runCatching {
            prefs.edit().putString(KEY, token).apply()
        }
    }

    fun clear() {
        runCatching { prefs.edit().remove(KEY).apply() }
    }

    companion object {
        private const val FILE_NAME = "hub_secure_token"
        private const val KEY = "github_token"
    }
}