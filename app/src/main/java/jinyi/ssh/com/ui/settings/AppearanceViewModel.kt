package jinyi.ssh.com.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import jinyi.ssh.com.data.model.AppearancePreferences
import jinyi.ssh.com.data.model.BottomBarStyle
import jinyi.ssh.com.data.repo.AppearanceRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppearanceViewModel(
    private val repository: AppearanceRepository
) : ViewModel() {
    val preferences: StateFlow<AppearancePreferences> = repository.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppearancePreferences())

    fun setBlurRadius(value: Float) = viewModelScope.launch { repository.setBlurRadius(value) }
    fun setGlassEnabled(enabled: Boolean) = viewModelScope.launch { repository.setGlassEnabled(enabled) }
    fun setGlassAlpha(alpha: Float) = viewModelScope.launch { repository.setGlassAlpha(alpha) }
    fun setColorSchemeMode(mode: String) = viewModelScope.launch { repository.setColorSchemeMode(mode) }
    fun setHideHostAddress(hide: Boolean) = viewModelScope.launch { repository.setHideHostAddress(hide) }
    fun setUseOs4Ui(enabled: Boolean) = viewModelScope.launch { repository.setUseOs4Ui(enabled) }
    fun setCardGlass(enabled: Boolean) = viewModelScope.launch { repository.setCardGlass(enabled) }
    fun setBottomBarStyle(style: BottomBarStyle) = viewModelScope.launch { repository.setBottomBarStyle(style) }
    fun setWallpaper(uri: android.net.Uri) = viewModelScope.launch {
        try {
            repository.setWallpaperFromUri(uri)
        } catch (_: Throwable) {
        }
    }
    fun clearWallpaper() = viewModelScope.launch { repository.clearWallpaper() }

    companion object {
        fun factory(repository: AppearanceRepository) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AppearanceViewModel(repository) as T
            }
        }
    }
}
