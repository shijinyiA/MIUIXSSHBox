package jinyi.ssh.com.ssh

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import jinyi.ssh.com.data.repo.HostRepository
import jinyi.ssh.com.data.repo.KeyRepository
import jinyi.ssh.com.data.secure.SecretStore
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
import kotlinx.coroutines.withContext
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.connection.channel.direct.Session
import net.schmizz.sshj.sftp.RemoteResourceInfo
import net.schmizz.sshj.sftp.SFTPClient
import java.io.File
import java.io.InputStream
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
    private val _state = MutableStateFlow(TerminalSessionState())
    val state: StateFlow<TerminalSessionState> = _state.asStateFlow()

    private var client: SSHClient? = null
    private var shellSession: Session? = null
    private var shell: Session.Shell? = null
    private var stdin: OutputStream? = null
    private var readerJob: Job? = null
    private val running = AtomicBoolean(false)

    private var sftp: SFTPClient? = null
    private val _sftpEntries = MutableStateFlow<List<SftpEntry>>(emptyList())
    val sftpEntries: StateFlow<List<SftpEntry>> = _sftpEntries.asStateFlow()
    private val _sftpPath = MutableStateFlow(".")
    val sftpPath: StateFlow<String> = _sftpPath.asStateFlow()
    private val _sftpError = MutableStateFlow<String?>(null)
    val sftpError: StateFlow<String?> = _sftpError.asStateFlow()
    private val _sftpTransfer = MutableStateFlow<SftpTransfer?>(null)
    val sftpTransfer: StateFlow<SftpTransfer?> = _sftpTransfer.asStateFlow()

    fun connect(hostId: Long) {
        if (running.get()) disconnect()
        scope.launch {
            _state.update {
                it.copy(
                    hostId = hostId,
                    connecting = true,
                    connected = false,
                    error = null,
                    output = "正在连接...\n"
                )
            }
            try {
                val profile = hostRepository.getHost(hostId, includeSecrets = true)
                    ?: error("主机不存在")
                val ssh = openSshClient(profile, keyRepository)

                val session = ssh.startSession()
                session.allocateDefaultPTY()
                val shellChannel = session.startShell()
                client = ssh
                shellSession = session
                shell = shellChannel
                stdin = shellChannel.outputStream
                running.set(true)

                hostRepository.touchConnected(hostId)
                runCatching {
                    ContextCompat.startForegroundService(
                        context,
                        Intent(context, SshSessionService::class.java)
                    )
                }
                _state.update {
                    it.copy(
                        title = profile.name.ifBlank { "${profile.username}@${profile.host}" },
                        connecting = false,
                        connected = true,
                        error = null,
                        output = it.output + "已连接 ${profile.username}@${profile.host}:${profile.port}\n"
                    )
                }
                startReader(shellChannel.inputStream)
                // Prepare SFTP lazily later
            } catch (t: Throwable) {
                cleanup()
                _state.update {
                    it.copy(
                        connecting = false,
                        connected = false,
                        error = t.message ?: "连接失败",
                        output = it.output + "\n错误: ${t.message}\n"
                    )
                }
            }
        }
    }

    private fun startReader(input: InputStream) {
        readerJob?.cancel()
        readerJob = scope.launch {
            val buffer = ByteArray(4096)
            val pending = StringBuilder()
            var lastFlush = 0L

            fun flush() {
                if (pending.isEmpty()) return
                val chunk = pending.toString()
                pending.setLength(0)
                lastFlush = System.currentTimeMillis()
                _state.update { it.copy(output = appendTerminal(it.output, chunk)) }
            }

            while (isActive && running.get()) {
                val read = try {
                    input.read(buffer)
                } catch (_: Exception) {
                    -1
                }
                if (read < 0) break
                if (read == 0) continue
                pending.append(String(buffer, 0, read, Charsets.UTF_8))
                // A command like `yum update` delivers hundreds of small chunks; re-laying out the
                // whole scrollback for each one is what makes the terminal stutter.
                if (input.available() == 0 || System.currentTimeMillis() - lastFlush >= FLUSH_INTERVAL_MS) {
                    flush()
                }
            }
            flush()
            _state.update { it.copy(connected = false, connecting = false) }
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

    fun disconnect() {
        scope.launch {
            cleanup()
            _state.update {
                it.copy(
                    connected = false,
                    connecting = false,
                    output = it.output + "\n[已断开]\n"
                )
            }
        }
    }

    suspend fun openSftp() = withContext(Dispatchers.IO) {
        try {
            val ssh = client ?: error("请先建立 SSH 连接")
            sftp?.close()
            sftp = ssh.newSFTPClient()
            _sftpError.value = null
            listSftp(".")
        } catch (t: Throwable) {
            _sftpError.value = t.message
        }
    }

    suspend fun listSftp(path: String) = withContext(Dispatchers.IO) {
        try {
            val client = sftp ?: error("SFTP 未打开")
            val target = if (path.isBlank()) "." else path
            val entries = client.ls(target)
                .map { info: RemoteResourceInfo ->
                    SftpEntry(
                        name = info.name,
                        path = info.path,
                        isDirectory = info.isDirectory,
                        size = info.attributes.size,
                        modifiedAt = info.attributes.mtime * 1000L,
                        permissions = info.attributes.mode.permissionsMask.toString(8).padStart(3, '0')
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

    /** Pulls [entry] into the app's external Downloads folder and reports the saved location. */
    fun downloadEntry(entry: SftpEntry) {
        runTransfer("下载 ${entry.name}") {
            val client = sftp ?: error("SFTP 未打开")
            val dir = File(context.getExternalFilesDir(null), "downloads").apply { mkdirs() }
            val target = File(dir, entry.name)
            client.get(entry.path, target.absolutePath)
            "已保存到 ${target.absolutePath}"
        }
    }

    fun uploadUri(uri: Uri) {
        runTransfer("上传文件") {
            val client = sftp ?: error("SFTP 未打开")
            val name = queryDisplayName(uri)
            val staged = File(context.cacheDir, "upload-$name")
            context.contentResolver.openInputStream(uri)?.use { input ->
                staged.outputStream().use { output -> input.copyTo(output) }
            } ?: error("无法读取所选文件")
            try {
                client.put(staged.absolutePath, joinRemote(_sftpPath.value, name))
            } finally {
                staged.delete()
            }
            listSftp(_sftpPath.value)
            "已上传 $name"
        }
    }

    fun createDirectory(name: String) {
        runTransfer("新建目录") {
            val client = sftp ?: error("SFTP 未打开")
            client.mkdir(joinRemote(_sftpPath.value, name))
            listSftp(_sftpPath.value)
            "已创建 $name"
        }
    }

    fun renameEntry(entry: SftpEntry, newName: String) {
        runTransfer("重命名") {
            val client = sftp ?: error("SFTP 未打开")
            client.rename(entry.path, joinRemote(_sftpPath.value, newName))
            listSftp(_sftpPath.value)
            "已重命名为 $newName"
        }
    }

    fun deleteEntry(entry: SftpEntry) {
        runTransfer("删除 ${entry.name}") {
            val client = sftp ?: error("SFTP 未打开")
            if (entry.isDirectory) client.rmdir(entry.path) else client.rm(entry.path)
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

    private fun cleanup() {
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
        cleanup()
        scope.cancel()
    }

    companion object {
        private const val FLUSH_INTERVAL_MS = 60L

        // The whole scrollback lives in one Text node, and Compose lays all of it out on every
        // update, so the buffer has to stay small enough to measure within a frame.
        private const val MAX_OUTPUT = 24_000

        fun appendTerminal(current: String, chunk: String): String {
            val sanitized = stripSimpleAnsi(chunk)
            val merged = current + sanitized
            return if (merged.length > MAX_OUTPUT) {
                merged.takeLast(MAX_OUTPUT)
            } else merged
        }

        /** Very small CSI stripper for readable UI output. */
        fun stripSimpleAnsi(input: String): String {
            val out = StringBuilder(input.length)
            var i = 0
            while (i < input.length) {
                val c = input[i]
                if (c == '\u001B') {
                    i++
                    if (i < input.length && input[i] == '[') {
                        i++
                        while (i < input.length) {
                            val ch = input[i]
                            i++
                            if (ch in '@'..'~') break
                        }
                    } else if (i < input.length && (input[i] == ']' || input[i] == '(' || input[i] == ')')) {
                        // skip OSC / charset briefly
                        i++
                    }
                    continue
                }
                if (c == '\r') {
                    // keep simple: treat CR as newline soft reset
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
