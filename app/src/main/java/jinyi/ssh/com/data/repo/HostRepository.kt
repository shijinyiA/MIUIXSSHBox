package jinyi.ssh.com.data.repo

import jinyi.ssh.com.data.db.HostDao
import jinyi.ssh.com.data.db.HostEntity
import jinyi.ssh.com.data.model.AuthType
import jinyi.ssh.com.data.model.HostProfile
import jinyi.ssh.com.data.secure.SecretStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HostRepository(
    private val dao: HostDao,
    private val secrets: SecretStore
) {
    fun observeHosts(): Flow<List<HostProfile>> = dao.observeAll().map { list ->
        list.map { it.toProfile(includePassword = false) }
    }

    suspend fun getHost(id: Long, includeSecrets: Boolean = true): HostProfile? {
        return dao.getById(id)?.toProfile(includePassword = includeSecrets)
    }

    suspend fun save(profile: HostProfile): Long {
        val existing = if (profile.id != 0L) dao.getById(profile.id) else null
        val passwordKey = when {
            profile.authType == AuthType.PASSWORD && !profile.password.isNullOrEmpty() -> {
                secrets.putSecret(profile.password, existing?.passwordSecretKey)
            }
            profile.authType != AuthType.PASSWORD -> {
                secrets.removeSecret(existing?.passwordSecretKey)
                null
            }
            else -> existing?.passwordSecretKey
        }
        val cleanHost = profile.host.trim()
        val entity = HostEntity(
            id = profile.id,
            name = profile.name.trim().ifBlank { cleanHost },
            host = cleanHost,
            port = profile.port.coerceIn(1, 65535),
            username = profile.username.trim(),
            authType = profile.authType.name,
            passwordSecretKey = passwordKey,
            keyId = if (profile.authType == AuthType.PRIVATE_KEY) profile.keyId else null,
            note = profile.note.trim(),
            lastConnectedAt = profile.lastConnectedAt ?: existing?.lastConnectedAt
        )
        return if (entity.id == 0L) {
            dao.upsert(entity)
        } else {
            dao.update(entity)
            entity.id
        }
    }

    suspend fun delete(id: Long) {
        val existing = dao.getById(id)
        secrets.removeSecret(existing?.passwordSecretKey)
        dao.delete(id)
    }

    suspend fun touchConnected(id: Long) {
        val existing = dao.getById(id) ?: return
        dao.update(existing.copy(lastConnectedAt = System.currentTimeMillis()))
    }

    private fun HostEntity.toProfile(includePassword: Boolean): HostProfile {
        return HostProfile(
            id = id,
            name = name,
            host = host,
            port = port,
            username = username,
            authType = runCatching { AuthType.valueOf(authType) }.getOrDefault(AuthType.PASSWORD),
            password = if (includePassword) secrets.getSecret(passwordSecretKey) else null,
            keyId = keyId,
            note = note,
            lastConnectedAt = lastConnectedAt
        )
    }
}
