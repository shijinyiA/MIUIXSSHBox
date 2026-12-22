package jinyi.ssh.com.ui.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Scale
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

/**
 * Edge-to-edge app background. A custom wallpaper fills the whole window; otherwise
 * the theme surface color is used.
 */
@Composable
fun AppBackground(
    wallpaperPath: String?,
    hasWallpaper: Boolean = false,
    modifier: Modifier = Modifier
) {
    val background = MiuixTheme.colorScheme.surface
    val wallpaperFile = remember(wallpaperPath, hasWallpaper) {
        if (hasWallpaper && !wallpaperPath.isNullOrBlank()) File(wallpaperPath) else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(background)
    ) {
        if (wallpaperFile != null) {
            Image(
                painter = rememberAsyncImagePainter(
                    ImageRequest.Builder(LocalContext.current)
                        .data(wallpaperFile)
                        .scale(Scale.FILL)
                        .crossfade(true)
                        .build()
                ),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            // Keeps card and bar text legible over bright photos without hiding the wallpaper.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(background.copy(alpha = 0.14f))
            )
        }
    }
}
