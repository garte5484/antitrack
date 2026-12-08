package ru.tapps.trackerblocker.stable

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class TunnelDnsTest {

    private fun ip(value: String): String = InetAddress.getByName(value).hostAddress!!

    @Test
    fun systemServersAddFallbackAndSkipUnusableAddresses() {
        val servers = TunnelDns.servers(
            provider = DnsProviders.byId(DnsProviders.SYSTEM_ID),
            systemDns = listOf("192.168.0.1", "fe80::1%wlan0", "0.0.0.0"),
            customDns = emptyList(),
            fallback = "77.88.8.8"
        )

        assertEquals(listOf("192.168.0.1", "77.88.8.8"), servers)
    }

    @Test
    fun providerServersPreferIpv4() {
        val servers = TunnelDns.servers(
            provider = DnsProviders.byId("adguard"),
            systemDns = emptyList(),
            customDns = emptyList(),
            fallback = "77.88.8.8"
        )

        assertEquals(
            listOf(
                ip("94.140.14.14"),
                ip("94.140.15.15"),
                ip("2a00:5a60::ad1:0ff"),
                ip("2a00:5a60::ad2:0ff")
            ),
            servers
        )
    }

    @Test
    fun customServersFallBackWhenNothingValid() {
        val servers = TunnelDns.servers(
            provider = DnsProviders.byId(DnsProviders.CUSTOM_ID),
            systemDns = emptyList(),
            customDns = listOf("300.1.1.1", "localhost"),
            fallback = "77.88.8.8"
        )

        assertEquals(listOf("77.88.8.8"), servers)
    }

    @Test
    fun customServersAreFiltered() {
        val servers = TunnelDns.servers(
            provider = DnsProviders.byId(DnsProviders.CUSTOM_ID),
            systemDns = emptyList(),
            customDns = listOf("1.1.1.1", "127.0.0.1", "8.8.8.8"),
            fallback = "77.88.8.8"
        )

        assertEquals(listOf("1.1.1.1", "8.8.8.8"), servers)
    }

    @Test
    fun normalizeRejectsUnusableAddresses() {
        assertNull(TunnelDns.normalize("0.0.0.0"))
        assertNull(TunnelDns.normalize("127.0.0.1"))
        assertNull(TunnelDns.normalize("fe80::1%wlan0"))
        assertNull(TunnelDns.normalize("300.1.1.1"))
        assertNull(TunnelDns.normalize(""))
        assertEquals("192.168.0.1", TunnelDns.normalize("192.168.0.1"))
    }

    @Test
    fun dotIsBlockedOnlyForOurResolverInOpportunisticMode() {
        val dns = setOf(ip("94.140.14.14"))

        assertTrue(
            TunnelDns.shouldBlockDnsOverTls(853, ip("94.140.14.14"), dns, "opportunistic")
        )
        assertFalse(
            TunnelDns.shouldBlockDnsOverTls(853, ip("94.140.14.14"), dns, "hostname")
        )
        assertFalse(
            TunnelDns.shouldBlockDnsOverTls(853, ip("94.140.14.14"), dns, "off")
        )
        assertFalse(
            TunnelDns.shouldBlockDnsOverTls(853, ip("94.140.15.15"), dns, "opportunistic")
        )
        assertFalse(
            TunnelDns.shouldBlockDnsOverTls(53, ip("94.140.14.14"), dns, "opportunistic")
        )
    }
}
