package cn.edu.cauc.campusnetwork.core

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class ConnectivityProberTest {
    @Test
    fun `probes matching IPv4 family and rejects HTTP redirects`() = runTest {
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val port = server.localPort
        val worker = thread(isDaemon = true) {
            while (!server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                runCatching {
                    client.use { socket ->
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                        val firstLine = reader.readLine().orEmpty()
                        val response = if (firstLine.contains(" /portal ")) {
                            "HTTP/1.1 302 Found\r\nLocation: /ok\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        } else {
                            "HTTP/1.1 204 No Content\r\nConnection: close\r\n\r\n"
                        }
                        socket.getOutputStream().apply {
                            write(response.toByteArray(Charsets.US_ASCII))
                            flush()
                        }
                    }
                }
            }
        }

        try {
            val prober = ConnectivityProber(timeoutMillis = 800)
            assertTrue(prober.probeSingle(IpFamily.IPV4, "http://127.0.0.1:$port/ok"))
            assertFalse(prober.probeSingle(IpFamily.IPV6, "http://127.0.0.1:$port/ok"))
            assertFalse(prober.probeSingle(IpFamily.IPV4, "http://127.0.0.1:$port/portal"))
        } finally {
            server.close()
            worker.join(500)
        }
    }
}
