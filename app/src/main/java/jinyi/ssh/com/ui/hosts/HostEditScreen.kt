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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.data.model.AuthType
import jinyi.ssh.com.data.model.HostProfile
import jinyi.ssh.com.ui.shell.AppCard
import jinyi.ssh.com.ui.shell.AppScreenScaffold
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
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward
import top.yukonga.miuix.kmp.icon.extended.Hide
import top.yukonga.miuix.kmp.icon.extended.Show
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val SectionMargin = PaddingValues(16.dp, 4.dp)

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
    val keys by container.keyRepository.observeKeys()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()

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
        }
    }

    AppScreenScaffold(
        title = if (hostId == null) "添加主机" else "编辑主机",
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(MiuixIcons.ChevronBackward, contentDescription = "返回")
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
            item { SmallTitle(text = "连接信息", insideMargin = SectionMargin) }
            item {
                AppCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        TextField(
                            value = name,
                            onValueChange = { name = it },
                            label = "显示名称",
                            useLabelAsPlaceholder = true,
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
                        ArrowPreference(
                            title = "认证方式",
                            summary = if (authIndex == 0) "密码" else "私钥",
                            onClick = { authIndex = if (authIndex == 0) 1 else 0 }
                        )
                        HorizontalDivider()
                        if (authIndex == 0) {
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
                                                imageVector = if (showPassword) MiuixIcons.Hide else MiuixIcons.Show,
                                                contentDescription = "切换密码可见"
                                            )
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            val selected = keys.firstOrNull { it.id == selectedKeyId }
                            ArrowPreference(
                                title = "选择密钥",
                                summary = selected?.name
                                    ?: if (keys.isEmpty()) "请先在密钥页生成或导入" else "点击切换",
                                onClick = {
                                    if (keys.isNotEmpty()) {
                                        val index = keys.indexOfFirst { it.id == selectedKeyId }
                                        selectedKeyId = keys[(index + 1).coerceAtLeast(0) % keys.size].id
                                    }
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
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    TextButton(
                        text = "保存",
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        onClick = {
                            when {
                                host.isBlank() || username.isBlank() -> error = "请填写主机与用户名"
                                authIndex == 1 && selectedKeyId == null -> error = "请选择私钥"
                                else -> {
                                    error = null
                                    scope.launch {
                                        container.hostRepository.save(
                                            HostProfile(
                                                id = hostId ?: 0L,
                                                name = name.ifBlank { host },
                                                host = host,
                                                port = port.toIntOrNull() ?: 22,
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
