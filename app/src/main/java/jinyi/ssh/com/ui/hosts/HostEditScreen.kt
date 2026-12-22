package jinyi.ssh.com.ui.hosts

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Hide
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

    AppScreenScaffold(
        title = if (hostId == null) "添加主机" else "编辑主机",
        navigationIcon = {
            AppBarIconButton(onClick = onBack) {
                Icon(backIcon, contentDescription = "返回")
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
            item { SmallTitle(text = "连接信息", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        TextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "显示名称",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        TextField(
                            value = host,
                            onValueChange = { host = it },
                            label = "主机地址",
                            useLabelAsPlaceholder = true,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(12.dp))
                        Row {
                            TextField(
                                value = port,
                                onValueChange = { port = it.filter { ch -> ch.isDigit() }.take(5) },
                                label = "端口",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.width(120.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            TextField(
                                value = username,
                                onValueChange = { username = it },
                                label = "用户名",
                                useLabelAsPlaceholder = true,
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item { SmallTitle(text = "身份认证", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column {
                        AppDropdownPreference(
                            title = "认证方式",
                            items = AUTH_OPTIONS,
                            selectedIndex = authIndex,
                            onSelectedIndexChange = { authIndex = it }
                        )
                        HorizontalDivider()
                        FoldUnder(visible = authIndex == 0, settled = settled) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                TextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    label = "密码",
                                    useLabelAsPlaceholder = true,
                                    singleLine = true,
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
                            val keyNames = keys.map { it.name }
                            val selectedIndex = keys.indexOfFirst { it.id == selectedKeyId }.coerceAtLeast(0)
                            AppDropdownPreference(
                                title = "选择密钥",
                                items = if (keyNames.isEmpty()) listOf("暂无可用密钥") else keyNames,
                                selectedIndex = selectedIndex,
                                enabled = keys.isNotEmpty(),
                                summary = if (keys.isEmpty()) "请先在密钥页生成或导入" else null,
                                onSelectedIndexChange = { idx ->
                                    selectedKeyId = keys.getOrNull(idx)?.id
                                }
                            )
                        }
                    }
                }
            }

            item { SmallTitle(text = "备注", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        TextField(
                            value = note,
                            onValueChange = { note = it },
                            label = "用途、机房、到期时间...",
                            useLabelAsPlaceholder = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            error?.let { message ->
                item {
                    Text(
                        text = message,
                        color = MiuixTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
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
                        text = if (saving) "保存中..." else "保存",
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        enabled = !saving,
                        onClick = {
                            val parsedPort = port.toIntOrNull()
                            when {
                                host.isBlank() || username.isBlank() -> error = "请填写主机与用户名"
                                parsedPort == null || parsedPort !in 1..65535 -> error = "端口需在 1 ~ 65535 之间"
                                authIndex == 1 && selectedKeyId == null -> error = "请选择私钥"
                                else -> {
                                    error = null
                                    saving = true
                                    scope.launch {
                                        try {
                                            container.hostRepository.save(
                                                HostProfile(
                                                    id = hostId ?: 0L,
                                                    name = name.ifBlank { host },
                                                    host = host,
                                                    port = parsedPort,
                                                    username = username,
                                                    authType = if (authIndex == 0) {
                                                        AuthType.PASSWORD
                                                    } else {
                                                        AuthType.PRIVATE_KEY
                                                    },
                                                    password = password.ifBlank { null },
                                                    keyId = selectedKeyId,
                                                    note = note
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
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
