package jinyi.ssh.com.ui.shell

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import jinyi.ssh.com.theme.LocalCardGlass
import jinyi.ssh.com.theme.LocalOs4Ui
import jinyi.ssh.com.theme.LocalPageBackdrop
import jinyi.ssh.com.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.preference.WindowDropdownPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.window.WindowDialog

/** Wallpaper/blur settings shared by every screen so composables don't thread them through. */
@Immutable
data class AppSkin(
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

/**
 * Standard content block. In OS4 mode with card glass enabled, adds glass rim stroke and shadow
 * matching HyperMusicCover / HyperOS 4 design language.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CardDefaults.CornerRadius,
    onClick: (() -> Unit)? = null,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val skin = LocalAppSkin.current
    val surface = MiuixTheme.colorScheme.surfaceContainer
    val color = if (skin.hasWallpaper) {
        surface.copy(alpha = (0.58f + skin.glassAlpha).coerceIn(0.5f, 0.94f))
    } else {
        surface
    }
    val useOs4Card = LocalOs4Ui.current && LocalCardGlass.current

    if (useOs4Card) {
        val isDark = isInDarkTheme()
        val shape = remember(cornerRadius) { GlassShape(cornerRadius) }
        val fallbackShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .glassPanel(
                    backdrop = null,
                    shape = shape,
                    style = GlassDefaults.style(isDark),
                    stroke = GlassEdgeStrokes.forTheme(isDark),
                    shadow = GlassShadows.Regular,
                    fallback = Modifier.background(color, fallbackShape)
                )
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = cornerRadius,
                colors = CardDefaults.defaultColors(color = Color.Transparent),
                insideMargin = insideMargin,
                pressFeedbackType = if (onClick == null) PressFeedbackType.None else PressFeedbackType.Sink,
                showIndication = onClick != null,
                onClick = onClick,
                content = content
            )
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = cornerRadius,
            colors = CardDefaults.defaultColors(color = color),
            insideMargin = insideMargin,
            pressFeedbackType = if (onClick == null) PressFeedbackType.None else PressFeedbackType.Sink,
            showIndication = onClick != null,
            onClick = onClick,
            content = content
        )
    }
}

@Composable
fun AppBarIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    if (LocalOs4Ui.current) {
        GlassIconButton(onClick = onClick, modifier = modifier, content = content)
    } else {
        IconButton(onClick = onClick, modifier = modifier, content = content)
    }
}

enum class AppDialogButtonRole { Normal, Primary, Destructive }

@Composable
fun AppDialog(
    show: Boolean,
    title: String? = null,
    summary: String? = null,
    modifier: Modifier = Modifier,
    onDismissRequest: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    if (LocalOs4Ui.current) {
        val stroke = GlassEdgeStrokes.forTheme(
            isDark = MiuixTheme.colorScheme.background.luminance() < 0.5f,
            light = GlassEdgeStrokes.MiddleLight,
            dark = GlassEdgeStrokes.MiddleDark
        )
        GlassDialog(
            onDismissRequest = { onDismissRequest?.invoke() },
            show = show,
            backdrop = LocalPageBackdrop.current,
            modifier = modifier,
            title = title,
            summary = summary,
            material = GlassDialogDefaults.material(),
            stroke = stroke,
            content = content
        )
    } else {
        WindowDialog(
            show = show,
            modifier = modifier,
            title = title,
            summary = summary,
            onDismissRequest = onDismissRequest,
            content = content
        )
    }
}

@Composable
fun AppDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    role: AppDialogButtonRole = AppDialogButtonRole.Normal
) {
    if (LocalOs4Ui.current) {
        GlassDialogButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            role = when (role) {
                AppDialogButtonRole.Normal -> GlassDialogButtonRole.Normal
                AppDialogButtonRole.Primary -> GlassDialogButtonRole.Primary
                AppDialogButtonRole.Destructive -> GlassDialogButtonRole.Destructive
            }
        ) {
            Text(text = text, style = MiuixTheme.textStyles.button)
        }
    } else {
        TextButton(
            modifier = modifier,
            text = text,
            onClick = onClick,
            enabled = enabled,
            colors = when (role) {
                AppDialogButtonRole.Normal -> ButtonDefaults.textButtonColors()
                AppDialogButtonRole.Primary -> ButtonDefaults.textButtonColorsPrimary()
                AppDialogButtonRole.Destructive ->
                    ButtonDefaults.textButtonColors(textColor = MiuixTheme.colorScheme.error)
            }
        )
    }
}

@Composable
fun AppDropdownPreference(
    items: List<String>,
    selectedIndex: Int,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    showValue: Boolean = true,
    insideMargin: PaddingValues = BasicComponentDefaults.InsideMargin,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    onSelectedIndexChange: ((Int) -> Unit)? = null
) {
    if (LocalOs4Ui.current) {
        GlassDropdownPreference(
            onSelectedIndexChange = { onSelectedIndexChange?.invoke(it) },
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            backdrop = LocalPageBackdrop.current,
            modifier = modifier,
            enabled = enabled,
            showValue = showValue,
            summary = summary,
            insideMargin = insideMargin,
            onExpandedChange = onExpandedChange
        )
    } else {
        WindowDropdownPreference(
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            modifier = modifier,
            summary = summary,
            enabled = enabled,
            showValue = showValue,
            insideMargin = insideMargin,
            onExpandedChange = onExpandedChange,
            onSelectedIndexChange = onSelectedIndexChange
        )
    }
}

/**
 * Standard page chrome supporting both OS4 GlassTopAppBar and OS3 progressive blurred TopAppBar.
 * [dialogs] are placed outside the recorded backdrop layer so glass dialogs sample the page cleanly.
 */
@Composable
fun AppScreenScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    expandable: Boolean = true,
    /** Tab screens sit above the shared navigation bar, which reserves the bottom inset. */
    applyBottomInset: Boolean = true,
    wallpaperPath: String? = LocalAppSkin.current.wallpaperPath,
    dialogs: @Composable () -> Unit = {},
    content: @Composable (PaddingValues, ScrollBehavior) -> Unit
) {
    val skin = LocalAppSkin.current
    val scrollBehavior = MiuixScrollBehavior()
    val backdrop = rememberBlurBackdrop()
    val insets = WindowInsets.systemBars.union(WindowInsets.displayCutout).let {
        if (applyBottomInset) it else it.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
    }
    val useOs4 = LocalOs4Ui.current
    val isDark = isInDarkTheme()
    val extraBottom = if (applyBottomInset) 0.dp else LocalBottomBarHeight.current

    if (useOs4) {
        val surface = MiuixTheme.colorScheme.surface
        val bandBrush = remember(surface, skin.hasWallpaper) {
            if (skin.hasWallpaper) {
                Brush.verticalGradient(
                    0f to surface.copy(alpha = 0.28f),
                    1f to Color.Transparent
                )
            } else {
                GlassTopAppBarDefaults.bandBrush(surface)
            }
        }
        val stroke = GlassEdgeStrokes.forTheme(
            isDark = isDark,
            light = GlassEdgeStrokes.MiddleLight,
            dark = GlassEdgeStrokes.MiddleDark
        )
        CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
            Scaffold(
                modifier = modifier,
                containerColor = Color.Transparent,
                contentWindowInsets = insets,
                popupHost = {},
                topBar = {
                    GlassTopAppBar(
                        title = title,
                        subtitle = subtitle,
                        scrollBehavior = scrollBehavior,
                        backdrop = backdrop,
                        progressiveBlur = true,
                        expandable = expandable,
                        bandBrush = bandBrush,
                        style = GlassDefaults.style(isDark),
                        stroke = stroke,
                        navigationIcon = navigationIcon,
                        actions = actions
                    )
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                ) {
                    AppBackground(wallpaperPath = wallpaperPath, hasWallpaper = skin.hasWallpaper)
                    content(padding.plusBottom(extraBottom), scrollBehavior)
                }
            }
            dialogs()
        }
    } else {
        val blurActive = skin.glassEnabled && backdrop != null
        val barColor = if (blurActive) Color.Transparent else MiuixTheme.colorScheme.surface.let {
            if (skin.hasWallpaper) Color.Transparent else it
        }
        Scaffold(
            modifier = modifier,
            containerColor = Color.Transparent,
            contentWindowInsets = insets,
            popupHost = {},
            topBar = {
                ProgressiveBlurredTopBar(
                    backdrop = backdrop,
                    blurEnabled = skin.glassEnabled,
                    blurRadius = skin.blurRadius,
                    tintAlpha = if (skin.hasWallpaper) 0.12f else 0.30f
                ) {
                    TopAppBar(
                        title = title,
                        subtitle = subtitle,
                        expandable = expandable,
                        color = barColor,
                        navigationIcon = navigationIcon,
                        actions = actions,
                        scrollBehavior = scrollBehavior
                    )
                }
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (blurActive) Modifier.layerBackdrop(backdrop) else Modifier)
            ) {
                AppBackground(wallpaperPath = wallpaperPath, hasWallpaper = skin.hasWallpaper)
                content(padding.plusBottom(extraBottom), scrollBehavior)
            }
        }
        dialogs()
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
    bottomPadding: Dp = 18.dp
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

/** Labelled progress bar with spring-animated transitions across the monitoring dashboard. */
@Composable
fun UsageBar(
    label: String,
    detail: String,
    percent: Float,
    modifier: Modifier = Modifier
) {
    val animatedPercent by animateFloatAsState(
        targetValue = percent.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "usageBarProgress"
    )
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
                text = "${(animatedPercent * 100).toInt()}%",
                fontSize = MiuixTheme.textStyles.headline1.fontSize,
                fontWeight = FontWeight.SemiBold,
                color = usageColor(animatedPercent)
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { animatedPercent },
            modifier = Modifier.fillMaxWidth(),
            colors = ProgressIndicatorDefaults.progressIndicatorColors(
                foregroundColor = usageColor(animatedPercent)
            )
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
