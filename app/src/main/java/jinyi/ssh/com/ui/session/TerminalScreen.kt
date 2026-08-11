package jinyi.ssh.com.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.ui.shell.BackdropSource
import jinyi.ssh.com.ui.shell.BlurredBar
import jinyi.ssh.com.ui.shell.LocalAppSkin
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward
import top.yukonga.miuix.kmp.icon.extended.Folder
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val TERMINAL_FOREGROUND = Color(0xFFE8F0FF)

private val TerminalTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = 13.sp,
    color = TERMINAL_FOREGROUND,
    lineHeight = 18.sp
)

/** Past this many characters the prompt is given its own line so the caret keeps usable width. */
private const val INLINE_PROMPT_LIMIT = 48

@Composable
fun TerminalScreen(
    container: AppContainer,
    hostId: Long,
    onBack: () -> Unit,
    onOpenSftp: () -> Unit
) {
    val session = container.sessionManager
    val state by session.state.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    val outputScroll = rememberScrollState()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    fun focusInput() {
        runCatching { focusRequester.requestFocus() }
        keyboard?.show()
    }

    fun send() {
        val line = input
        input = ""
        session.write(line + "\n")
    }

    /** Hands the locally buffered text to the shell so it can act on it (tab completion). */
    fun flushPending() {
        if (input.isNotEmpty()) {
            session.write(input)
            input = ""
        }
    }

    LaunchedEffect(hostId) { session.connect(hostId) }

    // With the address hidden the session title falls back to the note instead of user@host.
    val hideAddress = LocalAppSkin.current.hideHostAddress
    var hiddenTitle by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hostId, hideAddress) {
        hiddenTitle = if (hideAddress) {
            container.hostRepository.getHost(hostId, includeSecrets = false)
                ?.let { it.name.ifBlank { it.note.ifBlank { "终端" } } }
        } else {
            null
        }
    }

    // Animating would restart on every incoming chunk and never settle on a chatty session.
    LaunchedEffect(state.output) {
        outputScroll.scrollTo(outputScroll.maxValue)
    }

    LaunchedEffect(state.connected) {
        if (state.connected) focusInput()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        popupHost = {},
        topBar = {
            SmallTopAppBar(
                title = hiddenTitle ?: state.title,
                color = Color.Transparent,
                navigationIcon = {
                    IconButton(
                        onClick = {
                            session.disconnect()
                            onBack()
                        }
                    ) {
                        Icon(MiuixIcons.ChevronBackward, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { focusInput() }) {
                        Icon(Icons.Outlined.Keyboard, contentDescription = "显示键盘")
                    }
                    IconButton(onClick = onOpenSftp) {
                        Icon(MiuixIcons.Folder, contentDescription = "文件管理")
                    }
                }
            )
        },
        bottomBar = {
            // The Scaffold already reserves the navigation bar, so only the part of the IME that
            // rises above it needs compensating.
            BlurredBar(
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.ime.exclude(WindowInsets.navigationBars)
                )
            ) {
                SpecialKeyRow(
                    onSpecial = { session.sendSpecial(it) },
                    onTab = {
                        flushPending()
                        session.sendSpecial(byteArrayOf(0x09))
                    },
                    onInterrupt = {
                        input = ""
                        session.sendSpecial(byteArrayOf(0x03))
                    },
                    onClear = { session.clearOutput() }
                )
            }
        }
    ) { padding ->
        BackdropSource(wallpaperPath = LocalAppSkin.current.wallpaperPath) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .verticalScroll(outputScroll)
                    .padding(12.dp)
            ) {
                val output = state.output.ifBlank {
                    if (state.connecting) "连接中..." else "等待输出..."
                }
                // The shell's prompt is the trailing line with no newline after it; the caret is
                // placed right behind it so typing reads as happening in the terminal itself.
                val lastBreak = output.lastIndexOf('\n')
                val scrollback = if (lastBreak >= 0) output.substring(0, lastBreak) else ""
                val prompt = if (lastBreak >= 0) output.substring(lastBreak + 1) else output

                SelectionContainer {
                    Column {
                        if (scrollback.isNotEmpty()) {
                            Text(text = scrollback, style = TerminalTextStyle)
                        }
                        val inlinePrompt = prompt.length <= INLINE_PROMPT_LIMIT
                        if (!inlinePrompt) {
                            Text(text = prompt, style = TerminalTextStyle)
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            if (inlinePrompt) {
                                Text(text = prompt, style = TerminalTextStyle)
                            }
                            DisableSelection {
                                CommandField(
                                    value = input,
                                    onValueChange = { input = it },
                                    onSubmit = { send() },
                                    focusRequester = focusRequester,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                state.error?.let { error ->
                    Spacer(Modifier.height(8.dp))
                    Text(text = error, color = Color(0xFFFF8A80))
                }
            }
        }
    }
}

/** Caret line inside the terminal. Styled to be indistinguishable from the surrounding output. */
@Composable
private fun CommandField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        cursorBrush = SolidColor(TERMINAL_FOREGROUND),
        textStyle = TerminalTextStyle,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.None,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Go
        ),
        keyboardActions = KeyboardActions(onGo = { onSubmit() }),
        modifier = modifier
            .focusRequester(focusRequester)
            // A hardware or IME newline key never reaches keyboardActions on a multi-line field.
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Enter || event.key == Key.NumPadEnter)
                ) {
                    onSubmit()
                    true
                } else {
                    false
                }
            }
    )
}

@Composable
private fun SpecialKeyRow(
    onSpecial: (ByteArray) -> Unit,
    onTab: () -> Unit,
    onInterrupt: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TextButton(text = "Ctrl+C", onClick = onInterrupt)
        TextButton(text = "Ctrl+D", onClick = { onSpecial(byteArrayOf(0x04)) })
        TextButton(text = "Ctrl+Z", onClick = { onSpecial(byteArrayOf(0x1A)) })
        TextButton(text = "Tab", onClick = onTab)
        TextButton(text = "Esc", onClick = { onSpecial(byteArrayOf(0x1B)) })
        TextButton(text = "↑", onClick = { onSpecial(arrowKey('A')) })
        TextButton(text = "↓", onClick = { onSpecial(arrowKey('B')) })
        TextButton(text = "→", onClick = { onSpecial(arrowKey('C')) })
        TextButton(text = "←", onClick = { onSpecial(arrowKey('D')) })
        TextButton(text = "清屏", onClick = onClear)
    }
}

private fun arrowKey(code: Char): ByteArray =
    byteArrayOf(0x1B, '['.code.toByte(), code.code.toByte())
