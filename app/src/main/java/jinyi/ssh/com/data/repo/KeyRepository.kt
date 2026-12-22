package jinyi.ssh.com.data.repo

import jinyi.ssh.com.data.db.SshKeyDao
import jinyi.ssh.com.data.db.SshKeyEntity
import jinyi.ssh.com.data.model.SshKeyMaterial
import jinyi.ssh.com.data.model.SshKeyProfile
import jinyi.ssh.com.data.secure.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import net.i2p.crypto.eddsa.EdDSAPrivateKey
import net.i2p.crypto.eddsa.EdDSAPublicKey
import net.i2p.crypto.eddsa.KeyPairGenerator as EdDsaKeyPairGenerator
import net.i2p.crypto.eddsa.spec.EdDSANamedCurveTable
import net.i2p.crypto.eddsa.spec.EdDSAPrivateKeySpec
import net.i2p.crypto.eddsa.spec.EdDSAPublicKeySpec
import net.schmizz.sshj.DefaultConfig
import net.schmizz.sshj.common.Buffer
import net.schmizz.sshj.common.Factory
import net.schmizz.sshj.common.KeyType
import net.schmizz.sshj.userauth.keyprovider.FileKeyProvider
import net.schmizz.sshj.userauth.keyprovider.KeyFormat
import net.schmizz.sshj.userauth.keyprovider.KeyProviderUtil
import net.schmizz.sshj.userauth.keyprovider.OpenSSHKeyFile
import net.schmizz.sshj.userauth.keyprovider.PKCS8KeyFile
import net.schmizz.sshj.userauth.password.PasswordUtils
import org.bouncycastle.asn1.ASN1OctetString
import org.bouncycastle.asn1.edec.EdECObjectIdentifiers
import org.bouncycastle.asn1.pkcs.PrivateKeyInfo
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openssl.PEMParser
import org.bouncycastle.openssl.jcajce.JcaPEMKeyConverter
import org.bouncycastle.openssl.jcajce.JcaPEMWriter
import java.io.StringReader
import java.io.StringWriter
import java.security.KeyPair
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.util.Base64
import kotlin.random.Random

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

    suspend fun getKeyMaterial(id: Long): SshKeyMaterial? {
        val entity = dao.getById(id) ?: return null
        val pem = secrets.getSecret(entity.privateKeySecretKey) ?: return null
        val passphrase = secrets.getSecret(entity.passphraseSecretKey)
        return SshKeyMaterial(
            privateKeyPem = pem,
            publicKey = entity.publicKey,
            passphrase = passphrase
        )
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
            val trimmedPem = privateKeyPem.trim()
            val cleanPass = passphrase?.takeIf { it.isNotEmpty() }
            val keyPair = parseKeyPair(trimmedPem, cleanPass)
            persistKey(name.trim().ifBlank { "imported_key" }, keyPair, trimmedPem, cleanPass)
        }

    suspend fun generateEd25519(name: String): Long = withContext(Dispatchers.Default) {
        val generator = EdDsaKeyPairGenerator()
        val keyPair = generator.generateKeyPair()
        val pem = ed25519ToOpenSshPrivatePem(keyPair)
        persistKey(name.trim().ifBlank { "id_ed25519" }, keyPair, pem, null)
    }

    suspend fun delete(id: Long) {
        val entity = dao.getById(id) ?: return
        secrets.removeSecret(entity.privateKeySecretKey)
        secrets.removeSecret(entity.passphraseSecretKey)
        dao.delete(id)
    }

    private suspend fun persistKey(
        name: String,
        keyPair: KeyPair,
        privatePem: String,
        passphrase: String?
    ): Long {
        val publicOpenSsh = toOpenSshPublicKey(keyPair.public)
        val fingerprint = fingerprintSha256(keyPair.public)
        val secretKey = secrets.putSecret(privatePem)
        val passKey = passphrase?.let { secrets.putSecret(it) }
        return dao.upsert(
            SshKeyEntity(
                name = name,
                publicKey = publicOpenSsh,
                privateKeySecretKey = secretKey,
                passphraseSecretKey = passKey,
                fingerprint = fingerprint
            )
        )
    }

    companion object {
        internal fun parseKeyPair(pem: String, passphrase: String?): KeyPair {
            val finder = if (passphrase.isNullOrEmpty()) {
                null
            } else {
                PasswordUtils.createOneOff(passphrase.toCharArray())
            }
            if (finder == null) {
                parsePkcs8Ed25519KeyPair(pem)?.let { return it }
            }
            val format = runCatching { KeyProviderUtil.detectKeyFileFormat(pem, false) }
                .getOrDefault(KeyFormat.Unknown)
            val factories = DefaultConfig().fileKeyProviderFactories
            val provider: FileKeyProvider? = if (format != KeyFormat.Unknown) {
                Factory.Named.Util.create(factories, format.toString())
            } else {
                null
            }
            if (provider != null) {
                provider.init(pem, null, finder)
                return KeyPair(provider.public, provider.private)
            }
            var lastError: Throwable? = null
            for (candidate in listOf<FileKeyProvider>(OpenSSHKeyFile(), PKCS8KeyFile())) {
                try {
                    candidate.init(StringReader(pem), finder)
                    return KeyPair(candidate.public, candidate.private)
                } catch (t: Throwable) {
                    lastError = t
                }
            }
            throw IllegalArgumentException(
                lastError?.message ?: "不支持的私钥格式或口令错误",
                lastError
            )
        }

        internal fun ed25519ToOpenSshPrivatePem(keyPair: KeyPair): String {
            val priv = keyPair.private as EdDSAPrivateKey
            val pub = keyPair.public as EdDSAPublicKey
            val pubBytes = pub.abyte
            val seedAndPub = ByteArray(priv.seed.size + pubBytes.size)
            System.arraycopy(priv.seed, 0, seedAndPub, 0, priv.seed.size)
            System.arraycopy(pubBytes, 0, seedAndPub, priv.seed.size, pubBytes.size)

            val pubBlob = Buffer.PlainBuffer().apply {
                putString("ssh-ed25519")
                putBytes(pubBytes)
            }.compactData

            val checkInt = Random.nextInt().toLong() and 0xFFFFFFFFL
            val privBuf = Buffer.PlainBuffer().apply {
                putUInt32(checkInt)
                putUInt32(checkInt)
                putString("ssh-ed25519")
                putBytes(pubBytes)
                putBytes(seedAndPub)
                putString("miuixssh")
            }
            var pad = 1
            while (privBuf.available() % 8 != 0) {
                privBuf.putByte(pad.toByte())
                pad++
            }

            val payload = Buffer.PlainBuffer().apply {
                putRawBytes("openssh-key-v1\u0000".toByteArray(Charsets.US_ASCII))
                putString("none")
                putString("none")
                putString("")
                putUInt32(1L)
                putBytes(pubBlob)
                putBytes(privBuf.compactData)
            }.compactData

            val b64 = Base64.getEncoder().encodeToString(payload)
            return buildString {
                appendLine("-----BEGIN OPENSSH PRIVATE KEY-----")
                b64.chunked(70).forEach { appendLine(it) }
                appendLine("-----END OPENSSH PRIVATE KEY-----")
            }
        }

        internal fun parsePkcs8Ed25519KeyPair(pem: String): KeyPair? {
            return runCatching {
                PEMParser(StringReader(pem)).use { parser ->
                    val obj = parser.readObject()
                    if (obj is PrivateKeyInfo && obj.privateKeyAlgorithm.algorithm == EdECObjectIdentifiers.id_Ed25519) {
                        val seed = ASN1OctetString.getInstance(obj.parsePrivateKey()).octets
                        val spec = EdDSANamedCurveTable.getByName("Ed25519")
                        val priv = EdDSAPrivateKey(EdDSAPrivateKeySpec(seed, spec))
                        val pub = EdDSAPublicKey(EdDSAPublicKeySpec(priv.a, spec))
                        KeyPair(pub, priv)
                    } else {
                        null
                    }
                }
            }.getOrNull()
        }

        internal fun privateKeyToPem(privateKey: PrivateKey): String {
            val writer = StringWriter()
            JcaPEMWriter(writer).use { it.writeObject(privateKey) }
            return writer.toString()
        }

        internal fun toOpenSshPublicKey(publicKey: PublicKey): String {
            val keyType = KeyType.fromKey(publicKey)
            val buf = Buffer.PlainBuffer()
            keyType.putPubKeyIntoBuffer(publicKey, buf)
            val encoded = Base64.getEncoder().encodeToString(buf.compactData)
            return "$keyType $encoded miuixssh"
        }

        internal fun fingerprintSha256(publicKey: PublicKey): String {
            val keyType = KeyType.fromKey(publicKey)
            val buf = Buffer.PlainBuffer()
            keyType.putPubKeyIntoBuffer(publicKey, buf)
            val digest = MessageDigest.getInstance("SHA-256").digest(buf.compactData)
            val b64 = Base64.getEncoder().encodeToString(digest).trimEnd('=')
            return "SHA256:$b64"
        }

        internal fun parseOpenSshPublicKey(openSshKey: String): PublicKey {
            val parts = openSshKey.trim().split(Regex("\\s+"))
            require(parts.size >= 2) { "无效的 OpenSSH 公钥" }
            val decoded = Base64.getDecoder().decode(parts[1])
            return Buffer.PlainBuffer(decoded).readPublicKey()
        }

        internal fun parsePrivateKeyFromPkcs8Pem(pem: String): PrivateKey {
            parsePkcs8Ed25519KeyPair(pem)?.let { return it.private }
            PEMParser(StringReader(pem)).use { parser ->
                val obj = parser.readObject()
                val converter = JcaPEMKeyConverter().setProvider(BouncyCastleProvider.PROVIDER_NAME)
                return when (obj) {
                    is PrivateKeyInfo -> converter.getPrivateKey(obj)
                    else -> error("无法解析 PKCS#8 私钥")
                }
            }
        }
    }
}
