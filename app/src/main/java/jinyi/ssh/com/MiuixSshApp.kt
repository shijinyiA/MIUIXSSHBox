package jinyi.ssh.com

import android.app.Application
import jinyi.ssh.com.data.AppContainer
import org.bouncycastle.jce.provider.BouncyCastleProvider
import java.security.Security

class MiuixSshApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // Android preinstalls a cut-down provider already named "BC", so a presence check would
        // leave it in place and sshj would then ask it for algorithms it does not have
        // (curve25519-sha256 key exchange fails with "no such algorithm: X25519"). Evict it and
        // register the full BouncyCastle bundled with the app instead.
        Security.removeProvider(BouncyCastleProvider.PROVIDER_NAME)
        Security.insertProviderAt(BouncyCastleProvider(), 1)
        container = AppContainer(this)
    }
}
