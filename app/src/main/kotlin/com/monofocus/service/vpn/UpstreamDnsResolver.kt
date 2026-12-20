package com.monofocus.service.vpn

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.monofocus.core.policy.DnsPacketCodec
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress

class UpstreamDnsResolver(
    context: Context,
) {
    private val connectivity = context.applicationContext.getSystemService(ConnectivityManager::class.java)

    data class Upstreams(val network: Network, val addresses: List<InetAddress>)

    // MonoFocus excludes its own UID from the VPN. Use only DNS configured on
    // the underlying network, including during Wi-Fi/mobile transitions.
    fun resolveFor(ipVersion: DnsPacketCodec.IpVersion): Upstreams? = runCatching {
        val cm = connectivity ?: return@runCatching null
        val network = cm.activeNetwork ?: return@runCatching null
        val capabilities = cm.getNetworkCapabilities(network) ?: return@runCatching null
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)) return@runCatching null
        val servers = cm.getLinkProperties(network)?.dnsServers.orEmpty()
        Upstreams(network, selectServers(servers, ipVersion))
    }.getOrNull()

    companion object {
        const val VIRTUAL_DNS_IPV4 = "10.111.222.2"
        const val VIRTUAL_DNS_IPV6 = "fd00:1111:2222::2"

        // Comparing addresses instead of hostAddress strings also excludes the
        // expanded or scoped spelling of the IPv6 virtual server.
        private val virtualServers = setOf(
            InetAddress.getByName(VIRTUAL_DNS_IPV4),
            InetAddress.getByName(VIRTUAL_DNS_IPV6),
        )

        internal fun selectServers(
            servers: List<InetAddress>,
            ipVersion: DnsPacketCodec.IpVersion,
        ): List<InetAddress> {
            val usable = servers.distinct().filterNot {
                it in virtualServers || it.isAnyLocalAddress || it.isMulticastAddress || it.isLoopbackAddress
            }
            val (preferred, other) = usable.partition {
                when (ipVersion) {
                    DnsPacketCodec.IpVersion.IPV4 -> it is Inet4Address
                    DnsPacketCodec.IpVersion.IPV6 -> it is Inet6Address
                }
            }
            return preferred + other
        }
    }
}
