package jinyi.ssh.com

import com.hierynomus.sshj.signature.SignatureEdDSA
import jinyi.ssh.com.data.model.SshKeyMaterial
import jinyi.ssh.com.data.repo.KeyRepository
import jinyi.ssh.com.ssh.loadKeyProvider
import net.i2p.crypto.eddsa.KeyPairGenerator as EdDsaKeyPairGenerator
import net.schmizz.sshj.SSHClient
import org.bouncycastle.asn1.nist.NISTObjectIdentifiers
import org.bouncycastle.jce.provider.BouncyCastleProvider
import org.bouncycastle.openssl.jcajce.JcaPEMWriter
import org.bouncycastle.openssl.jcajce.JcaPKCS8Generator
import org.bouncycastle.openssl.jcajce.JceOpenSSLPKCS8EncryptorBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.StringWriter
import java.security.KeyPairGenerator
import java.security.Security

class SshKeyAuthTest {
    companion object {
        @BeforeClass
        @JvmStatic
        fun setupSecurity() {
            Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
            Security.insertProviderAt(BouncyCastleProvider(), 1)
        }
    }

    private fun verifyEd25519SignRoundtrip(provider: net.schmizz.sshj.userauth.keyprovider.KeyProvider) {
        val payload = "sshbox-ed25519-sign-test".toByteArray(Charsets.UTF_8)
        val signer = SignatureEdDSA.Factory().create()
        signer.initSign(provider.private)
        signer.update(payload)
        val signature = signer.sign()
        val wireSig = net.schmizz.sshj.common.Buffer.PlainBuffer().apply {
            putString("ssh-ed25519")
            putBytes(signer.encode(signature))
        }.compactData

        val verifier = SignatureEdDSA.Factory().create()
        verifier.initVerify(provider.public)
        verifier.update(payload)
        assertTrue(verifier.verify(wireSig))
    }

    @Test
    fun ed25519GeneratedKeyLoadsIntoSshClientAndSigns() {
        val kp = EdDsaKeyPairGenerator().generateKeyPair()
        val pem = KeyRepository.ed25519ToOpenSshPrivatePem(kp)
        val openSshPub = KeyRepository.toOpenSshPublicKey(kp.public)
        val fp = KeyRepository.fingerprintSha256(kp.public)

        assertTrue(pem.startsWith("-----BEGIN OPENSSH PRIVATE KEY-----"))
        assertTrue(openSshPub.startsWith("ssh-ed25519 "))
        assertTrue(fp.startsWith("SHA256:"))

        val ssh = SSHClient()
        try {
            val provider = loadKeyProvider(
                ssh,
                SshKeyMaterial(privateKeyPem = pem, publicKey = openSshPub, passphrase = null)
            )
            assertNotNull(provider.public)
            assertNotNull(provider.private)
            assertEquals(fp, KeyRepository.fingerprintSha256(provider.public))
            verifyEd25519SignRoundtrip(provider)
        } finally {
            ssh.close()
        }
    }

    @Test
    fun ed25519Pkcs8PemImportsAndSignsWithSshj() {
        val kp = EdDsaKeyPairGenerator().generateKeyPair()
        val pkcs8Pem = KeyRepository.privateKeyToPem(kp.private)
        val openSshPub = KeyRepository.toOpenSshPublicKey(kp.public)
        val fp = KeyRepository.fingerprintSha256(kp.public)

        val parsed = KeyRepository.parseKeyPair(pkcs8Pem, null)
        assertEquals(fp, KeyRepository.fingerprintSha256(parsed.public))

        val ssh = SSHClient()
        try {
            val provider = loadKeyProvider(
                ssh,
                SshKeyMaterial(privateKeyPem = pkcs8Pem, publicKey = openSshPub, passphrase = null)
            )
            assertEquals(fp, KeyRepository.fingerprintSha256(provider.public))
            verifyEd25519SignRoundtrip(provider)
        } finally {
            ssh.close()
        }
    }

    @Test
    fun rsaPlainPemImportsAndLoadsIntoSshClient() {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val pem = StringWriter().apply {
            JcaPEMWriter(this).use { it.writeObject(kp) }
        }.toString()

        val parsed = KeyRepository.parseKeyPair(pem, null)
        val pub = KeyRepository.toOpenSshPublicKey(parsed.public)
        val expectedFp = KeyRepository.fingerprintSha256(kp.public)
        assertEquals(expectedFp, KeyRepository.fingerprintSha256(parsed.public))

        val ssh = SSHClient()
        try {
            val provider = loadKeyProvider(
                ssh,
                SshKeyMaterial(privateKeyPem = pem, publicKey = pub, passphrase = null)
            )
            assertEquals(expectedFp, KeyRepository.fingerprintSha256(provider.public))
        } finally {
            ssh.close()
        }
    }

    @Test
    fun encryptedPkcs8RsaKeyImportsAndLoadsWithPassphrase() {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val passphrase = "test-passphrase-123"
        val encryptor = JceOpenSSLPKCS8EncryptorBuilder(NISTObjectIdentifiers.id_aes256_CBC)
            .setProvider(BouncyCastleProvider.PROVIDER_NAME)
            .setPassword(passphrase.toCharArray())
            .build()
        val pkcs8Gen = JcaPKCS8Generator(kp.private, encryptor)
        val pem = StringWriter().apply {
            JcaPEMWriter(this).use { it.writeObject(pkcs8Gen.generate()) }
        }.toString()

        val parsed = KeyRepository.parseKeyPair(pem, passphrase)
        val expectedFp = KeyRepository.fingerprintSha256(kp.public)
        assertEquals(expectedFp, KeyRepository.fingerprintSha256(parsed.public))

        val pub = KeyRepository.toOpenSshPublicKey(parsed.public)
        val ssh = SSHClient()
        try {
            val provider = loadKeyProvider(
                ssh,
                SshKeyMaterial(privateKeyPem = pem, publicKey = pub, passphrase = passphrase)
            )
            assertEquals(expectedFp, KeyRepository.fingerprintSha256(provider.public))
        } finally {
            ssh.close()
        }
    }
}
