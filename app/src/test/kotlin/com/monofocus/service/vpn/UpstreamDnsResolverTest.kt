package com.monofocus.service.vpn

import com.monofocus.core.policy.DnsPacketCodec.IpVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class UpstreamDnsResolverTest {
    @Test
    fun excludesBothVirtualServersAndDoesNotSubstitutePublicDns() {
        val servers = listOf(
            "10.111.222.2",
            "fd00:1111:2222:0:0:0:0:2",
            "127.0.0.1",
            "::",
            "224.0.0.1",
        ).map(InetAddress::getByName)
        for (family in IpVersion.entries) {
            assertTrue(UpstreamDnsResolver.selectServers(servers, family).isEmpty())
            assertTrue(UpstreamDnsResolver.selectServers(emptyList(), family).isEmpty())
        }
    }

    @Test
    fun prioritizesSameFamilyWithoutLosingOtherNetworkResolvers() {
        val v4 = InetAddress.getByName("192.0.2.1")
        val v6 = InetAddress.getByName("2001:db8::2")
        val servers = listOf(v4, v6, v4)
        assertEquals(listOf(v6, v4), UpstreamDnsResolver.selectServers(servers, IpVersion.IPV6))
        assertEquals(listOf(v4, v6), UpstreamDnsResolver.selectServers(servers, IpVersion.IPV4))
        assertEquals(listOf(v4), UpstreamDnsResolver.selectServers(listOf(v4), IpVersion.IPV6))
    }
}
