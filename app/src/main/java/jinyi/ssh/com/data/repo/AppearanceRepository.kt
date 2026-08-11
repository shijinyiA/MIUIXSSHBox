package jinyi.ssh.com.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import jinyi.ssh.com.data.model.AppearancePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "appearance"
)

class AppearanceRepository(private val context: Context) {
    private object Keys {
        val wallpaperUri = stringPreferencesKey("wallpaper_uri")
        val blurRadius = floatPreferencesKey("blur_radius")
        val glassEnabled = booleanPreferencesKey("glass_enabled")
        val glassAlpha = floatPreferencesKey("glass_alpha")
        val colorSchemeMode = stringPreferencesKey("color_scheme_mode")
        val hideHostAddress = booleanPreferencesKey("hide_host_address")
    }

    val preferences: Flow<AppearancePreferences> = context.appearanceDataStore.data.map { prefs ->
        AppearancePreferences(
            wallpaperUri = prefs[Keys.wallpaperUri],
            blurRadius = prefs[Keys.blurRadius] ?: 24f,
            glassEnabled = prefs[Keys.glassEnabled] ?: true,
            glassAlpha = prefs[Keys.glassAlpha] ?: 0.22f,
            colorSchemeMode = prefs[Keys.colorSchemeMode]
                ?.takeIf { it == "Light" || it == "Dark" }
                ?: "Dark",
            hideHostAddress = prefs[Keys.hideHostAddress] ?: false
        )
    }

    suspend fun setHideHostAddress(hide: Boolean) {
        context.appearanceDataStore.edit { it[Keys.hideHostAddress] = hide }
    }

    suspend fun setBlurRadius(value: Float) {
        context.appearanceDataStore.edit { it[Keys.blurRadius] = value.coerceIn(8f, 80f) }
    }

    suspend fun setGlassEnabled(enabled: Boolean) {
        context.appearanceDataStore.edit { it[Keys.glassEnabled] = enabled }
    }

    suspend fun setGlassAlpha(alpha: Float) {
        context.appearanceDataStore.edit { it[Keys.glassAlpha] = alpha.coerceIn(0.05f, 0.55f) }
    }

    suspend fun setColorSchemeMode(mode: String) {
        context.appearanceDataStore.edit { it[Keys.colorSchemeMode] = mode }
    }

    suspend fun setWallpaperFromUri(sourceUri: android.net.Uri): String {
        val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
        val dest = File(dir, "wallpaper_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Unable to read selected image")
        val path = dest.absolutePath
        context.appearanceDataStore.edit { it[Keys.wallpaperUri] = path }
        return path
    }

    suspend fun clearWallpaper() {
        context.appearanceDataStore.edit { it.remove(Keys.wallpaperUri) }
    }
}
