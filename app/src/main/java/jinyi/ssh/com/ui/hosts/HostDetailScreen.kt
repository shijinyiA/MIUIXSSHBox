package jinyi.ssh.com.ui.hosts

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.HostProfile
import jinyi.ssh.com.ssh.ServerMetrics
import jinyi.ssh.com.ssh.formatBytes
import jinyi.ssh.com.ssh.formatKb
import jinyi.ssh.com.ssh.formatRate
import jinyi.ssh.com.ssh.formatUptime
import jinyi.ssh.com.ui.shell.AppBarIconButton
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import jinyi.ssh.com.ui.shell.InfoRow
import jinyi.ssh.com.ui.shell.LocalAppSkin
import jinyi.ssh.com.ui.shell.UsageBar
import jinyi.ssh.com.ui.shell.pageScrollModifiers
import jinyi.ssh.com.ui.shell.usageColor
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

private val SectionMargin = PaddingValues(16.dp, 4.dp)

@Composable
fun HostDetailScreen(
    container: AppContainer,
    hostId: Long,
    refreshKey: Int = 0,
    onBack: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenSftp: () -> Unit,
    onEdit: () -> Unit
) {
    val monitor = container.serverMonitor
    val state by monitor.state.collectAsStateWithLifecycle()
    val hideAddress = LocalAppSkin.current.hideHostAddress

    val backIcon = remember { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
    val editIcon = remember { MiuixIcons.Symbol.Edit.toImageVector() }
    val tasksIcon = remember { MiuixIcons.Symbol.Tasks.toImageVector() }
    val folderIcon = remember { MiuixIcons.Symbol.Folder.toImageVector() }
    val okIcon = remember { MiuixIcons.Symbol.Ok.toImageVector() }
    val refreshIcon = remember { MiuixIcons.Symbol.Refresh.toImageVector() }

    var profile by remember { mutableStateOf<HostProfile?>(null) }
    LaunchedEffect(hostId, refreshKey) {
        val loaded = container.hostRepository.getHost(hostId, includeSecrets = false)
        profile = loaded
        if (refreshKey > 0) {
            monitor.restart(hostId)
        }
    }

    DisposableEffect(hostId) {
        monitor.start(hostId)
        onDispose { monitor.stop() }
    }

    val metrics = state.metrics

    AppScreenScaffold(
        title = if (hideAddress) {
            profile?.let { it.name.ifBlank { it.note.ifBlank { "服务器" } } } ?: "服务器"
        } else {
            state.title.ifBlank { "服务器" }
        },
        subtitle = if (hideAddress) {
            profile?.note?.ifBlank { "地址已隐藏" } ?: "地址已隐藏"
        } else {
            state.subtitle
        },
        navigationIcon = {
            AppBarIconButton(onClick = onBack) {
                Icon(backIcon, contentDescription = "返回")
            }
        },
        actions = {
            AppBarIconButton(onClick = onEdit) {
                Icon(editIcon, contentDescription = "编辑主机")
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
            item {
                StatusCard(
                    connecting = state.connecting,
                    connected = state.connected,
                    error = state.error,
                    uptimeSeconds = metrics?.uptimeSeconds ?: 0L,
                    osName = metrics?.osName.orEmpty(),
                    okIcon = okIcon,
                    refreshIcon = refreshIcon,
                    onRetry = { monitor.restart(hostId) }
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionCard(
                        title = "终端",
                        summary = "交互式 Shell",
                        icon = { Icon(tasksIcon, contentDescription = null) },
                        onClick = onOpenTerminal,
                        modifier = Modifier.weight(1f)
                    )
                    ActionCard(
                        title = "文件",
                        summary = "SFTP 管理",
                        icon = { Icon(folderIcon, contentDescription = null) },
                        onClick = onOpenSftp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { SmallTitle(text = "实时监控", insideMargin = SectionMargin) }

            item { CpuCard(metrics) }
            item { MemoryCard(metrics) }

            if (metrics != null && metrics.disks.isNotEmpty()) {
                item { DiskCard(metrics) }
            }

            item { NetworkCard(metrics) }

            item { SmallTitle(text = "硬件与系统", insideMargin = SectionMargin) }
            item { SystemInfoCard(metrics) }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatusCard(
    connecting: Boolean,
    connected: Boolean,
    error: String?,
    uptimeSeconds: Long,
    osName: String,
    okIcon: androidx.compose.ui.graphics.vector.ImageVector,
    refreshIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onRetry: () -> Unit
) {
    val headline = when {
        connecting -> "连接中"
        connected -> "运行中"
        else -> "未连接"
    }
    val accent = when {
        connected -> Color(0xFF36D167)
        connecting -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.error
    }
    val dark = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val tint = when {
        connected -> if (dark) Color(0xFF1A3825) else Color(0xFFDFFAE4)
        connecting -> MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
        else -> Color.Transparent
    }

    AppCard {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tint)
        ) {
            if (connected || connecting) {
                Icon(
                    imageVector = if (connected) okIcon else refreshIcon,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.14f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(140.dp)
                )
            }
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    text = headline,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = when {
                        error != null -> error
                        connected && uptimeSeconds > 0 -> "已运行 ${formatUptime(uptimeSeconds)}"
                        connected -> "正在采集数据..."
                        else -> "等待连接"
                    },
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                if (osName.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = osName,
                        style = MiuixTheme.textStyles.body2,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                    )
                }
                if (error != null || (!connected && !connecting)) {
                    Spacer(Modifier.height(12.dp))
                    TextButton(
                        text = "重新连接",
                        onClick = onRetry
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionCard(
    title: String,
    summary: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(modifier = modifier, onClick = onClick) {
        Column(modifier = Modifier.padding(16.dp)) {
            icon()
            Spacer(Modifier.height(10.dp))
            Text(text = title, fontWeight = FontWeight.SemiBold)
            Text(
                text = summary,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}

@Composable
private fun CpuCard(metrics: ServerMetrics?) {
    val percent = metrics?.cpuPercent
    val animatedPercent by animateFloatAsState(
        targetValue = (percent ?: 0f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cpuProgress"
    )
    AppCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (percent != null) {
                    CircularProgressIndicator(
                        progress = { animatedPercent },
                        size = 84.dp,
                        strokeWidth = 9.dp
                    )
                    Text(
                        text = "${(animatedPercent * 100).toInt()}%",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = usageColor(animatedPercent)
                    )
                } else {
                    CircularProgressIndicator(
                        progress = null,
                        size = 84.dp,
                        strokeWidth = 9.dp
                    )
                }
            }
            Spacer(Modifier.padding(horizontal = 9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "CPU 使用率", fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = metrics?.cpuModel?.takeIf { it.isNotBlank() } ?: "读取中...",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Text(
                    text = "${metrics?.cpuCores ?: 0} 核心",
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = String.format(
                        Locale.US,
                        "负载 %.2f / %.2f / %.2f",
                        metrics?.load1 ?: 0f,
                        metrics?.load5 ?: 0f,
                        metrics?.load15 ?: 0f
                    ),
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
        }
    }
}

@Composable
private fun MemoryCard(metrics: ServerMetrics?) {
    AppCard {
        Column(modifier = Modifier.padding(18.dp)) {
            UsageBar(
                label = "内存",
                detail = if (metrics == null) {
                    "读取中..."
                } else {
                    "${formatKb(metrics.memUsedKb)} / ${formatKb(metrics.memTotalKb)}"
                },
                percent = metrics?.memPercent ?: 0f
            )
            if (metrics != null && metrics.swapTotalKb > 0L) {
                Spacer(Modifier.height(16.dp))
                UsageBar(
                    label = "交换分区",
                    detail = "${formatKb(metrics.swapUsedKb)} / ${formatKb(metrics.swapTotalKb)}",
                    percent = metrics.swapPercent
                )
            }
        }
    }
}

@Composable
private fun DiskCard(metrics: ServerMetrics) {
    AppCard {
        Column(modifier = Modifier.padding(18.dp)) {
            metrics.disks.forEachIndexed { index, disk ->
                if (index > 0) Spacer(Modifier.height(16.dp))
                UsageBar(
                    label = disk.mount,
                    detail = "${formatBytes(disk.usedBytes)} / ${formatBytes(disk.totalBytes)} · ${disk.filesystem}",
                    percent = disk.percent
                )
            }
        }
    }
}

@Composable
private fun NetworkCard(metrics: ServerMetrics?) {
    AppCard {
        Column {
            BasicComponent(
                title = "下行速率",
                summary = "累计接收 ${formatBytes(metrics?.netRxTotal ?: 0L)}",
                endActions = {
                    Text(
                        text = formatRate(metrics?.netRxBytesPerSec),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
            HorizontalDivider()
            BasicComponent(
                title = "上行速率",
                summary = "累计发送 ${formatBytes(metrics?.netTxTotal ?: 0L)}",
                endActions = {
                    Text(
                        text = formatRate(metrics?.netTxBytesPerSec),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            )
        }
    }
}

@Composable
private fun SystemInfoCard(metrics: ServerMetrics?) {
    AppCard {
        Column(modifier = Modifier.padding(16.dp)) {
            InfoRow(title = "主机名", value = metrics?.hostname?.takeIf { it.isNotBlank() } ?: "--")
            InfoRow(title = "发行版", value = metrics?.osName?.takeIf { it.isNotBlank() } ?: "--")
            InfoRow(title = "内核", value = metrics?.kernel?.takeIf { it.isNotBlank() } ?: "--")
            InfoRow(title = "架构", value = metrics?.arch?.takeIf { it.isNotBlank() } ?: "--")
            InfoRow(
                title = "处理器",
                value = metrics?.cpuModel?.takeIf { it.isNotBlank() }?.let { "$it · ${metrics.cpuCores} 核" } ?: "--"
            )
            InfoRow(title = "运行时长", value = formatUptime(metrics?.uptimeSeconds ?: 0L))
            InfoRow(title = "进程数", value = metrics?.processCount?.takeIf { it > 0 }?.toString() ?: "--")
            InfoRow(
                title = "登录用户",
                value = metrics?.loggedInUsers?.toString() ?: "--",
                bottomPadding = 0.dp
            )
        }
    }
}
