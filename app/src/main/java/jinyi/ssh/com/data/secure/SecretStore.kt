package jinyi.ssh.com.data.secure

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.UUID

class SecretStore(context: Context) {
    private val prefs: SharedPreferences

    init {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        prefs = EncryptedSharedPreferences.create(
            context,
            "miuixssh_secrets",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun putSecret(value: String, existingKey: String? = null): String {
        val key = existingKey ?: "secret_${UUID.randomUUID()}"
        prefs.edit().putString(key, value).apply()
        return key
    }

    fun getSecret(key: String?): String? {
        if (key.isNullOrBlank()) return null
        return prefs.getString(key, null)
    }

    fun removeSecret(key: String?) {
        if (key.isNullOrBlank()) return
        prefs.edit().remove(key).apply()
    }
}
