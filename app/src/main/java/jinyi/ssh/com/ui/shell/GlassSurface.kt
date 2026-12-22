package jinyi.ssh.com.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Zero-radius rounded corners; RectangleShape is not corner-based. */
val SquareShape = RoundedCornerShape(0.dp)

@Composable
fun GlassSurface(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    blurRadius: Float = 24f,
    glassAlpha: Float = 0.22f,
    shape: Shape = SquareShape,
    showEdgeStroke: Boolean = true,
    content: @Composable () -> Unit
) {
    val background = MiuixTheme.colorScheme.background
    val dark = background.luminance() < 0.5f
    val blend = background.copy(alpha = (0.30f + glassAlpha).coerceIn(0.3f, 0.8f))
    val stroke = if (dark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight

    if (enabled && backdrop != null) {
        Box(
            modifier = modifier
                .textureBlur(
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
                    )
                )
                .then(if (showEdgeStroke) Modifier.edgeStroke(shape, stroke) else Modifier)
        ) {
            content()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = 0.90f)
        ) {
            content()
        }
    }
}
