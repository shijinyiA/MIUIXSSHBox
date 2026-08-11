package jinyi.ssh.com.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/** Wallpaper/blur settings shared by every screen so composables don't have to thread them through. */
@Immutable
data class AppSkin(
    val backdrop: LayerBackdrop,
    val glassEnabled: Boolean,
    val blurRadius: Float,
    val glassAlpha: Float,
    val wallpaperPath: String?,
    val hasWallpaper: Boolean,
    val hideHostAddress: Boolean
)

val LocalAppSkin = staticCompositionLocalOf<AppSkin> {
    error("AppSkin not provided")
}

/** Height the shared navigation bar occupies, for screens that draw underneath it. */
val LocalBottomBarHeight = compositionLocalOf { 0.dp }

/** Frosted bar used for top/bottom chrome, mirroring the HyperOS translucent bars. */
@Composable
fun BlurredBar(
    modifier: Modifier = Modifier,
    shape: Shape = SquareShape,
    content: @Composable () -> Unit
) {
    val skin = LocalAppSkin.current
    GlassSurface(
        backdrop = skin.backdrop,
        modifier = modifier.fillMaxWidth(),
        enabled = skin.glassEnabled,
        blurRadius = skin.blurRadius,
        glassAlpha = skin.glassAlpha,
        shape = shape,
        content = content
    )
}

/**
 * Wraps a screen body so the chrome bars blur it. The bars live in the [Scaffold]'s own slots,
 * which are placed outside this layer, so recording it cannot feed back into itself.
 *
 * The wallpaper is painted inside the layer as well — otherwise the bars would blur the scrolling
 * cards while the wallpaper behind them stayed sharp.
 */
@Composable
fun BackdropSource(
    wallpaperPath: String?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val skin = LocalAppSkin.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .layerBackdrop(skin.backdrop)
    ) {
        AppBackground(wallpaperPath = wallpaperPath)
        content()
    }
}

/**
 * Standard content block. Only the top/bottom bars run a real blur pass; over a wallpaper the
 * blocks are simply translucent, because one render-effect layer per list item costs a frame
 * budget the scroller cannot afford.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val skin = LocalAppSkin.current
    val surface = MiuixTheme.colorScheme.surfaceContainer
    val color = if (skin.hasWallpaper) {
        surface.copy(alpha = (0.60f + skin.glassAlpha).coerceIn(0.5f, 0.95f))
    } else {
        surface
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(color = color),
        insideMargin = insideMargin,
        pressFeedbackType = if (onClick == null) PressFeedbackType.None else PressFeedbackType.Sink,
        showIndication = onClick != null,
        onClick = onClick,
        content = content
    )
}

/** Standard page chrome: transparent scaffold plus a collapsing Miuix large title. */
@Composable
fun AppScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    /** Tab screens sit above the shared navigation bar, which already reserves the bottom inset. */
    applyBottomInset: Boolean = true,
    wallpaperPath: String? = LocalAppSkin.current.wallpaperPath,
    content: @Composable (PaddingValues, ScrollBehavior) -> Unit
) {
    val scrollBehavior = MiuixScrollBehavior()
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout).let {
        if (applyBottomInset) it else it.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
    }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentWindowInsets = insets,
        popupHost = {},
        topBar = {
            // Left unfrosted on purpose: the title sits directly on the wallpaper.
            Column {
                TopAppBar(
                    title = title,
                    subtitle = subtitle,
                    color = Color.Transparent,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    scrollBehavior = scrollBehavior
                )
                // With frosted glass the transparent title bar blends into whatever scrolls
                // beneath it; a hairline keeps the title area visually separate.
                if (LocalAppSkin.current.glassEnabled) {
                    HorizontalDivider()
                }
            }
        }
    ) { padding ->
        val extraBottom = if (applyBottomInset) 0.dp else LocalBottomBarHeight.current
        BackdropSource(wallpaperPath = wallpaperPath) {
            content(padding.plusBottom(extraBottom), scrollBehavior)
        }
    }
}

/**
 * Miuix's Scaffold hands out a live [PaddingValues] that it mutates during measurement, so this
 * delegates instead of snapshotting the values.
 */
private fun PaddingValues.plusBottom(extra: Dp): PaddingValues {
    if (extra == 0.dp) return this
    val base = this
    return object : PaddingValues {
        override fun calculateLeftPadding(layoutDirection: LayoutDirection) =
            base.calculateLeftPadding(layoutDirection)

        override fun calculateTopPadding() = base.calculateTopPadding()

        override fun calculateRightPadding(layoutDirection: LayoutDirection) =
            base.calculateRightPadding(layoutDirection)

        override fun calculateBottomPadding() = base.calculateBottomPadding() + extra
    }
}

/** Title over value line, the layout Miuix uses for read-only detail rows. */
@Composable
fun InfoRow(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    bottomPadding: androidx.compose.ui.unit.Dp = 18.dp
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            fontSize = MiuixTheme.textStyles.headline1.fontSize,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface
        )
        Text(
            text = value,
            fontSize = MiuixTheme.textStyles.body2.fontSize,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(top = 2.dp, bottom = bottomPadding)
        )
    }
}

/** Labelled progress bar used across the monitoring dashboard. */
@Composable
fun UsageBar(
    label: String,
    detail: String,
    percent: Float,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${(percent * 100).toInt()}%",
                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = usageColor(percent)
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = percent.coerceIn(0f, 1f),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = detail,
            fontSize = MiuixTheme.textStyles.body2.fontSize,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
        )
    }
}

@Composable
fun usageColor(percent: Float): Color = when {
    percent >= 0.9f -> MiuixTheme.colorScheme.error
    percent >= 0.75f -> Color(0xFFF0A93C)
    else -> MiuixTheme.colorScheme.primary
}
