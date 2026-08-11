package jinyi.ssh.com

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.theme.MiuixSshTheme
import jinyi.ssh.com.theme.isDarkMode
import jinyi.ssh.com.ui.settings.AppearanceViewModel
import jinyi.ssh.com.ui.shell.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val container = (application as MiuixSshApp).container
            MiuixSshRoot(container)
        }
    }
}

@Composable
private fun MiuixSshRoot(container: AppContainer) {
    val appearanceVm: AppearanceViewModel = viewModel(
        factory = AppearanceViewModel.factory(container.appearanceRepository)
    )
    val prefs by appearanceVm.preferences.collectAsStateWithLifecycle()

    val dark = isDarkMode(prefs.colorSchemeMode)
    val view = LocalView.current
    SideEffect {
        val window = (view.context as Activity).window
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    MiuixSshTheme(colorSchemeMode = prefs.colorSchemeMode) {
        AppRoot(
            container = container,
            appearanceVm = appearanceVm,
            preferences = prefs
        )
    }
}
