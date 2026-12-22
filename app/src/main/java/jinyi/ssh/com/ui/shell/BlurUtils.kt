/*
 * Adapted from HyperMusicCover (https://github.com/zyl6932/HyperMusicCover).
 * Licensed under the Apache License, Version 2.0.
 */
package jinyi.ssh.com.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

object TopBarBlurConfig {
    const val GradientCurve: Float = 10f
}

@Composable
fun rememberBlurBackdrop(): LayerBackdrop? {
    if (!isRuntimeShaderSupported()) return null
    val surfaceColor = MiuixTheme.colorScheme.surface
    return rememberLayerBackdrop(backgroundColor = surfaceColor)
}

@Composable
fun ProgressiveBlurredTopBar(
    backdrop: LayerBackdrop?,
    blurEnabled: Boolean,
    blurRadius: Float,
    tint: Color = MiuixTheme.colorScheme.surface,
    tintAlpha: Float = 0.30f,
    content: @Composable () -> Unit
) {
    val blurActive = blurEnabled && backdrop != null
    Box {
        if (blurActive) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .progressiveTextureBlur(
                        backdrop = backdrop,
                        shape = RectangleShape,
                        gradient = ProgressiveBlur.Top.copy(curve = TopBarBlurConfig.GradientCurve),
                        blurRadius = blurRadius,
                        colors = BlurDefaults.blurColors(
                            blendColors = if (tintAlpha > 0f) {
                                listOf(BlendColorEntry(color = tint.copy(alpha = tintAlpha)))
                            } else {
                                emptyList()
                            }
                        )
                    )
            )
        }
        content()
    }
}

/**
 * Shared scroll physics matching HyperMusicCover / HyperOS:
 * damped overscroll feeding `ScrollBehavior.state.overscrollOffset` so glass top bar
 * buttons react smoothly even on short pages.
 */
@Composable
fun Modifier.pageScrollModifiers(
    showTopAppBar: Boolean,
    topAppBarScrollBehavior: ScrollBehavior
): Modifier {
    val state = topAppBarScrollBehavior.state
    val onOffsetChanged: (Float) -> Unit = remember(state) { { state.overscrollOffset = it } }
    return this
        .scrollEndHaptic()
        .overScrollVertical(onOffsetChanged = if (showTopAppBar) onOffsetChanged else null)
        .then(if (showTopAppBar) Modifier.nestedScroll(topAppBarScrollBehavior.nestedScrollConnection) else Modifier)
}

@Composable
fun pageContentWindowInsets(): WindowInsets =
    WindowInsets.systemBars
        .add(WindowInsets.displayCutout)
        .add(WindowInsets.captionBar)
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
