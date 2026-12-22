package jinyi.ssh.com.ui.sftp

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.ssh.SftpEntry
import jinyi.ssh.com.ssh.SshSessionManager
import jinyi.ssh.com.ssh.formatBytes
import jinyi.ssh.com.ui.shell.AppBarIconButton
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppDialog
import jinyi.ssh.com.ui.shell.AppDialogButton
import jinyi.ssh.com.ui.shell.AppDialogButtonRole
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import jinyi.ssh.com.ui.shell.pageScrollModifiers
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.AddFolder
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.File
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.More
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val SectionMargin = PaddingValues(16.dp, 4.dp)
private val sftpTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault())

@Composable
fun SftpScreen(
    container: AppContainer,
    hostId: Long,
    onBack: () -> Unit
) {
    val session = container.sessionManager
    val entries by session.sftpEntries.collectAsStateWithLifecycle()
    val path by session.sftpPath.collectAsStateWithLifecycle()
    val error by session.sftpError.collectAsStateWithLifecycle()
    val transfer by session.sftpTransfer.collectAsStateWithLifecycle()
    val terminal by session.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val backIcon = remember { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
    val uploadIcon = remember { MiuixIcons.Symbol.UploadCloud.toImageVector() }
    val addFolderIcon = remember { MiuixIcons.Symbol.AddFolder.toImageVector() }
    val refreshIcon = remember { MiuixIcons.Symbol.Refresh.toImageVector() }
    val folderIcon = remember { MiuixIcons.Symbol.Folder.toImageVector() }
    val fileIcon = remember { MiuixIcons.Symbol.File.toImageVector() }
    val moreIcon = remember { MiuixIcons.Symbol.More.toImageVector() }

    var actionTarget by remember { mutableStateOf<SftpEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<SftpEntry?>(null) }
    var renameTarget by remember { mutableStateOf<SftpEntry?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var showCreateDir by remember { mutableStateOf(false) }
    var newDirName by remember { mutableStateOf("") }

    val uploadPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) session.uploadUri(uri)
    }

    LaunchedEffect(hostId, terminal.hostId, terminal.connected, terminal.connecting) {
        if (terminal.hostId == hostId && terminal.connected) {
            session.openSftp()
        } else if (terminal.hostId != hostId || !terminal.connecting) {
            session.connectIfNeeded(hostId)
        }
    }

    AppScreenScaffold(
        title = "文件",
        subtitle = path,
        navigationIcon = {
            AppBarIconButton(onClick = onBack) {
                Icon(backIcon, contentDescription = "返回")
            }
        },
        actions = {
            AppBarIconButton(onClick = { uploadPicker.launch("*/*") }) {
                Icon(uploadIcon, contentDescription = "上传文件")
            }
            AppBarIconButton(
                onClick = {
                    newDirName = ""
                    showCreateDir = true
                }
            ) {
                Icon(addFolderIcon, contentDescription = "新建目录")
            }
            AppBarIconButton(onClick = { scope.launch { session.listSftp(path) } }) {
                Icon(refreshIcon, contentDescription = "刷新")
            }
        },
        dialogs = {
            val target = actionTarget
            AppDialog(
                show = target != null,
                title = target?.name,
                summary = when {
                    target == null -> null
                    target.isDirectory -> "目录"
                    else -> buildString {
                        append(formatBytes(target.size))
                        if (target.permissions.isNotBlank()) append(" · ${target.permissions}")
                    }
                },
                onDismissRequest = { actionTarget = null }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (target?.isDirectory == false) {
                        AppDialogButton(
                            text = "下载到本机",
                            role = AppDialogButtonRole.Primary,
                            onClick = {
                                val entry = target
                                actionTarget = null
                                session.downloadEntry(entry)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    AppDialogButton(
                        text = "重命名",
                        onClick = {
                            renameTarget = target
                            renameValue = target?.name.orEmpty()
                            actionTarget = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppDialogButton(
                        text = "删除",
                        role = AppDialogButtonRole.Destructive,
                        onClick = {
                            deleteTarget = target
                            actionTarget = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppDialogButton(
                        text = "取消",
                        onClick = { actionTarget = null },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            val pendingDelete = deleteTarget
            AppDialog(
                show = pendingDelete != null,
                title = "确认删除",
                summary = pendingDelete?.let { entry ->
                    if (entry.isDirectory) {
                        "确定删除空目录「${entry.name}」吗？"
                    } else {
                        "确定删除文件「${entry.name}」吗？此操作无法撤销。"
                    }
                },
                onDismissRequest = { deleteTarget = null }
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    AppDialogButton(
                        text = "取消",
                        onClick = { deleteTarget = null },
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    AppDialogButton(
                        text = "删除",
                        role = AppDialogButtonRole.Destructive,
                        onClick = {
                            val entry = pendingDelete
                            deleteTarget = null
                            if (entry != null) session.deleteEntry(entry)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            val renaming = renameTarget
            AppDialog(
                show = renaming != null,
                title = "重命名",
                onDismissRequest = { renameTarget = null }
            ) {
                Column {
                    TextField(
                        value = renameValue,
                        onValueChange = { renameValue = it },
                        label = "新名称",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        AppDialogButton(
                            text = "取消",
                            onClick = { renameTarget = null },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        AppDialogButton(
                            text = "确定",
                            role = AppDialogButtonRole.Primary,
                            onClick = {
                                val entry = renaming
                                val name = renameValue.trim()
                                renameTarget = null
                                if (entry != null && name.isNotEmpty()) session.renameEntry(entry, name)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            AppDialog(
                show = showCreateDir,
                title = "新建目录",
                onDismissRequest = { showCreateDir = false }
            ) {
                Column {
                    TextField(
                        value = newDirName,
                        onValueChange = { newDirName = it },
                        label = "目录名",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        AppDialogButton(
                            text = "取消",
                            onClick = { showCreateDir = false },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(12.dp))
                        AppDialogButton(
                            text = "创建",
                            role = AppDialogButtonRole.Primary,
                            onClick = {
                                val name = newDirName.trim()
                                showCreateDir = false
                                if (name.isNotEmpty()) session.createDirectory(name)
                            },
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
            transfer?.let { current ->
                item {
                    AppCard {
                        BasicComponent(
                            title = current.label,
                            summary = current.message ?: "进行中...",
                            startAction = if (current.running) {
                                { InfiniteProgressIndicator(size = 22.dp) }
                            } else {
                                null
                            },
                            endActions = if (current.running) {
                                null
                            } else {
                                { TextButton(text = "知道了", onClick = { session.clearTransfer() }) }
                            }
                        )
                    }
                }
            }

            error?.let { message ->
                item {
                    AppCard {
                        Text(
                            text = message,
                            modifier = Modifier.padding(16.dp),
                            color = MiuixTheme.colorScheme.error
                        )
                    }
                }
            }

            item {
                SmallTitle(
                    text = if (entries.isEmpty()) "空目录" else "${entries.size} 个项目",
                    insideMargin = SectionMargin
                )
            }

            if (path != "." && path != "/") {
                item {
                    AppCard(
                        onClick = {
                            scope.launch { session.listSftp(SshSessionManager.parentRemotePath(path)) }
                        }
                    ) {
                        BasicComponent(
                            title = "..",
                            summary = "返回上级目录",
                            startAction = {
                                Icon(
                                    folderIcon,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 12.dp)
                                )
                            }
                        )
                    }
                }
            }

            items(entries, key = { it.path }) { entry ->
                AppCard(
                    onClick = {
                        if (entry.isDirectory) {
                            scope.launch { session.listSftp(entry.path) }
                        } else {
                            actionTarget = entry
                        }
                    }
                ) {
                    BasicComponent(
                        title = entry.name,
                        summary = buildString {
                            append(if (entry.isDirectory) "目录" else formatBytes(entry.size))
                            if (entry.permissions.isNotBlank()) append(" · ${entry.permissions}")
                            if (entry.modifiedAt > 0L) {
                                append(" · ${sftpTimeFormatter.format(Instant.ofEpochMilli(entry.modifiedAt))}")
                            }
                        },
                        startAction = {
                            Icon(
                                imageVector = if (entry.isDirectory) folderIcon else fileIcon,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 12.dp)
                            )
                        },
                        endActions = {
                            IconButton(onClick = { actionTarget = entry }) {
                                Icon(moreIcon, contentDescription = "更多操作")
                            }
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
