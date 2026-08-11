package jinyi.ssh.com.data.repo

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/** Geographic label for a host, e.g. `中国 广东 佛山`. */
data class IpLocation(val region: String)

/**
 * Looks host addresses up against ip.netart.cn and remembers the answer on disk.
 *
 * Results barely ever change, so a hit is served from memory and the network is touched at most
 * once per host per [CACHE_TTL_MS].
 */
class IpLocationRepository(context: Context) {
    private val cacheFile = File(context.applicationContext.filesDir, "ip-location-cache.json")
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioLock = Mutex()

    private val _locations = MutableStateFlow<Map<String, IpLocation>>(emptyMap())
    val locations: StateFlow<Map<String, IpLocation>> = _locations.asStateFlow()

    private val nextAttemptAt = ConcurrentHashMap<String, Long>()
    private val inFlight = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

    init {
        scope.launch { loadCache() }
    }

    /** Fetches the region for [host] unless a fresh answer is already known. Safe to call often. */
    fun lookup(host: String) {
        val key = host.trim()
        if (key.isEmpty()) return
        if (System.currentTimeMillis() < (nextAttemptAt[key] ?: 0L)) return
        if (!inFlight.add(key)) return

        scope.launch {
            val region = runCatching { fetchRegion(key) }.getOrNull()
            nextAttemptAt[key] = System.currentTimeMillis() +
                if (region != null) CACHE_TTL_MS else RETRY_DELAY_MS
            if (region != null) {
                _locations.update { it + (key to IpLocation(region)) }
                saveCache()
            }
            inFlight.remove(key)
        }
    }

    private fun fetchRegion(host: String): String? {
        // The endpoint rejects anything that is not a literal address, so names go through DNS first.
        val address = InetAddress.getByName(host).hostAddress ?: return null
        val connection = (URL("$ENDPOINT$address").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseRegion(JSONObject(body))
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun loadCache() = ioLock.withLock {
        if (!cacheFile.exists()) return@withLock
        runCatching {
            val entries = JSONObject(cacheFile.readText()).optJSONArray("entries") ?: JSONArray()
            val now = System.currentTimeMillis()
            val restored = mutableMapOf<String, IpLocation>()
            for (i in 0 until entries.length()) {
                val entry = entries.getJSONObject(i)
                val host = entry.optString("host")
                val region = entry.optString("region")
                val fetchedAt = entry.optLong("fetchedAt")
                if (host.isBlank() || region.isBlank()) continue
                if (now - fetchedAt >= CACHE_TTL_MS) continue
                restored[host] = IpLocation(region)
                nextAttemptAt[host] = fetchedAt + CACHE_TTL_MS
            }
            _locations.update { restored + it }
        }
    }

    private suspend fun saveCache() = ioLock.withLock {
        runCatching {
            val now = System.currentTimeMillis()
            val entries = JSONArray()
            _locations.value.forEach { (host, location) ->
                entries.put(
                    JSONObject()
                        .put("host", host)
                        .put("region", location.region)
                        // Persisting the deadline instead would drift if the TTL constant changes.
                        .put("fetchedAt", (nextAttemptAt[host] ?: now) - CACHE_TTL_MS)
                )
            }
            cacheFile.writeText(JSONObject().put("entries", entries).toString())
        }
    }

    companion object {
        private const val ENDPOINT = "https://ip.netart.cn/"
        private const val TIMEOUT_MS = 8_000
        private const val CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000
        private const val RETRY_DELAY_MS = 5L * 60 * 1000

        /** Country plus at most two administrative levels; anything longer crowds the list row. */
        private const val MAX_PARTS = 3

        /**
         * Condenses the response into a short label. `geo_cn` carries tidier names for domestic
         * addresses, so it wins over the generic `subdivision`/`city` fields when present.
         */
        fun parseRegion(json: JSONObject): String? {
            val parts = mutableListOf<String>()
            json.optJSONObject("country")?.optString("name")
                ?.takeIf { it.isNotBlank() }
                ?.let { parts += it }

            val locality = mutableListOf<String>()
            val division = json.optJSONObject("geo_cn")
                ?.optJSONObject("division")
                ?.optJSONArray("short")
            if (division != null) {
                for (i in 0 until division.length()) {
                    division.optString(i).takeIf { it.isNotBlank() }?.let { locality += it }
                }
            } else {
                for (field in listOf("subdivision", "city", "area")) {
                    json.optString(field).takeIf { it.isNotBlank() }?.let { locality += it }
                }
            }

            for (candidate in locality) {
                if (parts.size >= MAX_PARTS) break
                // "东京" and "东京都" are the same place spelled two ways; keep only the first.
                if (parts.none { it.contains(candidate) || candidate.contains(it) }) {
                    parts += candidate
                }
            }
            return parts.joinToString(" ").ifBlank { null }
        }
    }
}
