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
import jinyi.ssh.com.data.model.BottomBarStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "appearance"
)

private val SUPPORTED_COLOR_MODES = setOf(
    "System",
    "Light",
    "Dark",
    "MonetSystem",
    "MonetLight",
    "MonetDark"
)

class AppearanceRepository(private val context: Context) {
    private object Keys {
        val wallpaperUri = stringPreferencesKey("wallpaper_uri")
        val blurRadius = floatPreferencesKey("blur_radius")
        val glassEnabled = booleanPreferencesKey("glass_enabled")
        val glassAlpha = floatPreferencesKey("glass_alpha")
        val colorSchemeMode = stringPreferencesKey("color_scheme_mode")
        val hideHostAddress = booleanPreferencesKey("hide_host_address")
        val useOs4Ui = booleanPreferencesKey("use_os4_ui")
        val cardGlass = booleanPreferencesKey("card_glass")
        val bottomBarStyle = stringPreferencesKey("bottom_bar_style")
    }

    val preferences: Flow<AppearancePreferences> = context.appearanceDataStore.data.map { prefs ->
        val savedStyle = prefs[Keys.bottomBarStyle]
            ?.let { raw -> runCatching { BottomBarStyle.valueOf(raw) }.getOrNull() }
            ?: BottomBarStyle.OS4_GLASS
        AppearancePreferences(
            wallpaperUri = prefs[Keys.wallpaperUri],
            blurRadius = prefs[Keys.blurRadius] ?: 24f,
            glassEnabled = prefs[Keys.glassEnabled] ?: true,
            glassAlpha = prefs[Keys.glassAlpha] ?: 0.22f,
            colorSchemeMode = prefs[Keys.colorSchemeMode]
                ?.takeIf { it in SUPPORTED_COLOR_MODES }
                ?: "System",
            hideHostAddress = prefs[Keys.hideHostAddress] ?: false,
            useOs4Ui = prefs[Keys.useOs4Ui] ?: true,
            cardGlass = prefs[Keys.cardGlass] ?: true,
            bottomBarStyle = savedStyle
        )
    }

    suspend fun setHideHostAddress(hide: Boolean) {
        context.appearanceDataStore.edit { it[Keys.hideHostAddress] = hide }
    }

    suspend fun setBlurRadius(value: Float) {
        context.appearanceDataStore.edit { it[Keys.blurRadius] = value.coerceIn(8f, 64f) }
    }

    suspend fun setGlassEnabled(enabled: Boolean) {
        context.appearanceDataStore.edit { it[Keys.glassEnabled] = enabled }
    }

    suspend fun setGlassAlpha(alpha: Float) {
        context.appearanceDataStore.edit { it[Keys.glassAlpha] = alpha.coerceIn(0.05f, 0.55f) }
    }

    suspend fun setColorSchemeMode(mode: String) {
        val valid = mode.takeIf { it in SUPPORTED_COLOR_MODES } ?: "System"
        context.appearanceDataStore.edit { it[Keys.colorSchemeMode] = valid }
    }

    suspend fun setUseOs4Ui(enabled: Boolean) {
        context.appearanceDataStore.edit { it[Keys.useOs4Ui] = enabled }
    }

    suspend fun setCardGlass(enabled: Boolean) {
        context.appearanceDataStore.edit { it[Keys.cardGlass] = enabled }
    }

    suspend fun setBottomBarStyle(style: BottomBarStyle) {
        context.appearanceDataStore.edit { it[Keys.bottomBarStyle] = style.name }
    }

    suspend fun setWallpaperFromUri(sourceUri: android.net.Uri): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
        val dest = File(dir, "wallpaper_${UUID.randomUUID()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Unable to read selected image")
        val path = dest.absolutePath
        context.appearanceDataStore.edit { it[Keys.wallpaperUri] = path }
        dir.listFiles()?.forEach { file ->
            if (file.absolutePath != path) file.delete()
        }
        path
    }

    suspend fun clearWallpaper() = withContext(Dispatchers.IO) {
        context.appearanceDataStore.edit { it.remove(Keys.wallpaperUri) }
        File(context.filesDir, "wallpapers").listFiles()?.forEach { it.delete() }
    }
}
