package com.monofocus.service.vpn

import android.content.Context
import android.net.ConnectivityManager
import com.monofocus.core.policy.DnsPacketCodec
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

class UpstreamDnsResolver(
    context: Context,
    private val excludedAddresses: Set<String> = DEFAULT_EXCLUDED_DNS,
) {
    private val appContext = context.applicationContext

    fun resolveFor(ipVersion: DnsPacketCodec.IpVersion): List<InetAddress> {
        val systemDns = runCatching {
            val cm = appContext.getSystemService(ConnectivityManager::class.java) ?: return@runCatching emptyList()
            val network = cm.activeNetwork ?: return@runCatching emptyList()
            cm.getLinkProperties(network)?.dnsServers.orEmpty()
        }.getOrDefault(emptyList())
            .filter { addr ->
                val host = addr.hostAddress?.substringBefore('%').orEmpty()
                host.isNotEmpty() && host !in excludedAddresses
            }

        val preferred = when (ipVersion) {
            DnsPacketCodec.IpVersion.IPV4 -> systemDns.filterIsInstance<Inet4Address>()
            DnsPacketCodec.IpVersion.IPV6 -> systemDns.filterIsInstance<Inet6Address>()
        }

        val fallback = when (ipVersion) {
            DnsPacketCodec.IpVersion.IPV4 -> FALLBACK_IPV4.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
            DnsPacketCodec.IpVersion.IPV6 -> FALLBACK_IPV6.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
        }

        return (preferred + systemDns + fallback).distinctBy { it.hostAddress }
    }

    companion object {
        const val VIRTUAL_DNS_IPV4 = "10.111.222.2"
        const val VIRTUAL_DNS_IPV6 = "fd00:1111:2222::2"

        private val DEFAULT_EXCLUDED_DNS: Set<String> = setOf(VIRTUAL_DNS_IPV4, VIRTUAL_DNS_IPV6)
        private val FALLBACK_IPV4: List<String> = listOf("1.1.1.1", "8.8.8.8")
        private val FALLBACK_IPV6: List<String> = listOf("2606:4700:4700::1111")
    }
}
