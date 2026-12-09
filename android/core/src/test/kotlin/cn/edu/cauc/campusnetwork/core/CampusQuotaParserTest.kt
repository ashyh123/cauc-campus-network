package cn.edu.cauc.campusnetwork.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusQuotaParserTest {
    @Test
    fun `parses real CAUC dr1002 payload with duplicate key and missing trailing parenthesis`() {
        val raw =
            """ dr1002({"result":1,"time":33287,"flow":212418672,"fsele":1,"fee":259800,"m46":0,"v46ip":"10.11.23.118","myv6ip":"","oltime":4294967295,"olflow":53227520,"lip":"10.11.23.118","stime":"2026-11-21 19:47:48","etime":"2026-11-21 20:17:54","uid":"240340103","v6af":185273559,"v6df":148855911,"v46m":4,"v4ip":"10.11.23.118","v6ip":"2001:da8:a012:389:6870:3ade:a231:9de7","AC":"240340103","ss5":"10.11.23.118","ss6":"192.168.100.200","vid":0,"ss1":"00900bcd21d4","ss4":"000000000000","cvid":0,"pvid":0,"hotel":0,"aolno":15701,"eport":-1,"eclass":1,"zxopt":1,"NID":"?????","olno":1,"udate":"","olmac":"e69965b71f36","ollm":10,"olm1":"00000014","olm2":"4210","olm3":0,"olmm":1,"olm5":0,"gid":4,"ispid":0,"opip":"0.0.0.0","olno":1,"olip":"10.11.228.5","oaf":2855202,"oat":25636,"actM":1,"actt":9833,"actdf":2766037,"actuf":0,"act6df":76535,"act6uf":10112,"allfm":1,"d1":0,"u1":0,"d2":0,"u2":0,"o1":0,"nd1":11064151,"nu1":2875006,"nd2":306143,"nu2":40448,"no1":0}"""

        val parsed = CampusQuotaParser.parse(raw.toByteArray(Charsets.UTF_8))
        assertTrue(parsed is PortalQueryResult.Online)
        val quota = (parsed as PortalQueryResult.Online).quota

        assertEquals("240340103", quota.accountID)
        assertEquals(25.98, quota.balanceYuan!!, 0.001)
        assertEquals("¥25.98", quota.balanceText)
        assertEquals(53_227_520L, quota.remainingKB)
        assertFalse(quota.isUnlimitedFlow)
        assertEquals("50.76 GB", quota.remainingText)
        assertEquals(212_418_672L, quota.usedKB)
        assertEquals("202.58 GB", quota.usedText)
        assertEquals(185_273_559L, quota.ipv6UsedKB)
        assertEquals("176.69 GB", quota.ipv6UsedText)
        assertEquals("10.11.23.118", quota.ipv4Address)
        assertEquals("2001:da8:a012:389:6870:3ade:a231:9de7", quota.ipv6Address)
    }

    @Test
    fun `survives raw GBK bytes inside NID field`() {
        val prefix = "dr1002({\"result\":1,\"uid\":\"240340103\",\"fee\":125055,\"olflow\":1048576,\"NID\":\"".toByteArray(Charsets.UTF_8)
        val gbkBytes = byteArrayOf(0xD5.toByte(), 0xC5.toByte(), 0xC8.toByte(), 0xFD.toByte())
        val suffix = """"});""".toByteArray(Charsets.UTF_8)

        val parsed = CampusQuotaParser.parse(prefix + gbkBytes + suffix)
        assertTrue(parsed is PortalQueryResult.Online)
        val quota = (parsed as PortalQueryResult.Online).quota

        assertEquals("240340103", quota.accountID)
        assertEquals("¥12.50", quota.balanceText)
        assertEquals("1.00 GB", quota.remainingText)
    }

    @Test
    fun `parses offline status and unlimited flow`() {
        val offline = CampusQuotaParser.parse("""dr1002({"result":0,"v46ip":"10.11.23.118"});""".toByteArray())
        assertEquals(PortalQueryResult.Offline, offline)

        val unlimited = CampusQuotaParser.parse(
            """dr1002({"result":1,"uid":"240340103","fee":50000,"olflow":4294967295});""".toByteArray()
        )
        val quota = (unlimited as PortalQueryResult.Online).quota
        assertTrue(quota.isUnlimitedFlow)
        assertNull(quota.remainingKB)
        assertEquals("不限量", quota.remainingText)
        assertEquals("¥5.00", quota.balanceText)
    }

    @Test
    fun `parses silent login JSONP responses and rejects malformed payloads`() {
        val ok = CampusQuotaParser.parseLoginResult(
            """dr1003({"result":1,"msg":"登录成功"})""".toByteArray(),
            via = "drcom",
        )
        assertTrue(ok.ok)
        assertEquals("登录成功", ok.message)

        val fail = CampusQuotaParser.parseLoginResult(
            """dr1003({"result":0,"msg":"账号或密码错误"})""".toByteArray(),
            via = "drcom",
        )
        assertFalse(fail.ok)
        assertEquals("账号或密码错误", fail.message)

        assertNull(CampusQuotaParser.parse("<html>not json</html>".toByteArray()))
        assertNull(CampusQuotaParser.parse(ByteArray(0)))
    }

    @Test
    fun `formats traffic units and currency`() {
        assertEquals("512 KB", CampusQuota.formatTraffic(512L))
        assertEquals("2.0 MB", CampusQuota.formatTraffic(2048L))
        assertEquals("1.50 GB", CampusQuota.formatTraffic(1_572_864L))
        assertEquals("¥12.50", CampusQuota.formatCurrency(12.5))
    }
}
