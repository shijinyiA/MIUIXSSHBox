package jinyi.ssh.com.data.repo

import jinyi.ssh.com.data.db.SshKeyDao
import jinyi.ssh.com.data.db.SshKeyEntity
import jinyi.ssh.com.data.model.SshKeyProfile
import jinyi.ssh.com.data.secure.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.KeyType
import net.schmizz.sshj.userauth.keyprovider.OpenSSHKeyFile
import net.schmizz.sshj.userauth.password.PasswordUtils
import org.bouncycastle.openssl.jcajce.JcaPEMWriter
import java.io.StringReader
import java.io.StringWriter
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.util.Base64

class KeyRepository(
    private val dao: SshKeyDao,
    private val secrets: SecretStore
) {
    fun observeKeys(): Flow<List<SshKeyProfile>> = dao.observeAll().map { list ->
        list.map {
            SshKeyProfile(
                id = it.id,
                name = it.name,
                publicKey = it.publicKey,
                hasPrivateKey = secrets.getSecret(it.privateKeySecretKey) != null,
                fingerprint = it.fingerprint,
                createdAt = it.createdAt
            )
        }
    }

    suspend fun getPrivateKeyPem(id: Long): String? {
        val entity = dao.getById(id) ?: return null
        return secrets.getSecret(entity.privateKeySecretKey)
    }

    suspend fun getKey(id: Long): SshKeyProfile? {
        val entity = dao.getById(id) ?: return null
        return SshKeyProfile(
            id = entity.id,
            name = entity.name,
            publicKey = entity.publicKey,
            hasPrivateKey = secrets.getSecret(entity.privateKeySecretKey) != null,
            fingerprint = entity.fingerprint,
            createdAt = entity.createdAt
        )
    }

    suspend fun importKey(name: String, privateKeyPem: String, passphrase: String? = null): Long =
        withContext(Dispatchers.Default) {
            val keyPair = parseKeyPair(privateKeyPem, passphrase)
            persistKey(name, keyPair, privateKeyPem)
        }

    suspend fun generateEd25519(name: String): Long = withContext(Dispatchers.Default) {
        val generator = KeyPairGenerator.getInstance("Ed25519")
        val keyPair = generator.generateKeyPair()
        val pem = privateKeyToPem(keyPair.private)
        persistKey(name, keyPair, pem)
    }

    suspend fun delete(id: Long) {
        val entity = dao.getById(id) ?: return
        secrets.removeSecret(entity.privateKeySecretKey)
        dao.delete(id)
    }

    private suspend fun persistKey(name: String, keyPair: KeyPair, privatePem: String): Long {
        val publicOpenSsh = toOpenSshPublicKey(keyPair.public)
        val fingerprint = fingerprintSha256(keyPair.public)
        val secretKey = secrets.putSecret(privatePem)
        return dao.upsert(
            SshKeyEntity(
                name = name,
                publicKey = publicOpenSsh,
                privateKeySecretKey = secretKey,
                fingerprint = fingerprint
            )
        )
    }

    private fun parseKeyPair(pem: String, passphrase: String?): KeyPair {
        val keyFile = OpenSSHKeyFile()
        val finder = if (passphrase.isNullOrEmpty()) {
            null
        } else {
            PasswordUtils.createOneOff(passphrase.toCharArray())
        }
        keyFile.init(StringReader(pem), finder)
        return KeyPair(keyFile.public, keyFile.private)
    }

    private fun privateKeyToPem(privateKey: PrivateKey): String {
        val writer = StringWriter()
        JcaPEMWriter(writer).use { it.writeObject(privateKey) }
        return writer.toString()
    }

    private fun toOpenSshPublicKey(publicKey: PublicKey): String {
        val keyType = KeyType.fromKey(publicKey)
        val buf = Buffer.PlainBuffer()
        keyType.putPubKeyIntoBuffer(publicKey, buf)
        val encoded = Base64.getEncoder().encodeToString(buf.compactData)
        return "$keyType $encoded miuixssh"
    }

    private fun fingerprintSha256(publicKey: PublicKey): String {
        val keyType = KeyType.fromKey(publicKey)
        val buf = Buffer.PlainBuffer()
        keyType.putPubKeyIntoBuffer(publicKey, buf)
        val digest = MessageDigest.getInstance("SHA-256").digest(buf.compactData)
        val b64 = Base64.getEncoder().encodeToString(digest).trimEnd('=')
        return "SHA256:$b64"
    }
}
