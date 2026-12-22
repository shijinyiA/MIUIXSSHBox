package jinyi.ssh.com.data.db

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class HostEntity(
    val id: Long = 0,
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val authType: String,
    val passwordSecretKey: String? = null,
    val keyId: Long? = null,
    val note: String = "",
    val lastConnectedAt: Long? = null
)

data class SshKeyEntity(
    val id: Long = 0,
    val name: String,
    val publicKey: String,
    val privateKeySecretKey: String,
    val passphraseSecretKey: String? = null,
    val fingerprint: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Lightweight JSON persistence with off-main-thread loading and atomic disk writes.
 */
class LocalJsonStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "sshbox-data.json")
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val hostsFlow = MutableStateFlow<List<HostEntity>>(emptyList())
    private val keysFlow = MutableStateFlow<List<SshKeyEntity>>(emptyList())
    private var nextHostId = 1L
    private var nextKeyId = 1L

    @Volatile
    private var loaded = false

    private val initJob: Job = ioScope.launch {
        mutex.withLock {
            loadLocked()
            loaded = true
        }
    }

    fun observeHosts(): Flow<List<HostEntity>> = hostsFlow.asStateFlow()
    fun observeKeys(): Flow<List<SshKeyEntity>> = keysFlow.asStateFlow()

    private suspend fun ensureLoaded() {
        if (!loaded) {
            initJob.join()
        }
    }

    suspend fun getHost(id: Long): HostEntity? {
        ensureLoaded()
        return mutex.withLock {
            hostsFlow.value.firstOrNull { it.id == id }
        }
    }

    suspend fun getKey(id: Long): SshKeyEntity? {
        ensureLoaded()
        return mutex.withLock {
            keysFlow.value.firstOrNull { it.id == id }
        }
    }

    suspend fun upsertHost(entity: HostEntity): Long {
        ensureLoaded()
        return mutex.withLock {
            val list = hostsFlow.value.toMutableList()
            val id = if (entity.id == 0L) nextHostId++ else entity.id
            val saved = entity.copy(id = id)
            val index = list.indexOfFirst { it.id == id }
            if (index >= 0) list[index] = saved else list.add(saved)
            hostsFlow.value = list.sortedBy { it.name.lowercase() }
            persistLocked()
            id
        }
    }

    suspend fun deleteHost(id: Long) {
        ensureLoaded()
        mutex.withLock {
            hostsFlow.value = hostsFlow.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    suspend fun upsertKey(entity: SshKeyEntity): Long {
        ensureLoaded()
        return mutex.withLock {
            val list = keysFlow.value.toMutableList()
            val id = if (entity.id == 0L) nextKeyId++ else entity.id
            val saved = entity.copy(id = id)
            val index = list.indexOfFirst { it.id == id }
            if (index >= 0) list[index] = saved else list.add(saved)
            keysFlow.value = list.sortedBy { it.name.lowercase() }
            persistLocked()
            id
        }
    }

    suspend fun deleteKey(id: Long) {
        ensureLoaded()
        mutex.withLock {
            keysFlow.value = keysFlow.value.filterNot { it.id == id }
            persistLocked()
        }
    }

    private fun loadLocked() {
        if (!file.exists()) return
        runCatching {
            val root = JSONObject(file.readText())
            nextHostId = root.optLong("nextHostId", 1L)
            nextKeyId = root.optLong("nextKeyId", 1L)
            val hosts = mutableListOf<HostEntity>()
            val hostArr = root.optJSONArray("hosts") ?: JSONArray()
            for (i in 0 until hostArr.length()) {
                val o = hostArr.getJSONObject(i)
                hosts += HostEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    host = o.getString("host"),
                    port = o.optInt("port", 22),
                    username = o.getString("username"),
                    authType = o.getString("authType"),
                    passwordSecretKey = o.optStringOrNull("passwordSecretKey"),
                    keyId = if (o.has("keyId") && !o.isNull("keyId")) o.getLong("keyId") else null,
                    note = o.optString("note", ""),
                    lastConnectedAt = if (o.has("lastConnectedAt") && !o.isNull("lastConnectedAt")) o.getLong("lastConnectedAt") else null
                )
            }
            val keys = mutableListOf<SshKeyEntity>()
            val keyArr = root.optJSONArray("keys") ?: JSONArray()
            for (i in 0 until keyArr.length()) {
                val o = keyArr.getJSONObject(i)
                keys += SshKeyEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    publicKey = o.getString("publicKey"),
                    privateKeySecretKey = o.getString("privateKeySecretKey"),
                    passphraseSecretKey = o.optStringOrNull("passphraseSecretKey"),
                    fingerprint = o.getString("fingerprint"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
            hostsFlow.value = hosts.sortedBy { it.name.lowercase() }
            keysFlow.value = keys.sortedBy { it.name.lowercase() }
            if (hosts.isNotEmpty()) nextHostId = maxOf(nextHostId, hosts.maxOf { it.id } + 1)
            if (keys.isNotEmpty()) nextKeyId = maxOf(nextKeyId, keys.maxOf { it.id } + 1)
        }.onFailure {
            Log.w(TAG, "Failed to load store from ${file.name}", it)
        }
    }

    private suspend fun persistLocked() = withContext(Dispatchers.IO) {
        val hostArr = JSONArray()
        hostsFlow.value.forEach { h ->
            hostArr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("name", h.name)
                    .put("host", h.host)
                    .put("port", h.port)
                    .put("username", h.username)
                    .put("authType", h.authType)
                    .put("passwordSecretKey", h.passwordSecretKey)
                    .put("keyId", h.keyId)
                    .put("note", h.note)
                    .put("lastConnectedAt", h.lastConnectedAt)
            )
        }
        val keyArr = JSONArray()
        keysFlow.value.forEach { k ->
            keyArr.put(
                JSONObject()
                    .put("id", k.id)
                    .put("name", k.name)
                    .put("publicKey", k.publicKey)
                    .put("privateKeySecretKey", k.privateKeySecretKey)
                    .put("passphraseSecretKey", k.passphraseSecretKey)
                    .put("fingerprint", k.fingerprint)
                    .put("createdAt", k.createdAt)
            )
        }
        val root = JSONObject()
            .put("nextHostId", nextHostId)
            .put("nextKeyId", nextKeyId)
            .put("hosts", hostArr)
            .put("keys", keyArr)
        writeFileAtomically(file, root.toString())
    }

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (has(key) && !isNull(key)) getString(key) else null

    companion object {
        private const val TAG = "LocalJsonStore"

        internal fun writeFileAtomically(target: File, content: String) {
            val parent = target.parentFile
            if (parent != null && !parent.exists()) parent.mkdirs()
            val tmp = File(parent, "${target.name}.tmp")
            runCatching {
                tmp.writeText(content)
                try {
                    Files.move(
                        tmp.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: Exception) {
                    Files.move(
                        tmp.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                }
            }.onFailure {
                tmp.delete()
                Log.w(TAG, "Failed to persist ${target.name}", it)
            }
        }
    }
}

// Keep Dao-shaped APIs so repositories stay clean and decoupled.
class HostDao(private val store: LocalJsonStore) {
    fun observeAll(): Flow<List<HostEntity>> = store.observeHosts()
    suspend fun getById(id: Long): HostEntity? = store.getHost(id)
    suspend fun upsert(entity: HostEntity): Long = store.upsertHost(entity)
    suspend fun update(entity: HostEntity) { store.upsertHost(entity) }
    suspend fun delete(id: Long) = store.deleteHost(id)
}

class SshKeyDao(private val store: LocalJsonStore) {
    fun observeAll(): Flow<List<SshKeyEntity>> = store.observeKeys()
    suspend fun getById(id: Long): SshKeyEntity? = store.getKey(id)
    suspend fun upsert(entity: SshKeyEntity): Long = store.upsertKey(entity)
    suspend fun delete(id: Long) = store.deleteKey(id)
}
