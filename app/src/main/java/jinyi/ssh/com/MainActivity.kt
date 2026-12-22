package jinyi.ssh.com

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.theme.MiuixSshTheme
import jinyi.ssh.com.ui.settings.AppearanceViewModel
import jinyi.ssh.com.ui.shell.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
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

    MiuixSshTheme(preferences = prefs) {
        AppRoot(
            container = container,
            appearanceVm = appearanceVm,
            preferences = prefs
        )
    }
}
