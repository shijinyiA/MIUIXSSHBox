package jinyi.ssh.com.ssh

import jinyi.ssh.com.data.repo.HostRepository
import jinyi.ssh.com.data.repo.KeyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.schmizz.sshj.SSHClient

data class MonitorState(
    val hostId: Long? = null,
    val title: String = "",
    val subtitle: String = "",
    val connecting: Boolean = false,
    val connected: Boolean = false,
    val error: String? = null,
    val metrics: ServerMetrics? = null
)

/**
 * Polls a host over its own SSH connection so the dashboard keeps updating independently of
 * whatever the interactive terminal is doing.
 */
class ServerMonitor(
    private val hostRepository: HostRepository,
    private val keyRepository: KeyRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(MonitorState())
    val state: StateFlow<MonitorState> = _state.asStateFlow()

    private val parser = MetricsParser()
    private var client: SSHClient? = null
    private var pollJob: Job? = null

    fun start(hostId: Long) {
        if (_state.value.hostId == hostId && pollJob?.isActive == true) return
        stop()
        parser.reset()
        _state.value = MonitorState(hostId = hostId, connecting = true)
        pollJob = scope.launch {
            try {
                val profile = hostRepository.getHost(hostId, includeSecrets = true)
                    ?: error("主机不存在")
                _state.update {
                    it.copy(
                        title = profile.name.ifBlank { profile.host },
                        subtitle = "${profile.username}@${profile.host}:${profile.port}"
                    )
                }
                val ssh = openSshClient(profile, keyRepository)
                client = ssh
                _state.update { it.copy(connecting = false, connected = true, error = null) }

                while (isActive) {
                    val raw = runCatching { ssh.execCapture(METRICS_COMMAND) }
                    raw.onSuccess { text ->
                        val metrics = parser.parse(text)
                        _state.update { it.copy(metrics = metrics, error = null, connected = true) }
                    }.onFailure { failure ->
                        _state.update { it.copy(error = failure.message ?: "采集失败") }
                    }
                    delay(POLL_INTERVAL_MS)
                }
            } catch (t: Throwable) {
                closeClient()
                _state.update {
                    it.copy(
                        connecting = false,
                        connected = false,
                        error = t.message ?: "连接失败"
                    )
                }
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        closeClient()
        _state.update { it.copy(connected = false, connecting = false) }
    }

    private fun closeClient() {
        val current = client ?: return
        client = null
        runCatching { current.disconnect() }
        runCatching { current.close() }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 3_000L
    }
}
