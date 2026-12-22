package jinyi.ssh.com.ssh

import jinyi.ssh.com.data.model.AuthType
import jinyi.ssh.com.data.model.HostProfile
import jinyi.ssh.com.data.model.SshKeyMaterial
import jinyi.ssh.com.data.repo.KeyRepository
import net.schmizz.sshj.SSHClient
import net.schmizz.sshj.common.IOUtils
import net.schmizz.sshj.transport.verification.PromiscuousVerifier
import net.schmizz.sshj.userauth.keyprovider.KeyProvider
import net.schmizz.sshj.userauth.password.PasswordUtils
import java.security.KeyPair
import java.util.concurrent.TimeUnit

/**
 * Loads an SSH key material bundle into [ssh] without treating PEM content as a filesystem path.
 * Falls back to reconstructing a [KeyPair] from PKCS#8 private key + stored OpenSSH public key
 * for Ed25519 keys serialized via BouncyCastle.
 */
internal fun loadKeyProvider(ssh: SSHClient, material: SshKeyMaterial): KeyProvider {
    val finder = material.passphrase?.takeIf { it.isNotEmpty() }?.let {
        PasswordUtils.createOneOff(it.toCharArray())
    }
    if (finder == null) {
        KeyRepository.parsePkcs8Ed25519KeyPair(material.privateKeyPem)?.let { pair ->
            return ssh.loadKeys(pair)
        }
    }
    return try {
        ssh.loadKeys(material.privateKeyPem, material.publicKey, finder)
    } catch (primary: Throwable) {
        runCatching {
            val pair = KeyRepository.parseKeyPair(material.privateKeyPem, material.passphrase)
            ssh.loadKeys(pair)
        }.getOrElse {
            if (finder == null) {
                val priv = KeyRepository.parsePrivateKeyFromPkcs8Pem(material.privateKeyPem)
                val pub = KeyRepository.parseOpenSshPublicKey(material.publicKey)
                ssh.loadKeys(KeyPair(pub, priv))
            } else {
                throw primary
            }
        }
    }
}

/** Opens an authenticated connection for [profile]. Caller owns the returned client. */
suspend fun openSshClient(profile: HostProfile, keyRepository: KeyRepository): SSHClient {
    val ssh = SSHClient().apply {
        addHostKeyVerifier(PromiscuousVerifier())
        connectTimeout = 15_000
        timeout = 30_000
        connection.keepAlive.keepAliveInterval = 30
    }
    try {
        ssh.connect(profile.host, profile.port)
        when (profile.authType) {
            AuthType.PASSWORD -> {
                val password = profile.password ?: error("未设置密码")
                ssh.authPassword(profile.username, password)
            }

            AuthType.PRIVATE_KEY -> {
                val keyId = profile.keyId ?: error("未选择密钥")
                val material = keyRepository.getKeyMaterial(keyId) ?: error("密钥内容缺失")
                ssh.authPublickey(profile.username, loadKeyProvider(ssh, material))
            }
        }
        return ssh
    } catch (t: Throwable) {
        runCatching { ssh.disconnect() }
        runCatching { ssh.close() }
        throw t
    }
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
