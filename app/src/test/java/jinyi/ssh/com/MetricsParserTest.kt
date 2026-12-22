package jinyi.ssh.com

import jinyi.ssh.com.ssh.MetricsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetricsParserTest {
    private fun sample(
        user: Long,
        idle: Long,
        rx: Long,
        tx: Long,
        extraHostLine: String = "web-01"
    ): String = """
        @@HOST
        $extraHostLine
        @@OS
        Ubuntu 24.04 LTS
        @@KERNEL
        6.8.0-generic
        @@ARCH
        x86_64
        @@UPTIME
        86460.5 12345.0
        @@LOAD
        0.50 0.40 0.30 1/200 1234
        @@CPUMODEL
        model name : Test CPU
        @@CORES
        4
        @@STAT
        cpu  $user 0 0 $idle 0 0 0 0 0 0
        @@MEM
        MemTotal: 4096 kB
        MemAvailable: 1024 kB
        SwapTotal: 2048 kB
        SwapFree: 1536 kB
        @@DISK
        Filesystem 1024-blocks Used Available Capacity Mounted on
        /dev/sda1 1048576 524288 524288 50% /
        tmpfs 102400 0 102400 0% /run
        @@NET
        Inter-|   Receive |  Transmit
         face |bytes    packets errs drop fifo frame compressed multicast|bytes    packets errs drop fifo colls carrier compressed
            lo: 9999 10 0 0 0 0 0 0 9999 10 0 0 0 0 0 0
          eth0: $rx 10 0 0 0 0 0 0 $tx 10 0 0 0 0 0 0
        @@PROCS
        120
        @@USERS
        2
        @@END
    """.trimIndent()

    @Test
    fun parsesTwoSnapshotsForCpuAndNetRates() {
        val parser = MetricsParser()
        val first = parser.parse(sample(user = 100, idle = 900, rx = 10_000, tx = 5_000), nowMs = 1_000L)
        assertNull(first.cpuPercent)
        assertNull(first.netRxBytesPerSec)
        assertEquals("web-01", first.hostname)
        assertEquals(0.75f, first.memPercent, 0.001f)
        assertEquals(0.25f, first.swapPercent, 0.001f)
        assertEquals(1, first.disks.size)
        assertEquals("/", first.disks[0].mount)

        val second = parser.parse(sample(user = 150, idle = 950, rx = 16_000, tx = 8_000), nowMs = 3_000L)
        assertNotNull(second.cpuPercent)
        assertEquals(0.5f, second.cpuPercent!!, 0.001f)
        assertEquals(3_000L, second.netRxBytesPerSec)
        assertEquals(1_500L, second.netTxBytesPerSec)
        assertEquals(120, second.processCount)
        assertEquals(2, second.loggedInUsers)
    }

    @Test
    fun ignoresUnknownAtAtMarkersInsideOutput() {
        val parser = MetricsParser()
        val parsed = parser.parse(
            sample(user = 10, idle = 90, rx = 100, tx = 100, extraHostLine = "web-01\n@@UNKNOWN"),
            nowMs = 1_000L
        )
        assertEquals("web-01", parsed.hostname)
        assertTrue(parsed.osName.contains("Ubuntu"))
    }
}
