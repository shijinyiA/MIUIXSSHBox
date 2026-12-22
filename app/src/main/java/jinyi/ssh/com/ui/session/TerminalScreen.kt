package jinyi.ssh.com.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jinyi.ssh.com.data.AppContainer
import jinyi.ssh.com.theme.LocalOs4Ui
import jinyi.ssh.com.theme.isInDarkTheme
import jinyi.ssh.com.ui.shell.AppBackground
import jinyi.ssh.com.ui.shell.AppBarIconButton
import jinyi.ssh.com.ui.shell.GlassSurface
import jinyi.ssh.com.ui.shell.LocalAppSkin
import jinyi.ssh.com.ui.shell.ProgressiveBlurredTopBar
import jinyi.ssh.com.ui.shell.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.Keyboard
import top.yukonga.miuix.kmp.icon.symbol.Power
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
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
    val skin = LocalAppSkin.current
    val backdrop = rememberBlurBackdrop()
    val useOs4 = LocalOs4Ui.current
    val isDark = isInDarkTheme()
    val density = LocalDensity.current

    var input by remember { mutableStateOf("") }
    val outputScroll = rememberScrollState()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var forceScrollBottom by remember { mutableStateOf(true) }
    var lastPty by remember { mutableStateOf(0 to 0) }
    var showKeys by rememberSaveable { mutableStateOf(true) }

    val backIcon = remember { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
    val powerIcon = remember { MiuixIcons.Symbol.Power.toImageVector() }
    val refreshIcon = remember { MiuixIcons.Symbol.Refresh.toImageVector() }
    val keyboardIcon = remember { MiuixIcons.Symbol.Keyboard.toImageVector() }
    val folderIcon = remember { MiuixIcons.Symbol.Folder.toImageVector() }

    fun focusInput() {
        try {
            focusRequester.requestFocus()
        } catch (_: Throwable) {
        }
        keyboard?.show()
    }

    fun send() {
        val line = input
        input = ""
        forceScrollBottom = true
        session.write(line + "\n")
    }

    fun flushPending() {
        if (input.isNotEmpty()) {
            session.write(input)
            input = ""
        }
    }

    // Preserve active session when navigating to SFTP and back.
    LaunchedEffect(hostId) { session.connectIfNeeded(hostId) }

    val hideAddress = skin.hideHostAddress
    var hiddenTitle by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hostId, hideAddress) {
        hiddenTitle = if (hideAddress) {
            container.hostRepository.getHost(hostId, includeSecrets = false)
                ?.let { it.name.ifBlank { it.note.ifBlank { "终端" } } }
        } else {
            null
        }
    }

    // Smart auto-scroll: follow output only if user was already near bottom or just submitted.
    LaunchedEffect(state.output) {
        val nearBottom = (outputScroll.maxValue - outputScroll.value) < 120
        if (nearBottom || forceScrollBottom) {
            outputScroll.scrollTo(outputScroll.maxValue)
            forceScrollBottom = false
        }
    }

    LaunchedEffect(state.connected) {
        if (state.connected) focusInput()
    }

    // When the keyboard opens the viewport shrinks; stay pinned to the prompt if we were at the end.
    var wasAtEnd by remember { mutableStateOf(true) }
    LaunchedEffect(outputScroll.value, outputScroll.maxValue) {
        if (wasAtEnd && outputScroll.value < outputScroll.maxValue && !outputScroll.isScrollInProgress) {
            outputScroll.scrollTo(outputScroll.maxValue)
        }
        wasAtEnd = outputScroll.maxValue - outputScroll.value < 24
    }

    val topTitle = hiddenTitle ?: state.title
    val barActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
        AppBarIconButton(
            onClick = {
                if (state.connected || state.connecting) {
                    session.disconnect()
                } else {
                    session.connect(hostId)
                }
            }
        ) {
            Icon(
                imageVector = if (state.connected || state.connecting) powerIcon else refreshIcon,
                contentDescription = if (state.connected || state.connecting) "断开连接" else "重新连接"
            )
        }
        AppBarIconButton(onClick = { showKeys = true; focusInput() }) {
            Icon(keyboardIcon, contentDescription = "显示键盘")
        }
        AppBarIconButton(onClick = onOpenSftp) {
            Icon(folderIcon, contentDescription = "文件管理")
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        popupHost = {},
        topBar = {
            if (useOs4) {
                GlassTopAppBar(
                    title = topTitle,
                    expandable = false,
                    backdrop = backdrop,
                    progressiveBlur = true,
                    style = GlassDefaults.style(isDark),
                    stroke = GlassEdgeStrokes.forTheme(
                        isDark = isDark,
                        light = GlassEdgeStrokes.MiddleLight,
                        dark = GlassEdgeStrokes.MiddleDark
                    ),
                    navigationIcon = {
                        AppBarIconButton(onClick = onBack) {
                            Icon(backIcon, contentDescription = "返回")
                        }
                    },
                    actions = barActions
                )
            } else {
                ProgressiveBlurredTopBar(
                    backdrop = backdrop,
                    blurEnabled = skin.glassEnabled,
                    blurRadius = skin.blurRadius
                ) {
                    SmallTopAppBar(
                        title = topTitle,
                        color = Color.Transparent,
                        navigationIcon = {
                            AppBarIconButton(onClick = onBack) {
                                Icon(backIcon, contentDescription = "返回")
                            }
                        },
                        actions = barActions
                    )
                }
            }
        },
        bottomBar = {
            if (showKeys) {
                Box(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    GlassSurface(
                        backdrop = backdrop,
                        enabled = skin.glassEnabled || useOs4,
                        blurRadius = skin.blurRadius,
                        glassAlpha = skin.glassAlpha,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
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
                            onClear = {
                                input = ""
                                session.clearOutput()
                                session.sendSpecial(byteArrayOf(0x0C))
                                forceScrollBottom = true
                            },
                            onCollapse = { showKeys = false }
                        )
                    }
                }
            } else {
                Spacer(Modifier.windowInsetsPadding(WindowInsets.ime.exclude(WindowInsets.navigationBars)))
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (backdrop != null && (skin.glassEnabled || useOs4)) Modifier.layerBackdrop(backdrop) else Modifier)
        ) {
            AppBackground(wallpaperPath = skin.wallpaperPath, hasWallpaper = skin.hasWallpaper)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .background(Color.Black.copy(alpha = 0.50f), RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { focusInput() }
                    )
                    .onSizeChanged { size ->
                        val innerW = (size.width - with(density) { 24.dp.toPx() }).coerceAtLeast(0f)
                        val innerH = (size.height - with(density) { 24.dp.toPx() }).coerceAtLeast(0f)
                        val charWidthPx = with(density) { 7.8.sp.toPx() }.coerceAtLeast(1f)
                        val lineHeightPx = with(density) { 18.sp.toPx() }.coerceAtLeast(1f)
                        val cols = (innerW / charWidthPx).toInt().coerceIn(20, 300)
                        val rows = (innerH / lineHeightPx).toInt().coerceIn(8, 120)
                        if (cols to rows != lastPty) {
                            lastPty = cols to rows
                            if (state.connected) session.resizePty(cols, rows)
                        }
                    }
                    .verticalScroll(outputScroll)
                    .padding(12.dp)
            ) {
                val output = state.output.ifBlank {
                    if (state.connecting) "连接中..." else "等待输出..."
                }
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
    onClear: () -> Unit,
    onCollapse: () -> Unit
) {
    val collapseIcon = remember { MiuixIcons.Symbol.ChevronBackward.toImageVector() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        KeyChip(onClick = onCollapse) {
            Icon(
                imageVector = collapseIcon,
                contentDescription = "收起快捷键",
                tint = MiuixTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp).rotate(-90f)
            )
        }
        KeyChip("Esc") { onSpecial(byteArrayOf(0x1B)) }
        KeyChip("Tab", onTab)
        KeyChip("^C", onInterrupt)
        KeyChip("^D") { onSpecial(byteArrayOf(0x04)) }
        KeyChip("^Z") { onSpecial(byteArrayOf(0x1A)) }
        KeyChip("↑") { onSpecial(arrowKey('A')) }
        KeyChip("↓") { onSpecial(arrowKey('B')) }
        KeyChip("←") { onSpecial(arrowKey('D')) }
        KeyChip("→") { onSpecial(arrowKey('C')) }
        KeyChip("清屏", onClear)
    }
}

@Composable
private fun KeyChip(label: String, onClick: () -> Unit) {
    KeyChip(onClick = onClick) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            color = MiuixTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun KeyChip(onClick: () -> Unit, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(9.dp)
    Box(
        modifier = Modifier
            .height(30.dp)
            .widthIn(min = 38.dp)
            .clip(shape)
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

private fun arrowKey(code: Char): ByteArray =
    byteArrayOf(0x1B, '['.code.toByte(), code.code.toByte())
