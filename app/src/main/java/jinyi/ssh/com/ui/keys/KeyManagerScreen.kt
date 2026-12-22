package jinyi.ssh.com.ui.keys

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.SshKeyProfile
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppDialog
import jinyi.ssh.com.ui.shell.AppDialogButton
import jinyi.ssh.com.ui.shell.AppDialogButtonRole
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import jinyi.ssh.com.ui.shell.pageScrollModifiers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val SectionMargin = PaddingValues(16.dp, 4.dp)

@Composable
fun KeyManagerScreen(container: AppContainer) {
    val keys by container.keyRepository.observeKeys()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val copyIcon = remember { MiuixIcons.Symbol.Copy.toImageVector() }
    val deleteIcon = remember { MiuixIcons.Symbol.Delete.toImageVector() }
    val hideIcon = remember { MiuixIcons.Symbol.Hide.toImageVector() }
    val showIcon = remember { MiuixIcons.Symbol.Show.toImageVector() }

    var showGenerate by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<SshKeyProfile?>(null) }

    var genName by remember { mutableStateOf("id_ed25519") }
    var genError by remember { mutableStateOf<String?>(null) }

    var importName by remember { mutableStateOf("imported_key") }
    var importPem by remember { mutableStateOf("") }
    var importPass by remember { mutableStateOf("") }
    var showImportPass by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<String?>(null) }

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(message) {
        if (message != null) {
            delay(3_000L)
            message = null
        }
    }

    AppScreenScaffold(
        title = "密钥",
        subtitle = if (keys.isEmpty()) "本地安全存储" else "${keys.size} 个密钥",
        applyBottomInset = false,
        dialogs = {
            AppDialog(
                show = showGenerate,
                title = "生成密钥",
                onDismissRequest = { if (!busy) showGenerate = false }
            ) {
                Column {
                    TextField(
                        value = genName,
                        onValueChange = {
                            genName = it
                            genError = null
                        },
                        label = "名称",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    genError?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = err,
                            color = MiuixTheme.colorScheme.error,
                            style = MiuixTheme.textStyles.body2
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    DialogButtons(
                        confirmText = if (busy) "生成中..." else "生成",
                        enabled = !busy,
                        onCancel = { showGenerate = false },
                        onConfirm = {
                            busy = true
                            genError = null
                            scope.launch {
                                runCatching {
                                    container.keyRepository.generateEd25519(genName.ifBlank { "id_ed25519" })
                                }.onSuccess {
                                    busy = false
                                    showGenerate = false
                                    message = "密钥已生成"
                                }.onFailure {
                                    busy = false
                                    genError = it.message ?: "生成失败"
                                }
                            }
                        }
                    )
                }
            }

            AppDialog(
                show = showImport,
                title = "导入私钥",
                onDismissRequest = { if (!busy) showImport = false }
            ) {
                Column {
                    TextField(
                        value = importName,
                        onValueChange = {
                            importName = it
                            importError = null
                        },
                        label = "名称",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = importPem,
                        onValueChange = {
                            importPem = it
                            importError = null
                        },
                        label = "粘贴私钥内容",
                        useLabelAsPlaceholder = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    TextField(
                        value = importPass,
                        onValueChange = {
                            importPass = it
                            importError = null
                        },
                        label = "口令（可选）",
                        useLabelAsPlaceholder = true,
                        singleLine = true,
                        visualTransformation = if (showImportPass) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showImportPass = !showImportPass }) {
                                Icon(
                                    imageVector = if (showImportPass) hideIcon else showIcon,
                                    contentDescription = "切换口令可见"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    importError?.let { err ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = err,
                            color = MiuixTheme.colorScheme.error,
                            style = MiuixTheme.textStyles.body2
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    DialogButtons(
                        confirmText = if (busy) "导入中..." else "导入",
                        enabled = !busy,
                        onCancel = { showImport = false },
                        onConfirm = {
                            if (importPem.isBlank()) {
                                importError = "请粘贴私钥内容"
                                return@DialogButtons
                            }
                            busy = true
                            importError = null
                            scope.launch {
                                runCatching {
                                    container.keyRepository.importKey(
                                        name = importName.ifBlank { "imported_key" },
                                        privateKeyPem = importPem,
                                        passphrase = importPass.ifBlank { null }
                                    )
                                }.onSuccess {
                                    busy = false
                                    showImport = false
                                    importPem = ""
                                    importPass = ""
                                    message = "密钥已导入"
                                }.onFailure {
                                    busy = false
                                    importError = it.message ?: "导入失败"
                                }
                            }
                        }
                    )
                }
            }

            val victim = pendingDelete
            AppDialog(
                show = victim != null,
                title = "删除密钥",
                summary = victim?.let { "删除「${it.name}」后，使用该密钥的主机将无法连接。" },
                onDismissRequest = { pendingDelete = null }
            ) {
                DialogButtons(
                    confirmText = "删除",
                    confirmRole = AppDialogButtonRole.Destructive,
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
                AnimatedVisibility(
                    visible = message != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    AppCard {
                        Text(
                            text = message.orEmpty(),
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }
                }
            }

            item { SmallTitle(text = "新增", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        BasicComponent(
                            title = "生成 Ed25519 密钥",
                            summary = "在本机生成，私钥经加密后仅保存在设备上",
                            onClick = {
                                genError = null
                                showGenerate = true
                            }
                        )
                        HorizontalDivider()
                        BasicComponent(
                            title = "导入私钥",
                            summary = "支持 OpenSSH / PEM 格式，可带口令",
                            onClick = {
                                importError = null
                                showImport = true
                            }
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
                                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                                        clipboard?.setPrimaryClip(
                                            ClipData.newPlainText("SSH Public Key", key.publicKey)
                                        )
                                        message = "已复制 ${key.name} 的公钥"
                                    }
                                ) {
                                    Icon(copyIcon, contentDescription = "复制公钥")
                                }
                                IconButton(onClick = { pendingDelete = key }) {
                                    Icon(deleteIcon, contentDescription = "删除")
                                }
                            }
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DialogButtons(
    confirmText: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    enabled: Boolean = true,
    confirmRole: AppDialogButtonRole = AppDialogButtonRole.Primary
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        AppDialogButton(
            text = "取消",
            enabled = enabled,
            onClick = onCancel,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(12.dp))
        AppDialogButton(
            text = confirmText,
            role = confirmRole,
            enabled = enabled,
            onClick = onConfirm,
            modifier = Modifier.weight(1f)
        )
    }
}
