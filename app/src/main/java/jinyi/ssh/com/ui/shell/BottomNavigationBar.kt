package jinyi.ssh.com.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import jinyi.ssh.com.data.model.BottomBarStyle
import jinyi.ssh.com.theme.isInDarkTheme
import jinyi.ssh.com.ui.component.liquid.IosLiquidGlassNavigationBar
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun AppBottomNavigationBar(
    style: BottomBarStyle,
    items: List<String>,
    icons: List<ImageVector>,
    selectedIndex: Int,
    backdrop: LayerBackdrop?,
    blurActive: Boolean,
    blurRadius: Float,
    glassAlpha: Float,
    showSessionBadge: Boolean,
    onItemSelected: (Int) -> Unit
) {
    val badge: (@Composable () -> Unit)? = if (showSessionBadge) ({ Badge() }) else null
    val effectiveStyle = if (style == BottomBarStyle.OS4_GLASS && !isRuntimeShaderSupported()) {
        BottomBarStyle.FLOATING_CAPSULE
    } else {
        style
    }
    val isDark = isInDarkTheme()

    when (effectiveStyle) {
        BottomBarStyle.OS4_GLASS -> {
            val glassItems = remember(items, icons, showSessionBadge) {
                List(items.size) { i ->
                    GlassNavigationItem(
                        icon = icons[i],
                        label = items[i],
                        badge = if (showSessionBadge && i == 0) ({ Badge() }) else null
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                GlassNavigationBar(
                    items = glassItems,
                    selectedIndex = selectedIndex,
                    onSelect = onItemSelected,
                    backdrop = backdrop,
                    modifier = Modifier.width((items.size * 84).dp + 16.dp),
                    style = GlassDefaults.style(isDark)
                )
            }
        }

        BottomBarStyle.LIQUID_GLASS -> {
            val navigationItems = remember(items, icons) {
                List(items.size) { i -> NavigationItem(items[i], icons[i]) }
            }
            val liquidWidth = (items.size * 74).dp + 96.dp
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                IosLiquidGlassNavigationBar(
                    modifier = Modifier.width(liquidWidth),
                    items = navigationItems,
                    selectedIndex = selectedIndex,
                    onItemClick = onItemSelected,
                    backdrop = backdrop,
                    isBlurActive = blurActive && backdrop != null,
                    badge = { index -> if (index == 0) badge else null }
                )
            }
        }

        BottomBarStyle.FLOATING_CAPSULE -> {
            val activeBlur = blurActive && backdrop != null
            val floatingBarColor = if (activeBlur) {
                Color.Transparent
            } else {
                MiuixTheme.colorScheme.surfaceContainer
            }
            val floatingBarShape = RoundedCornerShape(FloatingToolbarDefaults.CornerRadius)
            val floatingStroke = remember(isDark) {
                if (isDark) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight
            }
            val blendAlpha = (0.28f + glassAlpha * 0.55f).coerceIn(0.28f, 0.72f)
            FloatingNavigationBar(
                modifier = if (activeBlur) {
                    Modifier
                        .textureBlur(
                            backdrop = backdrop,
                            shape = floatingBarShape,
                            blurRadius = blurRadius,
                            colors = BlurDefaults.blurColors(
                                blendColors = listOf(
                                    BlendColorEntry(
                                        color = MiuixTheme.colorScheme.surfaceContainer.copy(alpha = blendAlpha)
                                    )
                                )
                            )
                        )
                        .edgeStroke(floatingBarShape, floatingStroke)
                } else {
                    Modifier
                },
                color = floatingBarColor
            ) {
                items.forEachIndexed { index, label ->
                    FloatingNavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { onItemSelected(index) },
                        icon = icons[index],
                        label = label,
                        enabled = true,
                        badge = if (index == 0) badge else null
                    )
                }
            }
        }

        BottomBarStyle.CLASSIC_BAR -> {
            val activeBlur = blurActive && backdrop != null
            val barColor = if (activeBlur) Color.Transparent else MiuixTheme.colorScheme.surface
            val blendAlpha = (0.35f + glassAlpha * 0.55f).coerceIn(0.35f, 0.78f)
            Box(
                modifier = Modifier
                    .then(
                        if (activeBlur) {
                            Modifier.textureBlur(
                                backdrop = backdrop,
                                shape = RectangleShape,
                                blurRadius = blurRadius,
                                colors = BlurDefaults.blurColors(
                                    blendColors = listOf(
                                        BlendColorEntry(
                                            color = MiuixTheme.colorScheme.surface.copy(alpha = blendAlpha)
                                        )
                                    )
                                )
                            )
                        } else {
                            Modifier
                        }
                    )
                    .background(barColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                NavigationBar(
                    color = barColor,
                    showDivider = !activeBlur
                ) {
                    items.forEachIndexed { index, label ->
                        NavigationBarItem(
                            selected = selectedIndex == index,
                            onClick = { onItemSelected(index) },
                            icon = icons[index],
                            label = label,
                            enabled = true,
                            badge = if (index == 0) badge else null
                        )
                    }
                }
            }
        }
    }
}
