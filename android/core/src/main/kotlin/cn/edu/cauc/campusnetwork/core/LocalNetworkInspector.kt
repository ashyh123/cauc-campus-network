package cn.edu.cauc.campusnetwork.core

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.NetworkInterface

object LocalNetworkInspector {
    fun selectPreferredGlobalIpv6(addresses: Iterable<InetAddress>): String? {
        val candidates = addresses.mapNotNull { addr ->
            val v6 = addr as? Inet6Address ?: return@mapNotNull null
            if (!isUsableGlobalIpv6(v6)) return@mapNotNull null
            v6.hostAddress?.substringBefore('%')?.takeIf { it.isNotEmpty() }
        }
        return candidates.firstOrNull { it.startsWith("2001:da8:", ignoreCase = true) }
            ?: candidates.firstOrNull()
    }

    fun selectPreferredLanIpv4(addresses: Iterable<InetAddress>): String? {
        val candidates = addresses.mapNotNull { addr ->
            val v4 = addr as? Inet4Address ?: return@mapNotNull null
            if (v4.isLoopbackAddress || v4.isLinkLocalAddress || v4.isMulticastAddress || v4.isAnyLocalAddress) {
                return@mapNotNull null
            }
            v4.hostAddress?.takeIf { it.isNotEmpty() }
        }
        return candidates.firstOrNull { isPrivateLanIpv4(it) } ?: candidates.firstOrNull()
    }

    fun findLocalGlobalIpv6(): String? =
        selectPreferredGlobalIpv6(collectActiveInterfaceAddresses())

    fun findLocalLanIpv4(): String? =
        selectPreferredLanIpv4(collectActiveInterfaceAddresses())

    private fun collectActiveInterfaceAddresses(): List<InetAddress> {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
            buildList {
                while (interfaces.hasMoreElements()) {
                    val iface = interfaces.nextElement()
                    val up = runCatching { iface.isUp && !iface.isLoopback }.getOrDefault(false)
                    if (!up) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        add(addrs.nextElement())
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun isUsableGlobalIpv6(addr: Inet6Address): Boolean {
        if (addr.isLoopbackAddress ||
            addr.isLinkLocalAddress ||
            addr.isMulticastAddress ||
            addr.isSiteLocalAddress ||
            addr.isAnyLocalAddress
        ) {
            return false
        }
        val bytes = addr.address
        if (bytes.size != 16) return false

        val isIpv4Mapped = (0 until 10).all { bytes[it].toInt() == 0 } &&
            bytes[10] == 0xFF.toByte() &&
            bytes[11] == 0xFF.toByte()
        if (isIpv4Mapped) return false

        val firstByte = bytes[0].toInt() and 0xFF
        val isUla = (firstByte and 0xFE) == 0xFC
        if (isUla) return false

        // Global unicast 2000::/3
        return (firstByte and 0xE0) == 0x20
    }

    private fun isPrivateLanIpv4(host: String): Boolean {
        if (host.startsWith("10.") || host.startsWith("192.168.")) return true
        if (host.startsWith("172.")) {
            val second = host.split('.').getOrNull(1)?.toIntOrNull() ?: return false
            return second in 16..31
        }
        return false
    }
}
