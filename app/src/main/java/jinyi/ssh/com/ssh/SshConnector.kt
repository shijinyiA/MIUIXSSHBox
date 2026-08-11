package jinyi.ssh.com.ssh

import jinyi.ssh.com.data.model.AuthType
import jinyi.ssh.com.data.model.HostProfile
import jinyi.ssh.com.data.repo.KeyRepository
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.IOUtils
import net.schmizz.sshj.transport.verification.PromiscuousVerifier
import java.util.concurrent.TimeUnit

/** Opens an authenticated connection for [profile]. Caller owns the returned client. */
suspend fun openSshClient(profile: HostProfile, keyRepository: KeyRepository): SSHClient {
    val ssh = SSHClient().apply {
        addHostKeyVerifier(PromiscuousVerifier())
        connectTimeout = 15_000
        timeout = 30_000
    }
    ssh.connect(profile.host, profile.port)
    when (profile.authType) {
        AuthType.PASSWORD -> {
            val password = profile.password ?: error("未设置密码")
            ssh.authPassword(profile.username, password)
        }

        AuthType.PRIVATE_KEY -> {
            val keyId = profile.keyId ?: error("未选择密钥")
            val pem = keyRepository.getPrivateKeyPem(keyId) ?: error("密钥内容缺失")
            ssh.authPublickey(profile.username, ssh.loadKeys(pem))
        }
    }
    return ssh
}

/** Runs [command] on a one-shot exec channel and returns stdout (stderr appended when stdout is empty). */
fun SSHClient.execCapture(command: String, timeoutSeconds: Long = 25): String {
    startSession().use { session ->
        val channel = session.exec(command)
        val stdout = IOUtils.readFully(channel.inputStream).toString()
        val stderr = IOUtils.readFully(channel.errorStream).toString()
        channel.join(timeoutSeconds, TimeUnit.SECONDS)
        return if (stdout.isBlank() && stderr.isNotBlank()) stderr else stdout
    }
}
