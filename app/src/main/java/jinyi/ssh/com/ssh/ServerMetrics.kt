package jinyi.ssh.com.ssh

import java.util.Locale

data class DiskUsage(
    val filesystem: String,
    val mount: String,
    val totalBytes: Long,
    val usedBytes: Long
) {
    val percent: Float
        get() = if (totalBytes <= 0L) 0f else (usedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
}

data class ServerMetrics(
    val hostname: String = "",
    val osName: String = "",
    val kernel: String = "",
    val arch: String = "",
    val uptimeSeconds: Long = 0L,
    val cpuModel: String = "",
    val cpuCores: Int = 0,
    /** Null on the very first sample, since usage needs two /proc/stat snapshots. */
    val cpuPercent: Float? = null,
    val load1: Float = 0f,
    val load5: Float = 0f,
    val load15: Float = 0f,
    val memTotalKb: Long = 0L,
    val memUsedKb: Long = 0L,
    val swapTotalKb: Long = 0L,
    val swapUsedKb: Long = 0L,
    val disks: List<DiskUsage> = emptyList(),
    val netRxBytesPerSec: Long? = null,
    val netTxBytesPerSec: Long? = null,
    val netRxTotal: Long = 0L,
    val netTxTotal: Long = 0L,
    val processCount: Int = 0,
    val loggedInUsers: Int = 0,
    val timestampMs: Long = System.currentTimeMillis()
) {
    val memPercent: Float
        get() = if (memTotalKb <= 0L) 0f else (memUsedKb.toFloat() / memTotalKb).coerceIn(0f, 1f)

    val swapPercent: Float
        get() = if (swapTotalKb <= 0L) 0f else (swapUsedKb.toFloat() / swapTotalKb).coerceIn(0f, 1f)
}

internal data class CpuSample(val idle: Long, val total: Long)

internal data class NetSample(val rx: Long, val tx: Long, val atMs: Long)

/**
 * A single POSIX-sh snippet that dumps every counter we need. Sections are separated by markers so
 * one round trip is enough; every command is guarded because minimal images lack some of them.
 */
internal const val METRICS_COMMAND: String = """
echo '@@HOST'; hostname 2>/dev/null || cat /proc/sys/kernel/hostname 2>/dev/null
echo '@@OS'; (. /etc/os-release 2>/dev/null && echo "${'$'}PRETTY_NAME") || uname -o 2>/dev/null
echo '@@KERNEL'; uname -r 2>/dev/null
echo '@@ARCH'; uname -m 2>/dev/null
echo '@@UPTIME'; cat /proc/uptime 2>/dev/null
echo '@@LOAD'; cat /proc/loadavg 2>/dev/null
echo '@@CPUMODEL'; grep -m1 -i 'model name' /proc/cpuinfo 2>/dev/null || grep -m1 -i 'Hardware' /proc/cpuinfo 2>/dev/null || echo
echo '@@CORES'; nproc 2>/dev/null || grep -c '^processor' /proc/cpuinfo 2>/dev/null
echo '@@STAT'; grep '^cpu ' /proc/stat 2>/dev/null
echo '@@MEM'; grep -E '^(MemTotal|MemFree|MemAvailable|Buffers|Cached|SwapTotal|SwapFree):' /proc/meminfo 2>/dev/null
echo '@@DISK'; df -P -k 2>/dev/null
echo '@@NET'; cat /proc/net/dev 2>/dev/null
echo '@@PROCS'; ls -1 /proc 2>/dev/null | grep -c '^[0-9][0-9]*${'$'}'
echo '@@USERS'; who 2>/dev/null | wc -l
echo '@@END'
"""

internal class MetricsParser {
    private var previousCpu: CpuSample? = null
    private var previousNet: NetSample? = null

    fun reset() {
        previousCpu = null
        previousNet = null
    }

    fun parse(raw: String, nowMs: Long = System.currentTimeMillis()): ServerMetrics {
        val sections = splitSections(raw)

        val cpuSample = parseCpuSample(sections["STAT"])
        val cpuPercent = cpuSample?.let { current ->
            previousCpu?.let { previous ->
                val totalDelta = current.total - previous.total
                val idleDelta = current.idle - previous.idle
                if (totalDelta > 0L) {
                    (1f - idleDelta.toFloat() / totalDelta).coerceIn(0f, 1f)
                } else {
                    null
                }
            }
        }
        if (cpuSample != null) previousCpu = cpuSample

        val netTotals = parseNetTotals(sections["NET"], nowMs)
        var rxRate: Long? = null
        var txRate: Long? = null
        if (netTotals != null) {
            previousNet?.let { previous ->
                val elapsed = (nowMs - previous.atMs).coerceAtLeast(1L)
                if (netTotals.rx >= previous.rx && netTotals.tx >= previous.tx) {
                    rxRate = (netTotals.rx - previous.rx) * 1000L / elapsed
                    txRate = (netTotals.tx - previous.tx) * 1000L / elapsed
                }
            }
            previousNet = NetSample(netTotals.rx, netTotals.tx, nowMs)
        }

        val mem = parseMeminfo(sections["MEM"])
        val load = sections["LOAD"].orEmpty().trim().split(Regex("\\s+"))

        return ServerMetrics(
            hostname = sections["HOST"].orEmpty().trim().lineSequence().firstOrNull().orEmpty(),
            osName = sections["OS"].orEmpty().trim().lineSequence().firstOrNull().orEmpty(),
            kernel = sections["KERNEL"].orEmpty().trim(),
            arch = sections["ARCH"].orEmpty().trim(),
            uptimeSeconds = sections["UPTIME"].orEmpty().trim()
                .substringBefore(' ').toDoubleOrNull()?.toLong() ?: 0L,
            cpuModel = sections["CPUMODEL"].orEmpty().substringAfter(':', "").trim(),
            cpuCores = sections["CORES"].orEmpty().trim().toIntOrNull() ?: 0,
            cpuPercent = cpuPercent,
            load1 = load.getOrNull(0)?.toFloatOrNull() ?: 0f,
            load5 = load.getOrNull(1)?.toFloatOrNull() ?: 0f,
            load15 = load.getOrNull(2)?.toFloatOrNull() ?: 0f,
            memTotalKb = mem.total,
            memUsedKb = mem.used,
            swapTotalKb = mem.swapTotal,
            swapUsedKb = mem.swapUsed,
            disks = parseDisks(sections["DISK"]),
            netRxBytesPerSec = rxRate,
            netTxBytesPerSec = txRate,
            netRxTotal = netTotals?.rx ?: 0L,
            netTxTotal = netTotals?.tx ?: 0L,
            processCount = sections["PROCS"].orEmpty().trim().toIntOrNull() ?: 0,
            loggedInUsers = sections["USERS"].orEmpty().trim().toIntOrNull() ?: 0,
            timestampMs = nowMs
        )
    }

    private fun splitSections(raw: String): Map<String, String> {
        val result = mutableMapOf<String, String>()
        var current: String? = null
        val buffer = StringBuilder()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val candidate = if (trimmed.startsWith("@@")) trimmed.removePrefix("@@") else null
            if (candidate != null && candidate in KNOWN_SECTIONS) {
                current?.let { result[it] = buffer.toString() }
                buffer.setLength(0)
                current = candidate
            } else {
                buffer.append(line).append('\n')
            }
        }
        current?.let { result[it] = buffer.toString() }
        return result
    }

    private fun parseCpuSample(text: String?): CpuSample? {
        val fields = text?.trim()?.split(Regex("\\s+"))?.drop(1)?.mapNotNull { it.toLongOrNull() }
        if (fields.isNullOrEmpty()) return null
        // user nice system idle iowait irq softirq steal ...
        val idle = fields.getOrElse(3) { 0L } + fields.getOrElse(4) { 0L }
        return CpuSample(idle = idle, total = fields.sum())
    }

    private data class MemInfo(
        val total: Long = 0L,
        val used: Long = 0L,
        val swapTotal: Long = 0L,
        val swapUsed: Long = 0L
    )

    private fun parseMeminfo(text: String?): MemInfo {
        if (text.isNullOrBlank()) return MemInfo()
        val values = mutableMapOf<String, Long>()
        text.lineSequence().forEach { line ->
            val key = line.substringBefore(':', "").trim()
            if (key.isEmpty()) return@forEach
            val amount = line.substringAfter(':', "").trim().substringBefore(' ').toLongOrNull()
            if (amount != null) values[key] = amount
        }
        val total = values["MemTotal"] ?: 0L
        val available = values["MemAvailable"]
            ?: ((values["MemFree"] ?: 0L) + (values["Buffers"] ?: 0L) + (values["Cached"] ?: 0L))
        val swapTotal = values["SwapTotal"] ?: 0L
        val swapFree = values["SwapFree"] ?: 0L
        return MemInfo(
            total = total,
            used = (total - available).coerceAtLeast(0L),
            swapTotal = swapTotal,
            swapUsed = (swapTotal - swapFree).coerceAtLeast(0L)
        )
    }

    private fun parseDisks(text: String?): List<DiskUsage> {
        if (text.isNullOrBlank()) return emptyList()
        return text.lineSequence()
            .drop(1)
            .mapNotNull { line ->
                val parts = line.trim().split(Regex("\\s+"))
                if (parts.size < 6) return@mapNotNull null
                val filesystem = parts[0]
                if (filesystem in IGNORED_FILESYSTEMS) return@mapNotNull null
                val totalKb = parts[1].toLongOrNull() ?: return@mapNotNull null
                val usedKb = parts[2].toLongOrNull() ?: return@mapNotNull null
                if (totalKb <= 0L) return@mapNotNull null
                val mount = parts.drop(5).joinToString(" ")
                if (IGNORED_MOUNT_PREFIXES.any { mount.startsWith(it) }) return@mapNotNull null
                DiskUsage(filesystem, mount, totalKb * 1024L, usedKb * 1024L)
            }
            .distinctBy { it.mount }
            .sortedByDescending { it.totalBytes }
            .take(8)
            .toList()
    }

    private fun parseNetTotals(text: String?, nowMs: Long): NetSample? {
        if (text.isNullOrBlank()) return null
        var rx = 0L
        var tx = 0L
        var matched = false
        text.lineSequence().drop(2).forEach { line ->
            val name = line.substringBefore(':', "").trim()
            if (name.isEmpty() || name == "lo" || name.startsWith("docker") || name.startsWith("veth")) return@forEach
            val fields = line.substringAfter(':', "").trim().split(Regex("\\s+"))
            val received = fields.getOrNull(0)?.toLongOrNull() ?: return@forEach
            val transmitted = fields.getOrNull(8)?.toLongOrNull() ?: return@forEach
            rx += received
            tx += transmitted
            matched = true
        }
        return if (matched) NetSample(rx, tx, nowMs) else null
    }

    private companion object {
        val KNOWN_SECTIONS = setOf(
            "HOST", "OS", "KERNEL", "ARCH", "UPTIME", "LOAD", "CPUMODEL",
            "CORES", "STAT", "MEM", "DISK", "NET", "PROCS", "USERS", "END"
        )
        val IGNORED_FILESYSTEMS = setOf("tmpfs", "devtmpfs", "overlay", "shm", "udev", "none")
        val IGNORED_MOUNT_PREFIXES = listOf("/sys", "/proc", "/dev", "/run", "/snap")
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB", "PB")
    var value = bytes.toDouble() / 1024.0
    var index = 0
    while (value >= 1024.0 && index < units.lastIndex) {
        value /= 1024.0
        index++
    }
    return if (value >= 100) {
        "${value.toInt()} ${units[index]}"
    } else {
        String.format(Locale.US, "%.1f %s", value, units[index])
    }
}

fun formatKb(kb: Long): String = formatBytes(kb * 1024L)

fun formatRate(bytesPerSecond: Long?): String =
    if (bytesPerSecond == null) "--" else "${formatBytes(bytesPerSecond)}/s"

fun formatUptime(seconds: Long): String {
    if (seconds <= 0L) return "--"
    val days = seconds / 86400
    val hours = (seconds % 86400) / 3600
    val minutes = (seconds % 3600) / 60
    return buildString {
        if (days > 0) append("${days} 天 ")
        if (days > 0 || hours > 0) append("${hours} 小时 ")
        append("${minutes} 分钟")
    }
}
