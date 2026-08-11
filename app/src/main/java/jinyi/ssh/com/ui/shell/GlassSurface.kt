package jinyi.ssh.com.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.highlight.Highlight
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Zero-radius rounded corners; [androidx.compose.ui.graphics.RectangleShape] is not corner-based. */
val SquareShape = RoundedCornerShape(0.dp)

@Composable
fun GlassSurface(
    backdrop: LayerBackdrop,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    blurRadius: Float = 24f,
    glassAlpha: Float = 0.22f,
    // Must stay a CornerBasedShape: Miuix's highlight shader falls back to a half-height corner
    // radius for any other shape, which paints a capsule-shaped glass edge over a square bar.
    shape: Shape = SquareShape,
    content: @Composable () -> Unit
) {
    val background = MiuixTheme.colorScheme.background
    // Follows the app's own light/dark choice rather than the system one.
    val dark = background.luminance() < 0.5f
    // Tinting with the theme background (rather than white) is what keeps a frosted bar reading as
    // the same material as the page; a white wash turns muddy grey on a dark theme.
    val blend = background.copy(alpha = (0.30f + glassAlpha).coerceIn(0.3f, 0.8f))
    val highlight = if (dark) {
        Highlight.GlassStrokeMiddleDark
    } else {
        Highlight.GlassStrokeMiddleLight
    }

    if (enabled) {
        Box(
            modifier = modifier.textureBlur(
                backdrop = backdrop,
                shape = shape,
                blurRadius = blurRadius,
                colors = BlurDefaults.blurColors(
                    blendColors = listOf(
                        BlendColorEntry(blend, BlurBlendMode.SrcOver)
                    ),
                    brightness = if (dark) -0.01f else 0.02f,
                    contrast = 1.04f,
                    saturation = 1.2f
                ),
                highlight = highlight
            )
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = MiuixTheme.colorScheme.surface.copy(alpha = 0.88f)
        ) {
            content()
        }
    }
}
