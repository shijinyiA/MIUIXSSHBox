package jinyi.ssh.com.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import jinyi.ssh.com.BuildConfig
import jinyi.ssh.com.data.model.AppearancePreferences
import jinyi.ssh.com.theme.MODE_DARK
import jinyi.ssh.com.theme.MODE_LIGHT
import jinyi.ssh.com.theme.isDarkMode
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import jinyi.ssh.com.ui.shell.InfoRow
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val SectionMargin = PaddingValues(16.dp, 4.dp)

private data class Credit(val name: String, val summary: String, val url: String)

private val OPEN_SOURCE = listOf(
    Credit("compose-miuix-ui", "HyperOS 风格的 Compose 组件库", "https://github.com/miuix-kotlin-multiplatform/miuix"),
    Credit("sshj", "SSH / SFTP 协议实现", "https://github.com/hierynomus/sshj"),
    Credit("Bouncy Castle", "密钥生成与加解密", "https://github.com/bcgit/bc-java"),
    Credit("Coil", "壁纸图片加载", "https://github.com/coil-kt/coil"),
    Credit("Jetpack Compose", "界面框架", "https://developer.android.com/jetpack/compose")
)

@Composable
fun AppearanceSettingsScreen(
    appearanceVm: AppearanceViewModel,
    preferences: AppearancePreferences
) {
    val uriHandler = LocalUriHandler.current
    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) appearanceVm.setWallpaper(uri)
    }

    AppScreenScaffold(
        title = "设置",
        subtitle = "外观与项目信息",
        applyBottomInset = false
    ) { padding, scrollBehavior ->
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .scrollEndHaptic()
                .overScrollVertical()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .padding(horizontal = 12.dp),
            contentPadding = padding,
            overscrollEffect = null,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { SmallTitle(text = "背景", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        SwitchPreference(
                            title = "深色模式",
                            summary = "默认背景仅提供浅色与深色",
                            checked = isDarkMode(preferences.colorSchemeMode),
                            onCheckedChange = { dark ->
                                appearanceVm.setColorSchemeMode(if (dark) MODE_DARK else MODE_LIGHT)
                            }
                        )
                        HorizontalDivider()
                        ArrowPreference(
                            title = "自定义壁纸",
                            summary = if (preferences.wallpaperUri.isNullOrBlank()) {
                                "未设置，使用纯色背景"
                            } else {
                                "已设置，全屏铺满显示"
                            },
                            onClick = { picker.launch("image/*") }
                        )
                        HorizontalDivider()
                        ArrowPreference(
                            title = "清除壁纸",
                            summary = "恢复浅色 / 深色纯色背景",
                            onClick = { appearanceVm.clearWallpaper() }
                        )
                    }
                }
            }

            item { SmallTitle(text = "毛玻璃", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        SwitchPreference(
                            title = "毛玻璃效果",
                            summary = "顶栏与底栏实时模糊其下滚动的内容",
                            checked = preferences.glassEnabled,
                            onCheckedChange = { appearanceVm.setGlassEnabled(it) }
                        )
                        HorizontalDivider()
                        SettingSlider(
                            value = preferences.blurRadius,
                            valueRange = 8f..80f,
                            enabled = preferences.glassEnabled,
                            label = { "模糊半径  ${it.toInt()} dp" },
                            onCommit = { appearanceVm.setBlurRadius(it) }
                        )
                        HorizontalDivider()
                        SettingSlider(
                            value = preferences.glassAlpha,
                            valueRange = 0.05f..0.55f,
                            label = { "玻璃浓度  ${"%.2f".format(it)}" },
                            onCommit = { appearanceVm.setGlassAlpha(it) }
                        )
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

            item { SmallTitle(text = "界面", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        InfoRow(title = "应用", value = "SSHbox")
                        InfoRow(
                            title = "版本",
                            value = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                        )
                        InfoRow(
                            title = "设计语言",
                            value = "Miuix",
                            bottomPadding = 0.dp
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
 * Slider that keeps the dragged value locally and only persists it once the gesture ends; writing
 * to DataStore on every frame of a drag stalls the whole UI thread.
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
