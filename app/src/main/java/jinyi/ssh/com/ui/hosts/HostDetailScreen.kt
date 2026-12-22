package jinyi.ssh.com.ui.hosts

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import jinyi.ssh.com.ui.shell.LocalAppSkin
import jinyi.ssh.com.ui.shell.UsageBar
import jinyi.ssh.com.ui.shell.pageScrollModifiers
import jinyi.ssh.com.ui.shell.usageColor
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AllSdCardData
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.Ram
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Tasks
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

private val SectionMargin = PaddingValues(16.dp, 4.dp)
private val StatusGreen = Color(0xFF36D167)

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
    val refreshIcon = remember { MiuixIcons.Symbol.Refresh.toImageVector() }
    val cpuIcon = remember { MiuixIcons.Symbol.Processor.toImageVector() }
    val ramIcon = remember { MiuixIcons.Symbol.Ram.toImageVector() }
    val diskIcon = remember { MiuixIcons.Symbol.AllSdCardData.toImageVector() }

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
                StatusHeroCard(
                    connecting = state.connecting,
                    connected = state.connected,
                    error = state.error,
                    metrics = metrics,
                    refreshIcon = refreshIcon,
                    onRetry = { monitor.restart(hostId) }
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActionCard(
                        title = "终端",
                        summary = "交互式 Shell",
                        icon = tasksIcon,
                        onClick = onOpenTerminal,
                        modifier = Modifier.weight(1f)
                    )
                    ActionCard(
                        title = "文件",
                        summary = "SFTP 传输",
                        icon = folderIcon,
                        onClick = onOpenSftp,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { SmallTitle(text = "实时监控", insideMargin = SectionMargin) }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CpuMetricCard(
                        metrics = metrics,
                        icon = cpuIcon,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    MemoryMetricCard(
                        metrics = metrics,
                        icon = ramIcon,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            item { NetworkCard(metrics) }

            if (metrics != null && metrics.disks.isNotEmpty()) {
                item { DiskCard(metrics, diskIcon) }
            }

            item { SmallTitle(text = "硬件与系统", insideMargin = SectionMargin) }
            item { SystemInfoCard(metrics, profile?.note.orEmpty()) }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun StatusHeroCard(
    connecting: Boolean,
    connected: Boolean,
    error: String?,
    metrics: ServerMetrics?,
    refreshIcon: ImageVector,
    onRetry: () -> Unit
) {
    val headline = when {
        connecting -> "连接中"
        connected -> "运行中"
        else -> "未连接"
    }
    val accent = when {
        connected -> StatusGreen
        connecting -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.error
    }

    AppCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier
                            .background(accent.copy(alpha = 0.14f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(accent, CircleShape)
                        )
                        Text(
                            text = headline,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = accent
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = when {
                            error != null -> error
                            metrics?.osName?.isNotBlank() == true -> metrics.osName
                            connected -> "正在采集系统指标..."
                            connecting -> "正在建立 SSH 连接..."
                            else -> "等待连接"
                        },
                        style = MiuixTheme.textStyles.body2,
                        color = if (error != null) {
                            MiuixTheme.colorScheme.error
                        } else {
                            MiuixTheme.colorScheme.onSurfaceVariantSummary
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                if (error != null || (!connected && !connecting)) {
                    TextButton(
                        text = "重连",
                        onClick = onRetry
                    )
                } else {
                    IconButton(onClick = onRetry) {
                        Icon(
                            imageVector = refreshIcon,
                            contentDescription = "刷新监控"
                        )
                    }
                }
            }

            if (metrics != null) {
                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 12.dp)
                ) {
                    QuickSpecItem(
                        label = "核心",
                        value = "${metrics.cpuCores} 核",
                        modifier = Modifier.weight(1f)
                    )
                    QuickSpecItem(
                        label = "内存",
                        value = formatKb(metrics.memTotalKb),
                        modifier = Modifier.weight(1f)
                    )
                    QuickSpecItem(
                        label = "架构",
                        value = metrics.arch.ifBlank { "--" },
                        modifier = Modifier.weight(1f)
                    )
                    QuickSpecItem(
                        label = "运行",
                        value = formatUptime(metrics.uptimeSeconds),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSpecItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            maxLines = 1
        )
    }
}

@Composable
private fun ActionCard(
    title: String,
    summary: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AppCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                        RoundedCornerShape(11.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = summary,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CpuMetricCard(
    metrics: ServerMetrics?,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val percent = metrics?.cpuPercent
    val animatedPercent by animateFloatAsState(
        targetValue = (percent ?: 0f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cpuMetricProgress"
    )
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "CPU",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${metrics?.cpuCores ?: 0} 核",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (percent != null) "${(animatedPercent * 100).toInt()}%" else "--%",
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (percent != null) usageColor(animatedPercent) else MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
            Spacer(Modifier.height(8.dp))
            if (percent != null) {
                LinearProgressIndicator(
                    progress = { animatedPercent },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = usageColor(animatedPercent)
                    )
                )
            } else {
                LinearProgressIndicator(
                    progress = null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = String.format(
                    Locale.US,
                    "负载 %.2f / %.2f / %.2f",
                    metrics?.load1 ?: 0f,
                    metrics?.load5 ?: 0f,
                    metrics?.load15 ?: 0f
                ),
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MemoryMetricCard(
    metrics: ServerMetrics?,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val percent = metrics?.memPercent
    val animatedMem by animateFloatAsState(
        targetValue = (percent ?: 0f).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "memMetricProgress"
    )
    AppCard(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "内存",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (metrics != null && metrics.swapTotalKb > 0L) {
                        "Swap ${(metrics.swapPercent * 100).toInt()}%"
                    } else {
                        "RAM"
                    },
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (percent != null) "${(animatedMem * 100).toInt()}%" else "--%",
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (percent != null) usageColor(animatedMem) else MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
            Spacer(Modifier.height(8.dp))
            if (percent != null) {
                LinearProgressIndicator(
                    progress = { animatedMem },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = usageColor(animatedMem)
                    )
                )
            } else {
                LinearProgressIndicator(
                    progress = null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = if (metrics == null) {
                    "读取中..."
                } else {
                    "${formatKb(metrics.memUsedKb)} / ${formatKb(metrics.memTotalKb)}"
                },
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (metrics != null && metrics.swapTotalKb > 0L) {
                Text(
                    text = "Swap ${formatKb(metrics.swapUsedKb)} / ${formatKb(metrics.swapTotalKb)}",
                    fontSize = 11.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NetworkCard(metrics: ServerMetrics?) {
    AppCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "↓ 下行速率",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatRate(metrics?.netRxBytesPerSec),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "累计 ${formatBytes(metrics?.netRxTotal ?: 0L)}",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(vertical = 4.dp)
                    .width(0.5.dp)
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.12f))
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
            ) {
                Text(
                    text = "↑ 上行速率",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = StatusGreen
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatRate(metrics?.netTxBytesPerSec),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "累计 ${formatBytes(metrics?.netTxTotal ?: 0L)}",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DiskCard(metrics: ServerMetrics, icon: ImageVector) {
    AppCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "存储空间",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "${metrics.disks.size} 个挂载点",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                )
            }
            HorizontalDivider()
            Column(modifier = Modifier.padding(16.dp)) {
                metrics.disks.forEachIndexed { index, disk ->
                    if (index > 0) Spacer(Modifier.height(14.dp))
                    UsageBar(
                        label = disk.mount,
                        detail = "${formatBytes(disk.usedBytes)} / ${formatBytes(disk.totalBytes)} · ${disk.filesystem}",
                        percent = disk.percent
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemInfoCard(metrics: ServerMetrics?, note: String) {
    val rows = buildList {
        add("主机名" to (metrics?.hostname?.takeIf { it.isNotBlank() } ?: "--"))
        add("发行版" to (metrics?.osName?.takeIf { it.isNotBlank() } ?: "--"))
        add("内核版本" to (metrics?.kernel?.takeIf { it.isNotBlank() } ?: "--"))
        add("系统架构" to (metrics?.arch?.takeIf { it.isNotBlank() } ?: "--"))
        add(
            "处理器" to (
                metrics?.cpuModel?.takeIf { it.isNotBlank() }
                    ?.let { "$it · ${metrics.cpuCores} 核" }
                    ?: "--"
                )
        )
        add(
            "平均负载" to if (metrics != null) {
                String.format(Locale.US, "%.2f / %.2f / %.2f", metrics.load1, metrics.load5, metrics.load15)
            } else {
                "--"
            }
        )
        add("运行时长" to formatUptime(metrics?.uptimeSeconds ?: 0L))
        add(
            "进程 / 用户" to if (metrics != null) {
                "${metrics.processCount} 个进程 · ${metrics.loggedInUsers} 位在线"
            } else {
                "--"
            }
        )
        if (note.isNotBlank()) {
            add("备注" to note)
        }
    }

    AppCard {
        Column(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, (label, value) ->
                SpecRow(
                    label = label,
                    value = value,
                    showDivider = index < rows.lastIndex
                )
            }
        }
    }
}

@Composable
private fun SpecRow(
    label: String,
    value: String,
    showDivider: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = label,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MiuixTheme.textStyles.body2,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
        if (showDivider) {
            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        }
    }
}
