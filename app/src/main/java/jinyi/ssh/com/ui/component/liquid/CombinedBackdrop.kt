/*
 * Adapted from HyperMusicCover (https://github.com/zyl6932/HyperMusicCover),
 * HyperNavBar (https://github.com/HyperNavBar/HyperNavBar), and
 * Kyant0/AndroidLiquidGlass (https://github.com/Kyant0/AndroidLiquidGlass).
 * Licensed under the Apache License, Version 2.0.
 */
package jinyi.ssh.com.ui.component.liquid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import top.yukonga.miuix.kmp.blur.Backdrop

/**
 * Composites [first] then [second] so the liquid glass pill refracts both the page background
 * and the accented tab icons underneath it.
 */
@Stable
class CombinedBackdrop(
    val first: Backdrop,
    val second: Backdrop
) : Backdrop {

    override val isCoordinatesDependent: Boolean = first.isCoordinatesDependent || second.isCoordinatesDependent

    override val offsetResidualX: Float get() = first.offsetResidualX
    override val offsetResidualY: Float get() = first.offsetResidualY

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Float
    ) {
        with(first) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
        with(second) { drawBackdrop(density, coordinates, layerBlock, downscaleFactor) }
    }
}

@Composable
fun rememberCombinedBackdrop(first: Backdrop, second: Backdrop): Backdrop =
    remember(first, second) { CombinedBackdrop(first, second) }
