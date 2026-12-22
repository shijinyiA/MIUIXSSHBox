package jinyi.ssh.com.ssh

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import jinyi.ssh.com.data.repo.HostRepository
import jinyi.ssh.com.data.repo.KeyRepository
import jinyi.ssh.com.data.secure.SecretStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.sftp.RemoteResourceInfo
import net.schmizz.sshj.sftp.SFTPClient
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean

data class TerminalSessionState(
    val hostId: Long? = null,
    val title: String = "终端",
    val connected: Boolean = false,
    val connecting: Boolean = false,
    val error: String? = null,
    val output: String = "",
    val cwd: String = "."
)

data class SftpEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val modifiedAt: Long = 0L,
    val permissions: String = ""
)

data class SftpTransfer(
    val label: String,
    val running: Boolean = false,
    val message: String? = null
)

class SshSessionManager(
    private val context: Context,
    private val hostRepository: HostRepository,
    private val keyRepository: KeyRepository,
    @Suppress("unused") private val secretStore: SecretStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleMutex = Mutex()
    private val _state = MutableStateFlow(TerminalSessionState())
    val state: StateFlow<TerminalSessionState> = _state.asStateFlow()

    @Volatile
    private var client: SSHClient? = null
    @Volatile
    private var shellSession: Session? = null
    @Volatile
    private var shell: Session.Shell? = null
    @Volatile
    private var stdin: OutputStream? = null
    private var readerJob: Job? = null
    private var connectJob: Job? = null
    private val running = AtomicBoolean(false)

    @Volatile
    private var sftp: SFTPClient? = null
    private val _sftpEntries = MutableStateFlow<List<SftpEntry>>(emptyList())
    val sftpEntries: StateFlow<List<SftpEntry>> = _sftpEntries.asStateFlow()
    private val _sftpPath = MutableStateFlow(".")
    val sftpPath: StateFlow<String> = _sftpPath.asStateFlow()
    private val _sftpError = MutableStateFlow<String?>(null)
    val sftpError: StateFlow<String?> = _sftpError.asStateFlow()
    private val _sftpTransfer = MutableStateFlow<SftpTransfer?>(null)
    val sftpTransfer: StateFlow<SftpTransfer?> = _sftpTransfer.asStateFlow()

    /** Connects only if not already connected or connecting to [hostId]. */
    fun connectIfNeeded(hostId: Long) {
        val current = _state.value
        if (current.hostId == hostId && (current.connected || current.connecting)) return
        connect(hostId)
    }

    fun connect(hostId: Long) {
        connectJob?.cancel()
        connectJob = scope.launch {
            lifecycleMutex.withLock {
                cleanupLocked()
                _state.value = TerminalSessionState(
                    hostId = hostId,
                    title = "连接中...",
                    connecting = true,
                    connected = false,
                    error = null,
                    output = "正在连接...\n"
                )
                try {
                    val profile = hostRepository.getHost(hostId, includeSecrets = true)
                        ?: error("主机不存在")
                    val ssh = openSshClient(profile, keyRepository)
                    if (!isActive) {
                        runCatching { ssh.disconnect() }
                        runCatching { ssh.close() }
                        return@withLock
                    }

                    val session = ssh.startSession()
                    session.allocateDefaultPTY()
                    val shellChannel = session.startShell()
                    client = ssh
                    shellSession = session
                    shell = shellChannel
                    stdin = shellChannel.outputStream
                    running.set(true)

                    hostRepository.touchConnected(hostId)
                    val displayTitle = profile.name.ifBlank { "${profile.username}@${profile.host}" }
                    runCatching {
                        ContextCompat.startForegroundService(
                            context,
                            Intent(context, SshSessionService::class.java).apply {
                                putExtra(SshSessionService.EXTRA_SESSION_TITLE, displayTitle)
                            }
                        )
                    }
                    _state.update {
                        it.copy(
                            title = displayTitle,
                            connecting = false,
                            connected = true,
                            error = null,
                            output = appendTerminal(
                                it.output,
                                "已连接 ${profile.username}@${profile.host}:${profile.port}\n"
                            )
                        )
                    }
                    startReader(shellChannel.inputStream)
                } catch (e: CancellationException) {
                    cleanupLocked()
                    throw e
                } catch (t: Throwable) {
                    cleanupLocked()
                    _state.update {
                        it.copy(
                            connecting = false,
                            connected = false,
                            error = t.message ?: "连接失败",
                            output = appendTerminal(it.output, "\n错误: ${t.message}\n")
                        )
                    }
                }
            }
        }
    }

    private fun startReader(input: InputStream) {
        readerJob?.cancel()
        readerJob = scope.launch {
            val reader = InputStreamReader(input, Charsets.UTF_8)
            val buffer = CharArray(4096)
            val pending = StringBuilder()
            var lastFlush = 0L
            var bannerPending = true

            fun flush() {
                if (pending.isEmpty()) return
                val chunk = pending.toString()
                pending.setLength(0)
                lastFlush = System.currentTimeMillis()
                _state.update {
                    var merged = appendTerminal(it.output, chunk)
                    if (bannerPending) {
                        trimLoginBanner(merged)?.let { trimmed ->
                            merged = trimmed
                            bannerPending = false
                        }
                    }
                    it.copy(output = merged)
                }
            }

            try {
                while (isActive && running.get()) {
                    val read = try {
                        reader.read(buffer)
                    } catch (_: Exception) {
                        -1
                    }
                    if (read < 0) break
                    if (read == 0) continue
                    pending.appendRange(buffer, 0, read)
                    if (!reader.ready() || System.currentTimeMillis() - lastFlush >= FLUSH_INTERVAL_MS) {
                        flush()
                    }
                }
            } finally {
                flush()
                if (running.get()) {
                    lifecycleMutex.withLock {
                        cleanupLocked()
                    }
                    _state.update {
                        it.copy(
                            connected = false,
                            connecting = false,
                            output = appendTerminal(it.output, "\n[连接已关闭]\n")
                        )
                    }
                }
            }
        }
    }

    fun write(text: String) {
        scope.launch {
            try {
                val stream = stdin ?: return@launch
                stream.write(text.toByteArray(Charsets.UTF_8))
                stream.flush()
            } catch (t: Throwable) {
                _state.update { it.copy(error = t.message) }
            }
        }
    }

    fun sendSpecial(bytes: ByteArray) {
        scope.launch {
            try {
                val stream = stdin ?: return@launch
                stream.write(bytes)
                stream.flush()
            } catch (_: Throwable) {
            }
        }
    }

    fun resizePty(cols: Int, rows: Int) {
        val safeCols = cols.coerceIn(20, 300)
        val safeRows = rows.coerceIn(8, 120)
        scope.launch {
            runCatching {
                shell?.changeWindowDimensions(safeCols, safeRows, 0, 0)
            }
        }
    }

    fun disconnect() {
        connectJob?.cancel()
        connectJob = null
        scope.launch {
            lifecycleMutex.withLock {
                cleanupLocked()
                _state.update {
                    it.copy(
                        connected = false,
                        connecting = false,
                        output = appendTerminal(it.output, "\n[已断开]\n")
                    )
                }
            }
        }
    }

    suspend fun openSftp() = withContext(Dispatchers.IO) {
        try {
            val ssh = client ?: error("请先建立 SSH 连接")
            runCatching { sftp?.close() }
            val newSftp = ssh.newSFTPClient()
            sftp = newSftp
            _sftpError.value = null
            val home = runCatching { newSftp.canonicalize(".") }.getOrDefault(".")
            listSftp(home)
        } catch (t: Throwable) {
            _sftpError.value = t.message
        }
    }

    suspend fun listSftp(path: String) = withContext(Dispatchers.IO) {
        try {
            val activeSftp = sftp ?: error("SFTP 未打开")
            val target = if (path.isBlank()) "." else path
            val entries = activeSftp.ls(target)
                .map { info: RemoteResourceInfo ->
                    SftpEntry(
                        name = info.name,
                        path = info.path,
                        isDirectory = info.isDirectory,
                        size = info.attributes.size,
                        modifiedAt = info.attributes.mtime * 1000L,
                        permissions = info.attributes.mode?.permissionsMask
                            ?.toString(8)
                            ?.padStart(3, '0')
                            .orEmpty()
                    )
                }
                .filter { it.name != "." && it.name != ".." }
                .sortedWith(compareByDescending<SftpEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
            _sftpPath.value = target
            _sftpEntries.value = entries
            _sftpError.value = null
            _state.update { it.copy(cwd = target) }
        } catch (t: Throwable) {
            _sftpError.value = t.message
        }
    }

    /** Pulls [entry] into public Downloads/SSHbox via MediaStore (fallback to app-external Downloads). */
    fun downloadEntry(entry: SftpEntry) {
        runTransfer("下载 ${entry.name}") {
            val activeSftp = sftp ?: error("SFTP 未打开")
            val safeName = sanitizeFilename(entry.name)
            val tempFile = File(context.cacheDir, "dl-$safeName")
            try {
                activeSftp.get(entry.path, tempFile.absolutePath)
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SSHbox")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val savedUri = runCatching {
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                        ?: error("无法创建下载文件")
                    resolver.openOutputStream(uri)?.use { out ->
                        tempFile.inputStream().use { input -> input.copyTo(out) }
                    } ?: error("无法写入下载文件")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    uri
                }.getOrNull()
                if (savedUri != null) {
                    "已保存到 下载/SSHbox/$safeName"
                } else {
                    val dir = File(
                        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                        "SSHbox"
                    ).apply { mkdirs() }
                    val target = File(dir, safeName)
                    tempFile.copyTo(target, overwrite = true)
                    "已保存到 ${target.absolutePath}"
                }
            } finally {
                tempFile.delete()
            }
        }
    }

    fun uploadUri(uri: Uri) {
        runTransfer("上传文件") {
            val activeSftp = sftp ?: error("SFTP 未打开")
            val name = sanitizeFilename(queryDisplayName(uri))
            val staged = File(context.cacheDir, "upload-$name")
            context.contentResolver.openInputStream(uri)?.use { input ->
                staged.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取所选文件")
            try {
                activeSftp.put(staged.absolutePath, joinRemote(_sftpPath.value, name))
            } finally {
                staged.delete()
            }
            listSftp(_sftpPath.value)
            "已上传 $name"
        }
    }

    fun createDirectory(name: String) {
        runTransfer("新建目录") {
            val activeSftp = sftp ?: error("SFTP 未打开")
            val safeName = sanitizeFilename(name)
            activeSftp.mkdir(joinRemote(_sftpPath.value, safeName))
            listSftp(_sftpPath.value)
            "已创建 $safeName"
        }
    }

    fun renameEntry(entry: SftpEntry, newName: String) {
        runTransfer("重命名") {
            val activeSftp = sftp ?: error("SFTP 未打开")
            val safeName = sanitizeFilename(newName)
            activeSftp.rename(entry.path, joinRemote(_sftpPath.value, safeName))
            listSftp(_sftpPath.value)
            "已重命名为 $safeName"
        }
    }

    fun deleteEntry(entry: SftpEntry) {
        runTransfer("删除 ${entry.name}") {
            val activeSftp = sftp ?: error("SFTP 未打开")
            if (entry.isDirectory) activeSftp.rmdir(entry.path) else activeSftp.rm(entry.path)
            listSftp(_sftpPath.value)
            "已删除 ${entry.name}"
        }
    }

    fun clearTransfer() {
        _sftpTransfer.value = null
    }

    private fun runTransfer(label: String, block: suspend () -> String) {
        if (_sftpTransfer.value?.running == true) return
        scope.launch {
            _sftpTransfer.value = SftpTransfer(label = label, running = true)
            val result = runCatching { block() }
            _sftpTransfer.value = SftpTransfer(
                label = label,
                running = false,
                message = result.getOrElse { "$label 失败：${it.message}" }
            )
        }
    }

    private fun queryDisplayName(uri: Uri): String {
        val fallback = uri.lastPathSegment?.substringAfterLast('/') ?: "upload.bin"
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull() ?: fallback
    }

    private fun joinRemote(directory: String, name: String): String = when {
        directory.isBlank() || directory == "." -> name
        directory.endsWith('/') -> "$directory$name"
        else -> "$directory/$name"
    }

    private fun cleanupLocked() {
        running.set(false)
        readerJob?.cancel()
        readerJob = null
        runCatching { sftp?.close() }
        sftp = null
        runCatching { shell?.close() }
        shell = null
        runCatching { shellSession?.close() }
        shellSession = null
        runCatching { client?.disconnect() }
        runCatching { client?.close() }
        client = null
        stdin = null
        _sftpEntries.value = emptyList()
        runCatching { context.stopService(Intent(context, SshSessionService::class.java)) }
    }

    fun clearOutput() {
        _state.update { it.copy(output = "") }
    }

    fun dispose() {
        connectJob?.cancel()
        cleanupLocked()
        scope.cancel()
    }

    companion object {
        private const val FLUSH_INTERVAL_MS = 60L

        // The whole scrollback lives in one Text node, and Compose lays all of it out on every
        // update, so the buffer has to stay small enough to measure within a frame.
        internal const val MAX_OUTPUT = 24_000

        /** Internal marker (form feed) standing in for ESC[2J / ESC c after sanitizing. */
        internal const val CLEAR_SCREEN = '\u000C'

        /**
         * Once the shell prints its first prompt, drop the MOTD / "Last login" banner above it so
         * the terminal opens with `root@host:~#` on the very first line. Returns null until then.
         */
        internal fun trimLoginBanner(output: String): String? {
            val lastLine = output.substringAfterLast('\n').trimEnd()
            val looksLikePrompt = lastLine.isNotEmpty() &&
                lastLine.length <= 200 &&
                (lastLine.endsWith("#") || lastLine.endsWith("$") || lastLine.endsWith(">") || lastLine.endsWith("%"))
            return if (looksLikePrompt) output.substringAfterLast('\n') else null
        }

        internal fun sanitizeFilename(raw: String): String {
            val cleaned = raw.substringAfterLast('/').substringAfterLast('\\').trim()
            return if (cleaned.isEmpty() || cleaned == "." || cleaned == "..") "upload.bin" else cleaned
        }

        internal fun parentRemotePath(path: String): String {
            val trimmed = path.trim().trimEnd('/')
            if (trimmed.isEmpty() || trimmed == ".") return "/"
            val slash = trimmed.lastIndexOf('/')
            return when {
                slash < 0 -> "."
                slash == 0 -> "/"
                else -> trimmed.substring(0, slash)
            }
        }

        fun appendTerminal(current: String, chunk: String): String {
            val sanitized = stripSimpleAnsi(chunk)
            val sb = StringBuilder(current.length + sanitized.length)
            sb.append(current)
            var i = 0
            while (i < sanitized.length) {
                val c = sanitized[i]
                when (c) {
                    '\r' -> {
                        if (i + 1 < sanitized.length && sanitized[i + 1] == '\n') {
                            sb.append('\n')
                            i++
                        } else {
                            // Rewind to the start of the current line for progress bar overwrites.
                            val lastNewline = sb.lastIndexOf("\n")
                            sb.setLength(if (lastNewline >= 0) lastNewline + 1 else 0)
                        }
                    }
                    '\b' -> {
                        val lastNewline = sb.lastIndexOf("\n")
                        if (sb.length > lastNewline + 1) {
                            sb.deleteCharAt(sb.length - 1)
                        }
                    }
                    CLEAR_SCREEN -> sb.setLength(0)
                    else -> sb.append(c)
                }
                i++
            }
            val merged = sb.toString()
            return if (merged.length > MAX_OUTPUT) {
                merged.takeLast(MAX_OUTPUT)
            } else merged
        }

        /** Strips CSI, OSC (BEL/ST), charset designation, and BEL control sequences. */
        fun stripSimpleAnsi(input: String): String {
            val out = StringBuilder(input.length)
            var i = 0
            while (i < input.length) {
                val c = input[i]
                if (c == '\u001B') {
                    i++
                    if (i >= input.length) break
                    when (input[i]) {
                        '[' -> {
                            // CSI sequence: ESC [ ... [@-~]
                            i++
                            val paramStart = i
                            var final = ' '
                            while (i < input.length) {
                                val ch = input[i]
                                i++
                                if (ch in '@'..'~') {
                                    final = ch
                                    break
                                }
                            }
                            // `clear` / Ctrl+L emit ESC[2J (and often ESC[3J); keep that as a
                            // clear-screen marker so the prompt jumps back to the top.
                            if (final == 'J') {
                                val params = input.substring(paramStart, (i - 1).coerceAtLeast(paramStart))
                                if (params == "2" || params == "3") out.append(CLEAR_SCREEN)
                            }
                        }
                        'c' -> {
                            // RIS (full reset) also clears the screen.
                            out.append(CLEAR_SCREEN)
                            i++
                        }
                        ']' -> {
                            // OSC sequence: ESC ] ... (BEL or ST = ESC \)
                            i++
                            while (i < input.length) {
                                val ch = input[i]
                                if (ch == '\u0007') {
                                    i++
                                    break
                                }
                                if (ch == '\u001B' && i + 1 < input.length && input[i + 1] == '\\') {
                                    i += 2
                                    break
                                }
                                i++
                            }
                        }
                        '(', ')', '*', '+' -> {
                            // Charset designation: skip introducer + final byte
                            i = (i + 2).coerceAtMost(input.length)
                        }
                        else -> {
                            // Other 2-byte escape sequences
                            i++
                        }
                    }
                    continue
                }
                if (c == '\u0007') {
                    i++
                    continue
                }
                out.append(c)
                i++
            }
            return out.toString()
        }
    }
}
