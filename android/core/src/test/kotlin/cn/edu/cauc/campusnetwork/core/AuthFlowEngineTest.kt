package cn.edu.cauc.campusnetwork.core

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthFlowEngineTest {
    @Test
    fun `skips portal when already dual-stack online`() = runTest {
        val quota = CampusQuota(accountID = "240340103", balanceYuan = 25.98, remainingKB = 53_227_520L)
        val events = mutableListOf<FlowEvent>()

        runNetworkFlow(
            authenticate = true,
            profile = null,
            services = FlowServices(
                check = { ConnectivityStatus(ipv4 = true, ipv6 = true) },
                fetchQuota = { PortalQueryResult.Online(quota) },
                attemptSilentLogin = { SilentLoginResult(ok = false, message = "unused") },
                triggerIPv6Nudge = {},
            ),
            publish = { events.add(it) },
        )

        assertEquals(1, events.size)
        assertTrue(events[0].done)
        assertFalse(events[0].openPortal)
        assertTrue(events[0].closePortal)
        assertEquals(PortalQueryResult.Online(quota), events[0].portalResult)
    }

    @Test
    fun `silent login succeeds without opening portal`() = runTest {
        val quota = CampusQuota(accountID = "240340103", balanceYuan = 18.0, remainingKB = 5_000_000L)
        val profile = AccountProfile(
            id = "p1",
            label = "默认",
            username = "240340103",
            password = "secret",
            preferSilentLogin = true,
        )
        val events = mutableListOf<FlowEvent>()
        var checkCalls = 0

        runNetworkFlow(
            authenticate = true,
            profile = profile,
            services = FlowServices(
                check = {
                    if (checkCalls++ == 0) ConnectivityStatus(ipv4 = false, ipv6 = false)
                    else ConnectivityStatus(ipv4 = true, ipv6 = true)
                },
                fetchQuota = { PortalQueryResult.Online(quota) },
                attemptSilentLogin = { SilentLoginResult(ok = true, message = "ok", via = "drcom") },
                triggerIPv6Nudge = {},
            ),
            publish = { events.add(it) },
        )

        assertTrue(events.none { it.openPortal })
        assertTrue(events.last().done)
        assertTrue(events.last().closePortal)
        assertEquals(ConnectivityStatus(ipv4 = true, ipv6 = true), events.last().status)
    }

    @Test
    fun `falls back to webview when silent login fails and triggers IPv6 nudge once`() = runTest {
        val profile = AccountProfile(
            id = "p1",
            label = "默认",
            username = "240340103",
            password = "secret",
            preferSilentLogin = true,
        )
        val sequence = listOf(
            ConnectivityStatus(ipv4 = false, ipv6 = false),
            ConnectivityStatus(ipv4 = true, ipv6 = false),
            ConnectivityStatus(ipv4 = true, ipv6 = false),
            ConnectivityStatus(ipv4 = true, ipv6 = true),
        )
        var idx = 0
        val fallbacks = mutableListOf<Boolean>()
        var nudges = 0
        val events = mutableListOf<FlowEvent>()

        runNetworkFlow(
            authenticate = true,
            profile = profile,
            services = FlowServices(
                check = { fallback ->
                    fallbacks.add(fallback)
                    sequence[minOf(idx++, sequence.lastIndex)]
                },
                fetchQuota = { PortalQueryResult.Offline },
                attemptSilentLogin = { SilentLoginResult(ok = false, message = "need web", via = "drcom") },
                triggerIPv6Nudge = { nudges++ },
                pollIntervalMillis = 1L,
                timeoutMillis = 2000L,
            ),
            publish = { events.add(it) },
        )

        assertEquals(1, events.count { it.openPortal })
        assertEquals(1, events.count { it.triggerIPv6 })
        assertEquals(1, nudges)
        assertEquals(listOf(false, false, true, true), fallbacks)
        assertTrue(events.last().done)
        assertTrue(events.last().closePortal)
    }
}
