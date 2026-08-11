package jinyi.ssh.com.ui.hosts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dns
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.AuthType
import jinyi.ssh.com.data.model.HostProfile
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import jinyi.ssh.com.ui.shell.LocalAppSkin
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HostListScreen(
    container: AppContainer,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onConnect: (Long) -> Unit
) {
    val hosts by container.hostRepository.observeHosts()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<HostProfile?>(null) }
    val hideAddress = LocalAppSkin.current.hideHostAddress
    val locations by container.ipLocationRepository.locations.collectAsStateWithLifecycle()

    LaunchedEffect(hosts) {
        hosts.forEach { container.ipLocationRepository.lookup(it.host) }
    }

    AppScreenScaffold(
        title = "SSHbox",
        subtitle = if (hosts.isEmpty()) "尚未添加服务器" else "${hosts.size} 台服务器",
        applyBottomInset = false,
        actions = {
            IconButton(onClick = onAdd) {
                Icon(MiuixIcons.Add, contentDescription = "添加主机")
            }
        }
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
                                imageVector = Icons.Outlined.Dns,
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
                // Compact stat row, mirroring SukiSU's home-screen counters.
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
                            label = "已连接过",
                            value = hosts.count { it.lastConnectedAt != null }.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                item { SmallTitle(text = "我的服务器", insideMargin = PaddingValues(16.dp, 4.dp)) }
                items(hosts, key = { it.id }) { host ->
                    HostCard(
                        host = host,
                        hideAddress = hideAddress,
                        region = locations[host.host]?.region,
                        onOpen = { onOpen(host.id) },
                        onConnect = { onConnect(host.id) },
                        onDelete = { pendingDelete = host }
                    )
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    val target = pendingDelete
    OverlayDialog(
        show = target != null,
        title = "删除主机",
        summary = target?.let { "确定删除「${it.name}」吗？保存的密码也会一并清除。" },
        onDismissRequest = { pendingDelete = null }
    ) {
        Row {
            TextButton(
                text = "取消",
                onClick = { pendingDelete = null },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.size(12.dp))
            TextButton(
                text = "删除",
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

@Composable
private fun HostCard(
    host: HostProfile,
    hideAddress: Boolean,
    region: String?,
    onOpen: () -> Unit,
    onConnect: () -> Unit,
    onDelete: () -> Unit
) {
    AppCard(onClick = onOpen) {
        BasicComponent(
            title = host.name,
            summary = if (hideAddress) {
                // The note is user-provided and intentionally non-sensitive.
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
                            color = if (host.lastConnectedAt != null) {
                                Color(0xFF36D167)
                            } else {
                                MiuixTheme.colorScheme.onSurfaceVariantSummary.copy(alpha = 0.5f)
                            },
                            shape = CircleShape
                        )
                )
            },
            endActions = {
                IconButton(onClick = onConnect) {
                    Icon(MiuixIcons.Play, contentDescription = "连接终端")
                }
                IconButton(onClick = onDelete) {
                    Icon(MiuixIcons.Delete, contentDescription = "删除")
                }
            },
            onClick = onOpen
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
                // The region resolves asynchronously and simply appears once it lands.
                text = if (region != null) "$auth · $region" else auth,
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = host.lastConnectedAt?.let { "上次连接 ${formatTime(it)}" } ?: "尚未连接",
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}

/** SukiSU-style mini counter: a small label above a large number. */
@Composable
private fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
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
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

private val timeFormat = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())

private fun formatTime(epochMillis: Long): String = timeFormat.format(Date(epochMillis))
