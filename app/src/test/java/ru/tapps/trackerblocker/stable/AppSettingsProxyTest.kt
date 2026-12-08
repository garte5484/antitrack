package ru.tapps.trackerblocker.stable

import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsProxyTest {

    @Test
    fun normalizeProxyHost_trimsAndStripsScheme() {
        assertEquals("vps.example.com", AppSettings.normalizeProxyHost("  vps.example.com  "))
        assertEquals("vps.example.com", AppSettings.normalizeProxyHost("socks5://vps.example.com"))
        assertEquals("vps.example.com", AppSettings.normalizeProxyHost("socks://vps.example.com/"))
        assertEquals("1.2.3.4", AppSettings.normalizeProxyHost("socks5://1.2.3.4/"))
    }

    @Test
    fun normalizeProxyHost_keepsIpv6Literal() {
        assertEquals("2001:db8::1", AppSettings.normalizeProxyHost("[2001:db8::1]"))
    }

    @Test
    fun normalizeProxyHost_doesNotTouchPlainHost() {
        assertEquals("10.0.0.1", AppSettings.normalizeProxyHost("10.0.0.1"))
    }
}
