package jinyi.ssh.com.data.secure

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.UUID

class SecretStore(context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    @Synchronized
    private fun prefs(): SharedPreferences {
        cachedPrefs?.let { return it }
        val created = try {
            createEncryptedPrefs()
        } catch (e: GeneralSecurityException) {
            Log.w(TAG, "EncryptedSharedPreferences corrupted, recreating", e)
            recoverEncryptedPrefs()
        } catch (e: IOException) {
            Log.w(TAG, "EncryptedSharedPreferences I/O failure, recreating", e)
            recoverEncryptedPrefs()
        }
        cachedPrefs = created
        return created
    }

    private fun createEncryptedPrefs(): SharedPreferences {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    private fun recoverEncryptedPrefs(): SharedPreferences {
        appContext.deleteSharedPreferences(PREFS_NAME)
        return createEncryptedPrefs()
    }

    fun putSecret(value: String, existingKey: String? = null): String {
        val key = existingKey ?: "secret_${UUID.randomUUID()}"
        prefs().edit().putString(key, value).apply()
        return key
    }

    fun getSecret(key: String?): String? {
        if (key.isNullOrBlank()) return null
        return prefs().getString(key, null)
    }

    fun removeSecret(key: String?) {
        if (key.isNullOrBlank()) return
        prefs().edit().remove(key).apply()
    }

    private companion object {
        const val TAG = "SecretStore"
        const val PREFS_NAME = "miuixssh_secrets"
    }
}
