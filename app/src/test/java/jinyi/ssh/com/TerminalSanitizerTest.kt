package jinyi.ssh.com

import jinyi.ssh.com.ssh.SshSessionManager
import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalSanitizerTest {
    @Test
    fun stripsCsiColorsAndOscTitles() {
        val raw = "\u001B]0;root@box: ~\u0007\u001B[32mhello\u001B[0m \u001B]2;title\u001B\\world\u001B(B!\u0007"
        assertEquals("hello world!", SshSessionManager.stripSimpleAnsi(raw))
    }

    @Test
    fun handlesCarriageReturnOverwriteAndCrlf() {
        var out = SshSessionManager.appendTerminal("", "line1\r\n")
        out = SshSessionManager.appendTerminal(out, "progress 10%")
        out = SshSessionManager.appendTerminal(out, "\rprogress 100%")
        assertEquals("line1\nprogress 100%", out)
    }

    @Test
    fun handlesBackspaceWithinCurrentLineOnly() {
        var out = SshSessionManager.appendTerminal("", "line1\nabcd\b\b")
        assertEquals("line1\nab", out)
        out = SshSessionManager.appendTerminal(out, "\b\b\b\b")
        assertEquals("line1\n", out)
    }

    @Test
    fun truncatesAtMaxOutput() {
        val large = "x".repeat(SshSessionManager.MAX_OUTPUT + 500)
        val out = SshSessionManager.appendTerminal("", large)
        assertEquals(SshSessionManager.MAX_OUTPUT, out.length)
    }

    @Test
    fun parentRemotePathUsesPosixSemantics() {
        assertEquals("/var", SshSessionManager.parentRemotePath("/var/log"))
        assertEquals("/", SshSessionManager.parentRemotePath("/var"))
        assertEquals("/", SshSessionManager.parentRemotePath("/"))
        assertEquals(".", SshSessionManager.parentRemotePath("sub"))
    }

    @Test
    fun clearScreenSequenceResetsOutput() {
        var out = SshSessionManager.appendTerminal("", "old line\nroot@box:~# clear\n")
        out = SshSessionManager.appendTerminal(out, "\u001B[H\u001B[2J\u001B[3Jroot@box:~# ")
        assertEquals("root@box:~# ", out)
    }

    @Test
    fun loginBannerIsTrimmedOncePromptAppears() {
        assertEquals(null, SshSessionManager.trimLoginBanner("Welcome to Ubuntu\nLast login: x\n"))
        assertEquals("root@box:~# ", SshSessionManager.trimLoginBanner("Welcome\n\nLast login: x\nroot@box:~# "))
    }
}
