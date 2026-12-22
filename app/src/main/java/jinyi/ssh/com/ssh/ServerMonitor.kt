package jinyi.ssh.com.ssh

import jinyi.ssh.com.data.repo.HostRepository
import jinyi.ssh.com.data.repo.KeyRepository
import kotlinx.coroutines.CancellationException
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
import java.util.concurrent.atomic.AtomicReference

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
    private val clientRef = AtomicReference<SSHClient?>(null)
    private var pollJob: Job? = null

    fun start(hostId: Long) {
        if (_state.value.hostId == hostId && pollJob?.isActive == true) return
        restart(hostId)
    }

    fun restart(hostId: Long) {
        stop()
        parser.reset()
        _state.value = MonitorState(hostId = hostId, connecting = true)
        pollJob = scope.launch {
            var opened: SSHClient? = null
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
                opened = ssh
                if (!isActive) {
                    closeClientBlocking(ssh)
                    return@launch
                }
                clientRef.getAndSet(ssh)?.let(::closeClientBlocking)
                _state.update { it.copy(connecting = false, connected = true, error = null) }

                while (isActive) {
                    val raw = try {
                        ssh.execCapture(METRICS_COMMAND)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        _state.update { it.copy(error = t.message ?: "采集失败") }
                        if (!ssh.isConnected) {
                            throw t
                        }
                        null
                    }
                    if (raw != null) {
                        val metrics = parser.parse(raw)
                        _state.update { it.copy(metrics = metrics, error = null, connected = true) }
                    }
                    delay(POLL_INTERVAL_MS)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                closeClientBlocking(clientRef.getAndSet(null) ?: opened)
                _state.update {
                    it.copy(
                        connecting = false,
                        connected = false,
                        error = t.message ?: "连接失败"
                    )
                }
            } finally {
                if (opened != null && clientRef.compareAndSet(opened, null)) {
                    closeClientBlocking(opened)
                }
            }
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        val stale = clientRef.getAndSet(null)
        if (stale != null) {
            scope.launch { closeClientBlocking(stale) }
        }
        _state.update { it.copy(connected = false, connecting = false) }
    }

    private fun closeClientBlocking(target: SSHClient?) {
        target ?: return
        runCatching { target.disconnect() }
        runCatching { target.close() }
    }

    private companion object {
        const val POLL_INTERVAL_MS = 3_000L
    }
}
