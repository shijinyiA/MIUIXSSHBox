package jinyi.ssh.com.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

const val MODE_LIGHT = "Light"
const val MODE_DARK = "Dark"

fun isDarkMode(colorSchemeMode: String): Boolean = colorSchemeMode != MODE_LIGHT

@Composable
fun MiuixSshTheme(
    colorSchemeMode: String = MODE_DARK,
    content: @Composable () -> Unit
) {
    // Only the two static schemes are offered; the Monet modes read the system palette and are
    // unreliable across ROMs.
    val mode = if (isDarkMode(colorSchemeMode)) ColorSchemeMode.Dark else ColorSchemeMode.Light
    val controller = remember(mode) { ThemeController(colorSchemeMode = mode) }
    MiuixTheme(controller = controller, content = content)
}
