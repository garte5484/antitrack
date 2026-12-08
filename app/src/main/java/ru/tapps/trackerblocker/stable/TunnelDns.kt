package ru.tapps.trackerblocker.stable

import java.net.InetAddress

/**
 * DNS-серверы VPN в режиме полного туннеля.
 *
 * Android разрешает имена через DNS-серверы активной сети. Если VPN не
 * объявит свои DNS-серверы, resolver возьмёт серверы физической сети и
 * запросы уйдут мимо туннеля — фильтр их не увидит. Поэтому в туннеле всегда
 * должен быть хотя бы один адрес.
 *
 * К системному DNS добавляется запасной публичный резолвер: он остаётся
 * доступным при переключении Wi-Fi ↔ мобильный интернет, когда DNS-сервер
 * предыдущей сети может стать недостижимым.
 */
internal object TunnelDns {

    /** Порт DNS over TLS: такие ответы native-стек разобрать не может. */
    const val DNS_TLS_PORT = 853

    /** Значение Settings.Global.private_dns_mode для режима «Авто». */
    const val PRIVATE_DNS_OPPORTUNISTIC = "opportunistic"

    /**
     * Больше четырёх адресов только увеличивают задержку, если первый
     * сервер недоступен. Android умеет несколько DNS-серверов на сеть.
     */
    private const val MAX_SERVERS = 4

    private val IPV4 = Regex("""\d{1,3}(\.\d{1,3}){3}""")
    private val IPV6 = Regex("""[0-9a-fA-F:]+""")

    /**
     * Список DNS-серверов для VpnService.Builder.addDnsServer.
     *
     * @param provider выбранный пользователем DNS;
     * @param systemDns адреса физической сети (нужны только для «Системного»);
     * @param customDns адреса пользовательского сервера;
     * @param fallback запасной резолвер, если ничего не удалось взять.
     */
    fun servers(
        provider: DnsProvider,
        systemDns: List<String>,
        customDns: List<String>,
        fallback: String
    ): List<String> {
        val source = when {
            provider.id == DnsProviders.SYSTEM_ID -> systemDns.take(2) + fallback
            provider.custom -> customDns.ifEmpty { listOf(fallback) }
            else -> provider.ipv4.take(2) + provider.ipv6.take(2)
        }
        val ordered = source
            .mapNotNull(::normalize)
            .distinct()
            .sortedBy { if (it.contains(':')) 1 else 0 }
        return ordered.take(MAX_SERVERS).ifEmpty { listOfNotNull(normalize(fallback)) }
    }

    /**
     * Канонический вид адреса либо `null`, если адрес нельзя использовать как
     * DNS через VPN: не числовой, loopback, any, link-local или multicast.
     *
     * IPv6 со scope (`fe80::1%wlan0`) отбрасывается вместе с link-local:
     * через туннель такой адрес всё равно недостижим.
     */
    fun normalize(value: String): String? {
        val host = value.substringBefore('%').trim()
        if (!isNumeric(host)) return null
        val address = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return null
        if (address.isAnyLocalAddress || address.isLoopbackAddress ||
            address.isLinkLocalAddress || address.isMulticastAddress
        ) {
            return null
        }
        return address.hostAddress
    }

    /**
     * Нужно ли разорвать DoT-соединение к нашему DNS-серверу.
     *
     * В режиме «Частный DNS» → «Авто» Android шифрует запросы к DNS-серверам
     * VPN по TLS (853). Native-стек разбирает только 53, поэтому такие
     * запросы невидимы. Разрыв заставляет resolver откатиться на обычный
     * DNS:53 через туннель.
     *
     * В режиме «Имя хоста» (strict) сервер задан пользователем: его
     * соединения не трогаем, иначе сломаем Private DNS.
     */
    fun shouldBlockDnsOverTls(
        dport: Int,
        daddr: String?,
        dnsServers: Set<String>,
        privateDnsMode: String?
    ): Boolean =
        dport == DNS_TLS_PORT &&
            daddr != null &&
            daddr in dnsServers &&
            privateDnsMode == PRIVATE_DNS_OPPORTUNISTIC

    private fun isNumeric(host: String): Boolean {
        if (host.isEmpty()) return false
        val isIpv4 = IPV4.matches(host) &&
            host.split('.').all { part -> part.toIntOrNull()?.let { it in 0..255 } == true }
        val isIpv6 = host.contains(':') && IPV6.matches(host) &&
            runCatching { InetAddress.getByName(host) }.getOrNull() != null
        return isIpv4 || isIpv6
    }
}
