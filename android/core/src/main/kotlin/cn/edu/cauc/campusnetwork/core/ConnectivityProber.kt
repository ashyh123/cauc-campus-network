package cn.edu.cauc.campusnetwork.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.selects.select
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

enum class IpFamily {
    IPV4,
    IPV6,
}

class ConnectivityProber(
    private val timeoutMillis: Int = 3500,
) {
    suspend fun check(ustcFallback: Boolean): ConnectivityStatus = coroutineScope {
        val v6Targets = if (ustcFallback) {
            CampusEndpoints.PUBLIC_TARGETS + CampusEndpoints.USTC_IPV6_PROBE_URL
        } else {
            CampusEndpoints.PUBLIC_TARGETS
        }

        val v4 = async { probe(IpFamily.IPV4, CampusEndpoints.PUBLIC_TARGETS) }
        val v6 = async { probe(IpFamily.IPV6, v6Targets) }
        ConnectivityStatus(ipv4 = v4.await(), ipv6 = v6.await())
    }

    suspend fun probe(family: IpFamily, targets: List<String>): Boolean {
        if (targets.isEmpty()) return false
        return coroutineScope {
            val jobs = targets.map { target ->
                async { probeSingle(family, target) }
            }
            val remaining = jobs.toMutableList()
            while (remaining.isNotEmpty()) {
                val (finishedJob, result) = select<Pair<kotlinx.coroutines.Deferred<Boolean>, Boolean>> {
                    remaining.forEach { job ->
                        job.onAwait { value -> job to value }
                    }
                }
                if (result) {
                    remaining.forEach { it.cancel() }
                    return@coroutineScope true
                }
                remaining.remove(finishedJob)
            }
            false
        }
    }

    suspend fun probeSingle(family: IpFamily, urlString: String): Boolean = withContext(Dispatchers.IO) {
        val uri = runCatching { URI(urlString) }.getOrNull() ?: return@withContext false
        val scheme = uri.scheme?.lowercase() ?: return@withContext false
        val isHttps = scheme == "https"
        if (!isHttps && scheme != "http") return@withContext false

        val rawHost = uri.host?.trim('[', ']')?.takeIf { it.isNotEmpty() } ?: return@withContext false
        val defaultPort = if (isHttps) 443 else 80
        val port = if (uri.port > 0) uri.port else defaultPort

        val addresses = runCatching { InetAddress.getAllByName(rawHost) }.getOrNull() ?: return@withContext false
        val matchingAddress = addresses.firstOrNull { addr ->
            when (family) {
                IpFamily.IPV4 -> addr is Inet4Address
                IpFamily.IPV6 -> addr is Inet6Address && !isIPv4Mapped(addr)
            }
        } ?: return@withContext false

        val basePath = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val requestTarget = uri.rawQuery?.let { "$basePath?$it" } ?: basePath
        val formattedHost = if (rawHost.contains(":")) "[$rawHost]" else rawHost
        val hostHeader = if (port == defaultPort) formattedHost else "$formattedHost:$port"
        val httpRequest = "GET $requestTarget HTTP/1.1\r\n" +
            "Host: $hostHeader\r\n" +
            "User-Agent: CAUCCampusNetwork-Android/2.0\r\n" +
            "Connection: close\r\n\r\n"

        runCatching {
            val rawSocket = Socket()
            rawSocket.soTimeout = timeoutMillis
            rawSocket.connect(InetSocketAddress(matchingAddress, port), timeoutMillis)

            val socket: Socket = if (isHttps) {
                val sslFactory = SSLSocketFactory.getDefault() as SSLSocketFactory
                val sslSocket = sslFactory.createSocket(rawSocket, rawHost, port, true) as SSLSocket
                val params = sslSocket.sslParameters
                params.endpointIdentificationAlgorithm = "HTTPS"
                if (InetAddress.getByName(rawHost).hostAddress != rawHost || !rawHost.contains(":")) {
                    params.serverNames = listOf(SNIHostName(rawHost))
                }
                sslSocket.sslParameters = params
                sslSocket.soTimeout = timeoutMillis
                sslSocket.startHandshake()
                sslSocket
            } else {
                rawSocket
            }

            socket.use { s ->
                s.getOutputStream().apply {
                    write(httpRequest.toByteArray(Charsets.UTF_8))
                    flush()
                }
                val reader = BufferedReader(InputStreamReader(s.getInputStream(), Charsets.US_ASCII))
                val statusLine = reader.readLine()?.trim() ?: return@runCatching false
                if (!statusLine.startsWith("HTTP/")) return@runCatching false
                val code = statusLine.split(" ").getOrNull(1)?.toIntOrNull() ?: return@runCatching false
                code in 200..299
            }
        }.getOrDefault(false)
    }

    private fun isIPv4Mapped(address: Inet6Address): Boolean {
        val bytes = address.address
        if (bytes.size != 16) return false
        for (i in 0 until 10) {
            if (bytes[i].toInt() != 0) return false
        }
        return bytes[10] == 0xFF.toByte() && bytes[11] == 0xFF.toByte()
    }
}
