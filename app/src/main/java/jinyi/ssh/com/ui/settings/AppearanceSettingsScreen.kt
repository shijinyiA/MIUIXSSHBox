package jinyi.ssh.com.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jinyi.ssh.com.BuildConfig
import jinyi.ssh.com.data.model.AppearancePreferences
import jinyi.ssh.com.data.model.BottomBarStyle
import jinyi.ssh.com.theme.LocalOs4Ui
import jinyi.ssh.com.theme.MODE_DARK
import jinyi.ssh.com.theme.MODE_LIGHT
import jinyi.ssh.com.theme.MODE_MONET_DARK
import jinyi.ssh.com.theme.MODE_MONET_LIGHT
import jinyi.ssh.com.theme.MODE_MONET_SYSTEM
import jinyi.ssh.com.theme.MODE_SYSTEM
import jinyi.ssh.com.ui.component.animation.FoldUnder
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppDialog
import jinyi.ssh.com.ui.shell.AppDialogButton
import jinyi.ssh.com.ui.shell.AppDialogButtonRole
import jinyi.ssh.com.ui.shell.AppDropdownPreference
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import jinyi.ssh.com.ui.shell.InfoRow
import jinyi.ssh.com.ui.shell.LocalAppSkin
import jinyi.ssh.com.ui.shell.pageScrollModifiers
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

private val SectionMargin = PaddingValues(16.dp, 4.dp)

private val UI_STYLES = listOf("HyperOS 4 玻璃", "HyperOS 3 经典")

private val COLOR_MODE_LABELS = listOf(
    "跟随系统",
    "浅色",
    "深色",
    "莫奈 · 跟随系统",
    "莫奈 · 浅色",
    "莫奈 · 深色"
)

private val COLOR_MODE_KEYS = listOf(
    MODE_SYSTEM,
    MODE_LIGHT,
    MODE_DARK,
    MODE_MONET_SYSTEM,
    MODE_MONET_LIGHT,
    MODE_MONET_DARK
)

private val BOTTOM_BAR_LABELS = listOf(
    "OS4 玻璃胶囊",
    "液态玻璃",
    "悬浮胶囊",
    "经典底栏"
)

private val BOTTOM_BAR_VALUES = listOf(
    BottomBarStyle.OS4_GLASS,
    BottomBarStyle.LIQUID_GLASS,
    BottomBarStyle.FLOATING_CAPSULE,
    BottomBarStyle.CLASSIC_BAR
)

private data class Credit(val name: String, val summary: String, val url: String)

private val OPEN_SOURCE = listOf(
    Credit("compose-miuix-ui", "HyperOS 风格 Compose 组件库 (0.9.5-rc06)", "https://github.com/compose-miuix-ui/miuix"),
    Credit("HyperMusicCover", "OS4 玻璃、液态玻璃与动画设计参考", "https://github.com/zyl6932/HyperMusicCover"),
    Credit("HyperCeiler", "悬浮胶囊与底栏交互设计参考", "https://github.com/ReChronoRain/HyperCeiler"),
    Credit("sshj", "SSH / SFTP 协议实现", "https://github.com/hierynomus/sshj"),
    Credit("ed25519-java", "Ed25519 密钥与签名支持", "https://github.com/str4d/ed25519-java"),
    Credit("Bouncy Castle", "密钥生成与加解密", "https://github.com/bcgit/bc-java"),
    Credit("Coil", "壁纸图片加载", "https://github.com/coil-kt/coil"),
    Credit("Jetpack Compose", "界面框架", "https://developer.android.com/jetpack/compose")
)

private const val LICENSE_SUMMARY = "MIT + NO CLAUDE License (MITNC-1.0)"
private const val LICENSE_GITHUB_URL = "https://github.com/shijinyiA/MIUIXSSHBox/blob/main/License"

