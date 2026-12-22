package jinyi.ssh.com.ui.hosts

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.AuthType
import jinyi.ssh.com.data.model.HostProfile
import jinyi.ssh.com.ui.shell.AppBarIconButton
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppDialog
import jinyi.ssh.com.ui.shell.AppDialogButton
import jinyi.ssh.com.ui.shell.AppDialogButtonRole
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import jinyi.ssh.com.ui.shell.LocalAppSkin
import jinyi.ssh.com.ui.shell.pageScrollModifiers
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Computer
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Play
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val hostTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())

@Composable
fun HostListScreen(
    container: AppContainer,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onConnect: (Long) -> Unit
) {
    val hosts by container.hostRepository.observeHosts()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val sessionState by container.sessionManager.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<HostProfile?>(null) }
    val hideAddress = LocalAppSkin.current.hideHostAddress
    val locations by container.ipLocationRepository.locations.collectAsStateWithLifecycle()

    val addIcon = remember { MiuixIcons.Symbol.Add.toImageVector() }
    val computerIcon = remember { MiuixIcons.Symbol.Computer.toImageVector() }
    val playIcon = remember { MiuixIcons.Symbol.Play.toImageVector() }
    val deleteIcon = remember { MiuixIcons.Symbol.Delete.toImageVector() }

    LaunchedEffect(hosts) {
        hosts.forEach { container.ipLocationRepository.lookup(it.host) }
    }

    val activeHostId = if (sessionState.connected) sessionState.hostId else null
    val subtitle = when {
        hosts.isEmpty() -> "尚未添加服务器"
        activeHostId != null -> "${hosts.size} 台服务器 · 1 个活跃会话"
        else -> "${hosts.size} 台服务器"
    }

    AppScreenScaffold(
        title = "SSHbox",
        subtitle = subtitle,
        applyBottomInset = false,
        actions = {
            AppBarIconButton(onClick = onAdd) {
                Icon(addIcon, contentDescription = "添加主机")
            }
        },
        dialogs = {
            val target = pendingDelete
            AppDialog(
                show = target != null,
                title = "删除主机",
                summary = target?.let { "确定删除「${it.name}」吗？保存的密码也会一并清除。" },
                onDismissRequest = { pendingDelete = null }
            ) {
                Row {
                    AppDialogButton(
                        text = "取消",
                        onClick = { pendingDelete = null },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(12.dp))
                    AppDialogButton(
                        text = "删除",
                        role = AppDialogButtonRole.Destructive,
                        onClick = {
                            val victim = target
                            pendingDelete = null
                            if (victim != null) scope.launch { container.hostRepository.delete(victim.id) }
                        },
                        modifier = Modifier.weight(1f)
                    )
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
            if (hosts.isEmpty()) {
                item {
                    AppCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = computerIcon,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.4f),
                                modifier = Modifier.size(64.dp)
                            )
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "还没有主机",
                                style = MiuixTheme.textStyles.title3,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "点击右上角 + 添加你的第一台服务器",
                                style = MiuixTheme.textStyles.body2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                            )
                        }
                    }
                }
            } else {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            label = "服务器",
                            value = hosts.size.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        StatCard(
                            label = if (activeHostId != null) "活跃会话" else "已连接过",
                            value = if (activeHostId != null) "1" else hosts.count { it.lastConnectedAt != null }.toString(),
                            accentColor = if (activeHostId != null) Color(0xFF36D167) else MiuixTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item { SmallTitle(text = "我的服务器", insideMargin = PaddingValues(16.dp, 4.dp)) }
                items(hosts, key = { it.id }) { host ->
                    HostCard(
                        host = host,
                        isActive = host.id == activeHostId,
                        hideAddress = hideAddress,
                        region = locations[host.host]?.region,
                        playIcon = playIcon,
                        deleteIcon = deleteIcon,
                        onOpen = { onOpen(host.id) },
                        onConnect = { onConnect(host.id) },
                        onDelete = { pendingDelete = host }
                    )
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HostCard(
    host: HostProfile,
    isActive: Boolean,
    hideAddress: Boolean,
    region: String?,
    playIcon: androidx.compose.ui.graphics.vector.ImageVector,
    deleteIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onOpen: () -> Unit,
    onConnect: () -> Unit,
    onDelete: () -> Unit
) {
    AppCard(onClick = onOpen) {
        BasicComponent(
            title = host.name,
            summary = if (hideAddress) {
                host.note.ifBlank { "地址已隐藏" }
            } else {
                "${host.username}@${host.host}:${host.port}"
            },
            startAction = {
                Box(
                    modifier = Modifier
                        .padding(end = 14.dp)
                        .size(10.dp)
                        .background(
                            color = when {
                                isActive -> Color(0xFF36D167)
                                host.lastConnectedAt != null -> MiuixTheme.colorScheme.primary
                                else -> MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.45f)
                            },
                            shape = CircleShape
                        )
                )
            },
            endActions = {
                IconButton(onClick = onConnect) {
                    Icon(playIcon, contentDescription = "连接终端")
                }
                IconButton(onClick = onDelete) {
                    Icon(deleteIcon, contentDescription = "删除")
                }
            }
        )
        HorizontalDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val auth = if (host.authType == AuthType.PRIVATE_KEY) "密钥认证" else "密码认证"
            Text(
                text = if (region != null) "$auth · $region" else auth,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = when {
                    isActive -> "会话运行中"
                    host.lastConnectedAt != null -> "上次连接 ${formatTime(host.lastConnectedAt)}"
                    else -> "尚未连接"
                },
                style = MiuixTheme.textStyles.body2,
                color = if (isActive) Color(0xFF36D167) else MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accentColor: Color = MiuixTheme.colorScheme.onSurface
) {
    AppCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = accentColor
            )
        }
    }
}

private fun formatTime(epochMillis: Long): String =
    hostTimeFormatter.format(Instant.ofEpochMilli(epochMillis))
