package jinyi.ssh.com.ui.keys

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.SshKeyProfile
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val SectionMargin = PaddingValues(16.dp, 4.dp)

@Composable
fun KeyManagerScreen(container: AppContainer) {
    val keys by container.keyRepository.observeKeys()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var showGenerate by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SshKeyProfile?>(null) }
    var genName by remember { mutableStateOf("id_ed25519") }
    var importName by remember { mutableStateOf("imported_key") }
    var importPem by remember { mutableStateOf("") }
    var importPass by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }

    AppScreenScaffold(
        title = "密钥",
        subtitle = if (keys.isEmpty()) "本地安全存储" else "${keys.size} 个密钥",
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
            item { SmallTitle(text = "新增", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        BasicComponent(
                            title = "生成 Ed25519 密钥",
                            summary = "在本机生成，私钥经加密后仅保存在设备上",
                            onClick = { showGenerate = true }
                        )
                        HorizontalDivider()
                        BasicComponent(
                            title = "导入私钥",
                            summary = "支持 OpenSSH / PEM 格式，可带口令",
                            onClick = { showImport = true }
                        )
                    }
                }
            }

            item { SmallTitle(text = "已保存", insideMargin = SectionMargin) }

            if (keys.isEmpty()) {
                item {
                    AppCard {
                        Text(
                            text = "暂无密钥。生成或导入后，可在主机编辑页选择使用。",
                            modifier = Modifier.padding(20.dp),
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                        )
                    }
                }
            } else {
                items(keys, key = { it.id }) { key ->
                    AppCard {
                        BasicComponent(
                            title = key.name,
                            summary = key.fingerprint,
                            endActions = {
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(key.publicKey))
                                        message = "已复制 ${key.name} 的公钥"
                                    }
                                ) {
                                    Icon(MiuixIcons.Copy, contentDescription = "复制公钥")
                                }
                                IconButton(onClick = { pendingDelete = key }) {
                                    Icon(MiuixIcons.Delete, contentDescription = "删除")
                                }
                            }
                        )
                    }
                }
            }

            message?.let { text ->
                item {
                    Text(
                        text = text,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    OverlayDialog(
        show = showGenerate,
        title = "生成密钥",
        onDismissRequest = { showGenerate = false }
    ) {
        Column {
            TextField(
                value = genName,
                onValueChange = { genName = it },
                label = "名称",
                useLabelAsPlaceholder = true,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            DialogButtons(
                confirmText = "生成",
                onCancel = { showGenerate = false },
                onConfirm = {
                    scope.launch {
                        runCatching {
                            container.keyRepository.generateEd25519(genName.ifBlank { "id_ed25519" })
                        }.onSuccess {
                            showGenerate = false
                            message = "密钥已生成"
                        }.onFailure {
                            message = it.message ?: "生成失败"
                        }
                    }
                }
            )
        }
    }

    OverlayDialog(
        show = showImport,
        title = "导入私钥",
        onDismissRequest = { showImport = false }
    ) {
        Column {
            TextField(
                value = importName,
                onValueChange = { importName = it },
                label = "名称",
                useLabelAsPlaceholder = true,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            TextField(
                value = importPem,
                onValueChange = { importPem = it },
                label = "粘贴私钥内容",
                useLabelAsPlaceholder = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )
            Spacer(Modifier.height(10.dp))
            TextField(
                value = importPass,
                onValueChange = { importPass = it },
                label = "口令（可选）",
                useLabelAsPlaceholder = true,
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
            DialogButtons(
                confirmText = "导入",
                onCancel = { showImport = false },
                onConfirm = {
                    scope.launch {
                        runCatching {
                            container.keyRepository.importKey(
                                name = importName.ifBlank { "imported_key" },
                                privateKeyPem = importPem,
                                passphrase = importPass.ifBlank { null }
                            )
                        }.onSuccess {
                            showImport = false
                            importPem = ""
                            importPass = ""
                            message = "密钥已导入"
                        }.onFailure {
                            message = it.message ?: "导入失败"
                        }
                    }
                }
            )
        }
    }

    val victim = pendingDelete
    OverlayDialog(
        show = victim != null,
        title = "删除密钥",
        summary = victim?.let { "删除「${it.name}」后，使用该密钥的主机将无法连接。" },
        onDismissRequest = { pendingDelete = null }
    ) {
        DialogButtons(
            confirmText = "删除",
            onCancel = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                if (victim != null) {
                    scope.launch {
                        container.keyRepository.delete(victim.id)
                        message = "已删除 ${victim.name}"
                    }
                }
            }
        )
    }
}

@Composable
private fun DialogButtons(
    confirmText: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        TextButton(
            text = "取消",
            onClick = onCancel,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        TextButton(
            text = confirmText,
            colors = ButtonDefaults.textButtonColorsPrimary(),
            onClick = onConfirm,
            modifier = Modifier.weight(1f)
        )
    }
}
