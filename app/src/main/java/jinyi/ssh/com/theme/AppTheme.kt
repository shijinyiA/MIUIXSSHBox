package jinyi.ssh.com.theme

import android.app.Activity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.core.view.WindowCompat
import jinyi.ssh.com.data.model.AppearancePreferences
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

const val MODE_SYSTEM = "System"
const val MODE_LIGHT = "Light"
const val MODE_DARK = "Dark"
const val MODE_MONET_SYSTEM = "MonetSystem"
const val MODE_MONET_LIGHT = "MonetLight"
const val MODE_MONET_DARK = "MonetDark"

fun parseColorSchemeMode(mode: String): ColorSchemeMode = when (mode) {
    MODE_LIGHT -> ColorSchemeMode.Light
    MODE_DARK -> ColorSchemeMode.Dark
    MODE_MONET_SYSTEM -> ColorSchemeMode.MonetSystem
    MODE_MONET_LIGHT -> ColorSchemeMode.MonetLight
    MODE_MONET_DARK -> ColorSchemeMode.MonetDark
    else -> ColorSchemeMode.System
}

/** Whether OS4 glass interface is actively drawn (setting AND runtime shader support). */
val LocalOs4Ui = staticCompositionLocalOf { false }

/** Whether OS4 cards draw bloom rim stroke and shadow. */
val LocalCardGlass = staticCompositionLocalOf { true }

/** The page backdrop sampled by glass popups, dropdowns, and dialogs. */
val LocalPageBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private class SurfaceBackdrop(private val color: Color) : Backdrop {
    override val isCoordinatesDependent: Boolean = false

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float
    ) {
        drawRect(color)
    }
}

@Composable
fun rememberSurfaceBackdrop(): Backdrop {
    val surface = MiuixTheme.colorScheme.surface
    return remember(surface) { SurfaceBackdrop(surface) }
}

@Composable
@ReadOnlyComposable
fun isInDarkTheme(): Boolean {
    val surface = MiuixTheme.colorScheme.surface
    val luminance = 0.2126f * surface.red + 0.7152f * surface.green + 0.0722f * surface.blue
    return luminance < 0.5f
}

@Composable
fun MiuixSshTheme(
    preferences: AppearancePreferences,
    content: @Composable () -> Unit
) {
    val mode = parseColorSchemeMode(preferences.colorSchemeMode)
    val controller = remember(mode) { ThemeController(colorSchemeMode = mode) }
    val os4Ui = remember(preferences.useOs4Ui) {
        preferences.useOs4Ui && isRuntimeShaderSupported()
    }

    MiuixTheme(controller = controller) {
        val isDark = isInDarkTheme()
        val view = LocalView.current
        if (!view.isInEditMode) {
            SideEffect {
                val window = (view.context as? Activity)?.window ?: return@SideEffect
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
        val rootBackdrop = rememberSurfaceBackdrop()
        CompositionLocalProvider(
            LocalOs4Ui provides os4Ui,
            LocalCardGlass provides preferences.cardGlass,
            LocalPageBackdrop provides rootBackdrop
        ) {
            // Root Scaffold hosts glass dialogs and dropdowns above every screen and bottom bar.
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0)
            ) {
                content()
            }
        }
    }
}
