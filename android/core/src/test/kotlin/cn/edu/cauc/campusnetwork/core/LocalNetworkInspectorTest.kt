package cn.edu.cauc.campusnetwork.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetAddress

class LocalNetworkInspectorTest {
    @Test
    fun `prefers 2001 da8 CERNET2 address and filters non-global IPv6`() {
        val addrs = listOf(
            InetAddress.getByName("::1"),
            InetAddress.getByName("fe80::1"),
            InetAddress.getByName("fc00::1"),
            InetAddress.getByName("fd12:3456::1"),
            InetAddress.getByAddress("mapped", byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -1, -1, 192.toByte(), 168.toByte(), 1, 1)),
            InetAddress.getByName("2409:8a00::1234"),
            InetAddress.getByName("2001:da8:a012:389:6870:3ade:a231:9de7"),
        )

        assertEquals(
            "2001:da8:a012:389:6870:3ade:a231:9de7",
            LocalNetworkInspector.selectPreferredGlobalIpv6(addrs),
        )
    }

    @Test
    fun `returns null when only link-local or ULA IPv6 exists`() {
        val addrs = listOf(
            InetAddress.getByName("::1"),
            InetAddress.getByName("fe80::abcd"),
            InetAddress.getByName("fd00::1"),
        )

        assertNull(LocalNetworkInspector.selectPreferredGlobalIpv6(addrs))
    }

    @Test
    fun `prefers private LAN IPv4 over public or link-local`() {
        val addrs = listOf(
            InetAddress.getByName("127.0.0.1"),
            InetAddress.getByName("169.254.10.2"),
            InetAddress.getByName("1.1.1.1"),
            InetAddress.getByName("10.11.23.118"),
        )

        assertEquals("10.11.23.118", LocalNetworkInspector.selectPreferredLanIpv4(addrs))
    }
}
