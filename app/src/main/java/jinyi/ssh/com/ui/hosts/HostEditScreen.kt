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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.AuthType
import jinyi.ssh.com.data.model.HostProfile
import jinyi.ssh.com.ui.component.animation.FoldUnder
import jinyi.ssh.com.ui.shell.AppBarIconButton
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppDropdownPreference
import jinyi.ssh.com.ui.shell.AppScreenScaffold
import jinyi.ssh.com.ui.shell.pageScrollModifiers
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Computer
import top.yukonga.miuix.kmp.icon.symbol.Hide
import top.yukonga.miuix.kmp.icon.symbol.Key
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Show
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val SectionMargin = PaddingValues(16.dp, 4.dp)
private val AUTH_OPTIONS = listOf("密码认证", "私钥认证")

@Composable
fun HostEditScreen(
    container: AppContainer,
    hostId: Long?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("22") }
    var username by remember { mutableStateOf("root") }
    var password by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var authIndex by remember { mutableIntStateOf(0) }
    var selectedKeyId by remember { mutableStateOf<Long?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(hostId == null) }

    val keys by container.keyRepository.observeKeys()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

    val backIcon = remember { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
    val okIcon = remember { MiuixIcons.Symbol.Ok.toImageVector() }
    val computerIcon = remember { MiuixIcons.Symbol.Computer.toImageVector() }
    val keyIcon = remember { MiuixIcons.Symbol.Key.toImageVector() }
    val hideIcon = remember { MiuixIcons.Symbol.Hide.toImageVector() }
    val showIcon = remember { MiuixIcons.Symbol.Show.toImageVector() }

    LaunchedEffect(hostId) {
        if (hostId != null) {
            val existing = container.hostRepository.getHost(hostId, includeSecrets = true)
            if (existing != null) {
                name = existing.name
                host = existing.host
                port = existing.port.toString()
                username = existing.username
                password = existing.password.orEmpty()
                note = existing.note
                authIndex = if (existing.authType == AuthType.PRIVATE_KEY) 1 else 0
                selectedKeyId = existing.keyId
            }
            settled = true
        }
    }

    // Automatically select the first key when switching to private-key auth so the dropdown
    // never displays a key while leaving selectedKeyId null.
    LaunchedEffect(authIndex, keys) {
        if (authIndex == 1 && selectedKeyId == null && keys.isNotEmpty()) {
            selectedKeyId = keys.first().id
        }
    }

    fun submitSave() {
        if (saving) return
        val trimmedHost = host.trim()
        val trimmedUser = username.trim()
        val trimmedName = name.trim()
        val trimmedNote = note.trim()
        val parsedPort = port.toIntOrNull()
        when {
            trimmedHost.isBlank() || trimmedUser.isBlank() -> error = "请填写主机地址与用户名"
            parsedPort == null || parsedPort !in 1..65535 -> error = "端口需在 1 ~ 65535 之间"
            authIndex == 1 && selectedKeyId == null -> error = "请先选择私钥"
            else -> {
                error = null
                saving = true
                scope.launch {
                    try {
                        container.hostRepository.save(
                            HostProfile(
                                id = hostId ?: 0L,
                                name = trimmedName.ifBlank { trimmedHost },
                                host = trimmedHost,
                                port = parsedPort,
                                username = trimmedUser,
                                authType = if (authIndex == 0) {
                                    AuthType.PASSWORD
                                } else {
                                    AuthType.PRIVATE_KEY
                                },
                                password = password.ifBlank { null },
                                keyId = selectedKeyId,
                                note = trimmedNote
                            )
                        )
                        onSaved()
                    } catch (t: Throwable) {
                        error = t.message ?: "保存失败"
                        saving = false
                    }
                }
            }
        }
    }

    AppScreenScaffold(
        title = if (hostId == null) "添加主机" else "编辑主机",
        navigationIcon = {
            AppBarIconButton(onClick = onBack) {
                Icon(backIcon, contentDescription = "返回")
            }
        },
        actions = {
            AppBarIconButton(onClick = { submitSave() }) {
                Icon(okIcon, contentDescription = "保存")
            }
        }
    ) { padding, scrollBehavior ->
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .imePadding()
                .pageScrollModifiers(showTopAppBar = true, topAppBarScrollBehavior = scrollBehavior)
                .padding(horizontal = 12.dp),
            contentPadding = padding,
            overscrollEffect = null,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ConnectionPreviewCard(
                    name = name,
                    host = host,
                    port = port,
                    username = username,
                    isKeyAuth = authIndex == 1,
                    computerIcon = computerIcon
                )
            }

            item { SmallTitle(text = "服务器地址", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        FieldLabel(label = "显示名称", hint = "选填，留空同主机地址")
                        TextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "例如：香港轻量云 / 家庭 NAS",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                FieldLabel(label = "主机地址", required = true)
                                TextField(
                                    value = host,
                                    onValueChange = {
                                        host = it
                                        error = null
                                    },
                                    label = "IP 或域名",
                                    useLabelAsPlaceholder = true,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Uri,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Column(modifier = Modifier.width(100.dp)) {
                                FieldLabel(label = "端口", required = true)
                                TextField(
                                    value = port,
                                    onValueChange = {
                                        port = it.filter { ch -> ch.isDigit() }.take(5)
                                        error = null
                                    },
                                    label = "22",
                                    useLabelAsPlaceholder = true,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Next
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }

            item { SmallTitle(text = "登录凭据", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        Column(modifier = Modifier.padding(16.dp)) {
                            FieldLabel(label = "用户名", required = true)
                            TextField(
                                value = username,
                                onValueChange = {
                                    username = it
                                    error = null
                                },
                                label = "root",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Ascii,
                                    imeAction = ImeAction.Next
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(14.dp))
                            FieldLabel(label = "认证方式")
                            TabRowWithContour(
                                tabs = AUTH_OPTIONS,
                                selectedTabIndex = authIndex,
                                onTabSelected = { idx ->
                                    authIndex = idx
                                    error = null
                                    if (idx == 1 && selectedKeyId == null) {
                                        selectedKeyId = keys.firstOrNull()?.id
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        HorizontalDivider()
                        FoldUnder(visible = authIndex == 0, settled = settled) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                FieldLabel(label = "登录密码", hint = "可留空")
                                TextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = "输入 SSH 登录密码",
                                    useLabelAsPlaceholder = true,
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    visualTransformation = if (showPassword) {
                                        VisualTransformation.None
                                    } else {
                                        PasswordVisualTransformation()
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) hideIcon else showIcon,
                                                contentDescription = "切换密码可见"
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        FoldUnder(visible = authIndex == 1, settled = settled) {
                            if (keys.isEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = keyIcon,
                                        contentDescription = null,
                                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "暂无可用私钥，请先前往「密钥」页生成或导入",
                                        style = MiuixTheme.textStyles.body2,
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary
                                    )
                                }
                            } else {
                                val keyNames = keys.map { it.name }
                                val selectedIndex = keys.indexOfFirst { it.id == selectedKeyId }.coerceAtLeast(0)
                                AppDropdownPreference(
                                    title = "选择私钥",
                                    items = keyNames,
                                    selectedIndex = selectedIndex,
                                    summary = keys.getOrNull(selectedIndex)?.fingerprint?.takeIf { it.isNotBlank() },
                                    onSelectedIndexChange = { idx ->
                                        selectedKeyId = keys.getOrNull(idx)?.id
                                        error = null
                                    }
                                )
                            }
                        }
                    }
                }
            }

            item { SmallTitle(text = "备注信息", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        FieldLabel(label = "备注", hint = "选填")
                        TextField(
                            value = note,
                            onValueChange = { note = it },
                            label = "用途、机房位置、到期时间...",
                            useLabelAsPlaceholder = true,
                            singleLine = false,
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            error?.let { message ->
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = message,
                            style = MiuixTheme.textStyles.body2,
                            color = MiuixTheme.colorScheme.error
                        )
                    }
                }
            }

            item {
                Row(modifier = Modifier.padding(vertical = 8.dp)) {
                    TextButton(
                        text = "取消",
                        onClick = onBack,
                        enabled = !saving,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    TextButton(
                        text = if (saving) "保存中..." else "保存配置",
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        enabled = !saving,
                        onClick = { submitSave() },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ConnectionPreviewCard(
    name: String,
    host: String,
    port: String,
    username: String,
    isKeyAuth: Boolean,
    computerIcon: androidx.compose.ui.graphics.vector.ImageVector
) {
    val trimmedHost = host.trim()
    val trimmedUser = username.trim()
    val displayTitle = name.trim().ifBlank { trimmedHost.ifBlank { "未命名主机" } }
    val targetHost = trimmedHost.ifBlank { "host" }
    val targetUser = trimmedUser.ifBlank { "root" }
    val portSuffix = if (port.isNotBlank() && port != "22") " -p $port" else ""
    val sshCommand = "ssh $targetUser@$targetHost$portSuffix"

    AppCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                        RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = computerIcon,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayTitle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = sshCommand,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .background(
                        MiuixTheme.colorScheme.primary.copy(alpha = 0.12f),
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isKeyAuth) "密钥" else "密码",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun FieldLabel(
    label: String,
    required: Boolean = false,
    hint: String? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onSurface
        )
        if (required) {
            Text(
                text = " *",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.error
            )
        }
        if (hint != null) {
            Spacer(Modifier.weight(1f))
            Text(
                text = hint,
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary
            )
        }
    }
}