@Composable
fun AppearanceSettingsScreen(
    appearanceVm: AppearanceViewModel,
    preferences: AppearancePreferences
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val skin = LocalAppSkin.current
    val os4Ui = LocalOs4Ui.current
    val os4Supported = remember { isRuntimeShaderSupported() }
    var showLicenseDialog by remember { mutableStateOf(false) }
    val licenseText = remember(context) {
        runCatching {
            context.assets.open("LICENSE").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrElse {
            LICENSE_SUMMARY
        }
    }
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) appearanceVm.setWallpaper(uri)
    }

    AppScreenScaffold(
        title = "设置",
        subtitle = "外观、动效与项目信息",
        applyBottomInset = false,
        dialogs = {
            AppDialog(
                show = showLicenseDialog,
                title = "开源许可",
                summary = LICENSE_SUMMARY,
                onDismissRequest = { showLicenseDialog = false }
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .background(
                                MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                                RoundedCornerShape(12.dp)
                            )
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        SelectionContainer {
                            Text(
                                text = licenseText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = MiuixTheme.colorScheme.onSurface
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        AppDialogButton(
                            text = "GitHub 查看",
                            onClick = { uriHandler.openUri(LICENSE_GITHUB_URL) },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        AppDialogButton(
                            text = "关闭",
                            role = AppDialogButtonRole.Primary,
                            onClick = { showLicenseDialog = false },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    ) { padding, scrollBehavior ->
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .pageScrollModifiers(showTopAppBar = true, topAppBarScrollBehavior = scrollBehavior)
                .padding(horizontal = 12.dp),
            contentPadding = padding,
            overscrollEffect = null,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SmallTitle(text = "外观与主题", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        if (os4Supported) {
                            AppDropdownPreference(
                                title = "界面风格",
                                items = UI_STYLES,
                                selectedIndex = if (preferences.useOs4Ui) 0 else 1,
                                onSelectedIndexChange = { appearanceVm.setUseOs4Ui(it == 0) }
                            )
                            HorizontalDivider()
                        }

                        val colorIndex = COLOR_MODE_KEYS.indexOf(preferences.colorSchemeMode).coerceAtLeast(0)
                        AppDropdownPreference(
                            title = "配色模式",
                            items = COLOR_MODE_LABELS,
                            selectedIndex = colorIndex,
                            onSelectedIndexChange = { idx ->
                                appearanceVm.setColorSchemeMode(COLOR_MODE_KEYS[idx])
                            }
                        )
                        HorizontalDivider()

                        val barIndex = BOTTOM_BAR_VALUES.indexOf(preferences.bottomBarStyle).coerceAtLeast(0)
                        AppDropdownPreference(
                            title = "底栏样式",
                            items = BOTTOM_BAR_LABELS,
                            selectedIndex = barIndex,
                            onSelectedIndexChange = { idx ->
                                appearanceVm.setBottomBarStyle(BOTTOM_BAR_VALUES[idx])
                            }
                        )

                        FoldUnder(visible = os4Ui) {
                            Column {
                                HorizontalDivider()
                                SwitchPreference(
                                    title = "卡片玻璃质感",
                                    summary = "为 OS4 卡片绘制高光描边与投影",
                                    checked = preferences.cardGlass,
                                    onCheckedChange = { appearanceVm.setCardGlass(it) }
                                )
                            }
                        }
                    }
                }
            }

            item { SmallTitle(text = "背景与模糊", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        ArrowPreference(
                            title = "自定义壁纸",
                            summary = if (skin.hasWallpaper) {
                                "已设置，全屏铺满显示"
                            } else {
                                "未设置，使用纯色背景"
                            },
                            onClick = { picker.launch("image/*") }
                        )
                        FoldUnder(visible = skin.hasWallpaper) {
                            Column {
                                HorizontalDivider()
                                ArrowPreference(
                                    title = "清除壁纸",
                                    summary = "恢复纯色主题背景",
                                    onClick = { appearanceVm.clearWallpaper() }
                                )
                            }
                        }
                        HorizontalDivider()
                        SwitchPreference(
                            title = "实时毛玻璃",
                            summary = "顶栏与底栏实时模糊其下滚动的内容",
                            checked = preferences.glassEnabled,
                            onCheckedChange = { appearanceVm.setGlassEnabled(it) }
                        )
                        FoldUnder(visible = preferences.glassEnabled) {
                            Column {
                                HorizontalDivider()
                                SettingSlider(
                                    value = preferences.blurRadius,
                                    valueRange = 8f..64f,
                                    label = { "模糊半径  ${it.toInt()} dp" },
                                    onCommit = { appearanceVm.setBlurRadius(it) }
                                )
                                HorizontalDivider()
                                SettingSlider(
                                    value = preferences.glassAlpha,
                                    valueRange = 0.05f..0.55f,
                                    label = { String.format(Locale.US, "玻璃浓度  %.2f", it) },
                                    onCommit = { appearanceVm.setGlassAlpha(it) }
                                )
                            }
                        }
                    }
                }
            }

            item { SmallTitle(text = "隐私", insideMargin = SectionMargin) }
            item {
                AppCard {
                    SwitchPreference(
                        title = "隐藏主机地址",
                        summary = "首页不显示 IP 地址，仅显示服务器备注",
                        checked = preferences.hideHostAddress,
                        onCheckedChange = { appearanceVm.setHideHostAddress(it) }
                    )
                }
            }

            item { SmallTitle(text = "关于", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        Column(modifier = Modifier.padding(16.dp)) {
                            InfoRow(title = "应用", value = "SSHbox")
                            InfoRow(
                                title = "版本",
                                value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                            )
                            InfoRow(
                                title = "设计语言",
                                value = if (os4Ui) "Miuix · HyperOS 4 玻璃" else "Miuix · HyperOS 3 经典",
                                bottomPadding = 0.dp
                            )
                        }
                        HorizontalDivider()
                        ArrowPreference(
                            title = "开源许可",
                            summary = LICENSE_SUMMARY,
                            onClick = { showLicenseDialog = true }
                        )
                    }
                }
            }

            item { SmallTitle(text = "开源项目", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        OPEN_SOURCE.forEachIndexed { index, credit ->
                            if (index > 0) HorizontalDivider()
                            ArrowPreference(
                                title = credit.name,
                                summary = credit.summary,
                                onClick = { uriHandler.openUri(credit.url) }
                            )
                        }
                    }
                }
            }

            item { SmallTitle(text = "作者", insideMargin = SectionMargin) }
            item {
                AppCard {
                    ArrowPreference(
                        title = "锦衣",
                        summary = "github.com/shijinyia",
                        onClick = { uriHandler.openUri("https://github.com/shijinyia") }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

/**
 * Slider that keeps the dragged value locally and persists only once the gesture ends.
 */
@Composable
private fun SettingSlider(
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    label: (Float) -> String,
    onCommit: (Float) -> Unit,
    enabled: Boolean = true
) {
    var dragged by remember { mutableStateOf<Float?>(null) }
    val shown = dragged ?: value

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(text = label(shown), style = MiuixTheme.textStyles.headline1)
        Slider(
            value = shown,
            onValueChange = { dragged = it },
            onValueChangeFinished = {
                dragged?.let(onCommit)
                dragged = null
            },
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        )
    }
}
