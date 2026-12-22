package jinyi.ssh.com

import jinyi.ssh.com.data.repo.IpLocationRepository
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetAddress

class IpLocationTest {
    @Test
    fun classifiesLocalAndPrivateAddressesWithoutNetwork() {
        assertEquals("本机", IpLocationRepository.classifyLocalAddress(InetAddress.getByName("127.0.0.1")))
        assertEquals("局域网", IpLocationRepository.classifyLocalAddress(InetAddress.getByName("192.168.1.10")))
        assertEquals("局域网", IpLocationRepository.classifyLocalAddress(InetAddress.getByName("10.0.0.1")))
        assertEquals("局域网", IpLocationRepository.classifyLocalAddress(InetAddress.getByName("100.64.0.1")))
        assertEquals("局域网", IpLocationRepository.classifyLocalAddress(InetAddress.getByName("fd00::1")))
        assertNull(IpLocationRepository.classifyLocalAddress(InetAddress.getByName("8.8.8.8")))
    }

    @Test
    fun parsesDomesticGeoCnAndDeduplicatesForeignNames() {
        val cn = JSONObject()
            .put("country", JSONObject().put("name", "中国"))
            .put(
                "geo_cn",
                JSONObject().put(
                    "division",
                    JSONObject().put("short", JSONArray(listOf("广东", "佛山")))
                )
            )
        assertEquals("中国 广东 佛山", IpLocationRepository.parseRegion(cn))

        val jp = JSONObject()
            .put("country", JSONObject().put("name", "日本"))
            .put("subdivision", "东京都")
            .put("city", "东京")
        assertEquals("日本 东京都", IpLocationRepository.parseRegion(jp))
    }
}
