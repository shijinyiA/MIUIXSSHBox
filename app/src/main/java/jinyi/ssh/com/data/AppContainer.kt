package jinyi.ssh.com.data

import android.content.Context
import jinyi.ssh.com.data.db.HostDao
import jinyi.ssh.com.data.db.LocalJsonStore
import jinyi.ssh.com.data.db.SshKeyDao
import jinyi.ssh.com.data.repo.AppearanceRepository
import jinyi.ssh.com.data.repo.HostRepository
import jinyi.ssh.com.data.repo.IpLocationRepository
import jinyi.ssh.com.data.repo.KeyRepository
import jinyi.ssh.com.data.secure.SecretStore
import jinyi.ssh.com.ssh.ServerMonitor
import jinyi.ssh.com.ssh.SshSessionManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val store = LocalJsonStore(appContext)

    val secretStore = SecretStore(appContext)
    val appearanceRepository = AppearanceRepository(appContext)
    val ipLocationRepository = IpLocationRepository(appContext)
    val hostRepository = HostRepository(HostDao(store), secretStore)
    val keyRepository = KeyRepository(SshKeyDao(store), secretStore)
    val sessionManager = SshSessionManager(appContext, hostRepository, keyRepository, secretStore)
    val serverMonitor = ServerMonitor(hostRepository, keyRepository)
}
