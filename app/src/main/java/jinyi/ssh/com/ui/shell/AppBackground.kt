package jinyi.ssh.com.ui.shell

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.size.Scale
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.io.File

/**
 * Edge-to-edge app background. A custom wallpaper is cropped to fill the whole window; otherwise
 * the plain theme background is used so light/dark mode is the only colour choice.
 */
@Composable
fun AppBackground(
    wallpaperPath: String?,
    modifier: Modifier = Modifier
) {
    val background = MiuixTheme.colorScheme.background
    val wallpaperFile = wallpaperPath
        ?.takeIf { it.isNotBlank() }
        ?.let(::File)
        ?.takeIf { it.exists() }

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
