package com.monofocus.core.policy

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.nio.charset.StandardCharsets

class DnsPacketCodecTest {

    @Test
    fun parsesIpv4QueryAndBuildsValidNxDomainResponse() {
        val srcIp = byteArrayOf(10, 0, 0, 2)
        val dstIp = byteArrayOf(10, 0, 0, 1)
        val dnsPayload = buildDnsQueryPayload(
            txId = 0x1A2B,
            flags = 0x0100, // RD=1
            domain = "vt.tiktok.com",
            qType = 1, // A
            qClass = 1, // IN
        )
        val queryPacket = buildIpv4UdpPacket(srcIp, dstIp, 54321, 53, dnsPayload)

        val parsed = DnsPacketCodec.parseTunPacket(queryPacket)
        assertNotNull(parsed)
        parsed!!
        assertEquals(DnsPacketCodec.IpVersion.IPV4, parsed.ipVersion)
        assertArrayEquals(srcIp, parsed.sourceIp)
        assertArrayEquals(dstIp, parsed.destIp)
        assertEquals(54321, parsed.sourcePort)
        assertEquals(53, parsed.destPort)
        assertEquals(0x1A2B, parsed.transactionId)
        assertEquals("vt.tiktok.com", parsed.queryDomain)
        assertEquals(1, parsed.queryType)
        assertEquals(1, parsed.queryClass)

        val response = DnsPacketCodec.buildNxDomainResponse(parsed)
        assertTrue("IPv4 header checksum must be valid", DnsPacketCodec.verifyIpv4HeaderChecksum(response))
        assertTrue("IPv4 UDP checksum must be valid", DnsPacketCodec.verifyUdpChecksum(response))

        // Verify swapped IPs and ports
        assertArrayEquals(dstIp, response.copyOfRange(12, 16))
        assertArrayEquals(srcIp, response.copyOfRange(16, 20))
        assertEquals(53, DnsPacketCodec.readUInt16(response, 20))
        assertEquals(54321, DnsPacketCodec.readUInt16(response, 22))

        // Verify DNS response header
        val dnsStart = 28
        assertEquals(0x1A2B, DnsPacketCodec.readUInt16(response, dnsStart))
        val flags = DnsPacketCodec.readUInt16(response, dnsStart + 2)
        assertEquals(0x8000, flags and 0x8000) // QR=1
        assertEquals(0x0100, flags and 0x0100) // RD preserved
        assertEquals(0x0080, flags and 0x0080) // RA=1
        assertEquals(0x0003, flags and 0x000F) // RCODE=NXDOMAIN (3)
        assertEquals(1, DnsPacketCodec.readUInt16(response, dnsStart + 4)) // QDCOUNT=1
        assertEquals(0, DnsPacketCodec.readUInt16(response, dnsStart + 6)) // ANCOUNT=0
        assertArrayEquals(
            parsed.questionSectionBytes,
            response.copyOfRange(dnsStart + 12, response.size),
        )
    }

    @Test
    fun parsesIpv6QueryAndBuildsValidNxDomainResponse() {
        val srcIp = InetAddress.getByName("fd00::2").address
        val dstIp = InetAddress.getByName("fd00::1").address
        val dnsPayload = buildDnsQueryPayload(
            txId = 0xCAFE,
            flags = 0x0000, // RD=0
            domain = "api.tiktokv.com",
            qType = 28, // AAAA
            qClass = 1,
        )
        val queryPacket = buildIpv6UdpPacket(srcIp, dstIp, 40000, 53, dnsPayload)

        val parsed = DnsPacketCodec.parseTunPacket(queryPacket)
        assertNotNull(parsed)
        parsed!!
        assertEquals(DnsPacketCodec.IpVersion.IPV6, parsed.ipVersion)
        assertEquals("api.tiktokv.com", parsed.queryDomain)
        assertEquals(28, parsed.queryType)

        val response = DnsPacketCodec.buildNxDomainResponse(parsed)
        assertEquals(6, (response[0].toInt() ushr 4) and 0x0F)
        assertTrue("IPv6 UDP checksum must be valid", DnsPacketCodec.verifyUdpChecksum(response))
        assertArrayEquals(dstIp, response.copyOfRange(8, 24))
        assertArrayEquals(srcIp, response.copyOfRange(24, 40))
        assertEquals(53, DnsPacketCodec.readUInt16(response, 40))
        assertEquals(40000, DnsPacketCodec.readUInt16(response, 42))

        val dnsStart = 48
        assertEquals(0xCAFE, DnsPacketCodec.readUInt16(response, dnsStart))
        val flags = DnsPacketCodec.readUInt16(response, dnsStart + 2)
        assertEquals(0x8083, flags) // QR=1, RD=0, RA=1, RCODE=3
    }

    @Test
    fun wrapsArbitraryOddLengthUpstreamPayloadWithValidChecksums() {
        val srcIp = byteArrayOf(10, 0, 0, 2)
        val dstIp = byteArrayOf(10, 0, 0, 1)
        val queryPacket = buildIpv4UdpPacket(
            srcIp,
            dstIp,
            12345,
            53,
            buildDnsQueryPayload(0x4242, 0x0100, "example.com", 1, 1),
        )
        val parsed = DnsPacketCodec.parseTunPacket(queryPacket)!!
        val customPayload = ByteArray(19) { idx -> (idx + 1).toByte() } // odd length

        val wrapped = DnsPacketCodec.wrapUdpResponse(parsed, customPayload)
        assertTrue(DnsPacketCodec.verifyIpv4HeaderChecksum(wrapped))
        assertTrue(DnsPacketCodec.verifyUdpChecksum(wrapped))
        assertArrayEquals(customPayload, wrapped.copyOfRange(28, wrapped.size))
    }

    @Test
    fun rejectsMalformedOrNonDnsPacketsSafely() {
        assertNull(DnsPacketCodec.parseTunPacket(byteArrayOf()))
        assertNull(DnsPacketCodec.parseTunPacket(ByteArray(10)))

        val srcIp = byteArrayOf(10, 0, 0, 2)
        val dstIp = byteArrayOf(10, 0, 0, 1)
        val validDns = buildDnsQueryPayload(0x01, 0x0100, "tiktok.com", 1, 1)

        // Non-53 port when requireDnsPort = true
        val wrongPort = buildIpv4UdpPacket(srcIp, dstIp, 50000, 5353, validDns)
        assertNull(DnsPacketCodec.parseTunPacket(wrongPort, requireDnsPort = true))
        assertNotNull(DnsPacketCodec.parseTunPacket(wrongPort, requireDnsPort = false))

        // TCP packet (protocol = 6)
        val tcpPacket = buildIpv4UdpPacket(srcIp, dstIp, 50000, 53, validDns).apply { this[9] = 6 }
        assertNull(DnsPacketCodec.parseTunPacket(tcpPacket))

        // Fragmented IPv4 packet
        val fragmented = buildIpv4UdpPacket(srcIp, dstIp, 50000, 53, validDns).apply {
            DnsPacketCodec.writeUInt16(this, 6, 0x2000) // MF bit set
        }
        assertNull(DnsPacketCodec.parseTunPacket(fragmented))

        // DNS response (QR=1)
        val responseDns = buildDnsQueryPayload(0x01, 0x8180, "tiktok.com", 1, 1)
        assertNull(DnsPacketCodec.parseTunPacket(buildIpv4UdpPacket(srcIp, dstIp, 50000, 53, responseDns)))

        // Truncated packet
        val validPacket = buildIpv4UdpPacket(srcIp, dstIp, 50000, 53, validDns)
        assertNull(DnsPacketCodec.parseTunPacket(validPacket, length = validPacket.size - 5))

        // Overflowing QNAME label
        val overflowDns = ByteArray(12 + 5)
        DnsPacketCodec.writeUInt16(overflowDns, 4, 1) // QDCOUNT=1
        overflowDns[12] = 50.toByte() // label says 50 bytes, only 4 remain
        assertNull(DnsPacketCodec.parseTunPacket(buildIpv4UdpPacket(srcIp, dstIp, 50000, 53, overflowDns)))

        // Compression pointer in question section
        val pointerDns = ByteArray(12 + 6)
        DnsPacketCodec.writeUInt16(pointerDns, 4, 1)
        pointerDns[12] = 0xC0.toByte()
        pointerDns[13] = 0x0C.toByte()
        assertNull(DnsPacketCodec.parseTunPacket(buildIpv4UdpPacket(srcIp, dstIp, 50000, 53, pointerDns)))
    }

    @Test
    fun requiresSingleStandardQuestionIncludingQnameTerminatorWithinWireLimit() {
        fun parse(domain: String, flags: Int = 0x0100, questions: Int = 1): DnsPacketCodec.ParsedDnsRequest? {
            val query = buildDnsQueryPayload(42, flags, domain, 1, 1).apply {
                DnsPacketCodec.writeUInt16(this, 4, questions)
            }
            return DnsPacketCodec.parseTunPacket(buildIpv4UdpPacket(ByteArray(4), ByteArray(4), 50000, 53, query))
        }

        assertNull(parse("example.org", questions = 2))
        assertNull(parse("example.org", questions = 0))
        assertNull(parse("example.org", flags = 0x2800)) // DNS UPDATE
        val longest = ("a".repeat(63) + ".").repeat(3) + "b".repeat(61)
        assertNotNull(parse(longest))
        assertNull(parse(longest + "b"))
    }

    @Test
    fun upstreamResponseRequiresMatchingIdOpcodeQuestionNameTypeAndClass() {
        val request = DnsPacketCodec.parseTunPacket(
            buildIpv4UdpPacket(ByteArray(4), ByteArray(4), 50000, 53, buildDnsQueryPayload(42, 0x0100, "ExAmple.Org", 1, 1)),
        )!!
        fun accepts(
            id: Int = 42,
            flags: Int = 0x8180,
            domain: String = "example.org",
            type: Int = 1,
            queryClass: Int = 1,
        ) = DnsPacketCodec.isResponseFor(request, buildDnsQueryPayload(id, flags, domain, type, queryClass))

        assertTrue(accepts())
        assertTrue(accepts(flags = 0x8183))
        assertFalse(accepts(id = 43))
        assertFalse(accepts(flags = 0x0100))
        assertFalse(accepts(flags = 0x8980))
        assertFalse(accepts(domain = "example.com"))
        assertFalse(accepts(type = 28))
        assertFalse(accepts(queryClass = 3))
        assertFalse(DnsPacketCodec.isResponseFor(request, ByteArray(0)))
        assertFalse(DnsPacketCodec.isResponseFor(request, DnsPacketCodec.buildNxDomainPayload(request).dropLast(1).toByteArray()))
        assertFalse(DnsPacketCodec.isResponseFor(request, DnsPacketCodec.buildNxDomainPayload(request).apply { this[5] = 2 }))
    }

    @Test
    fun upstreamFailureReturnsServfailForTheOriginalQuestionNotABlock() {
        val request = DnsPacketCodec.parseTunPacket(
            buildIpv6UdpPacket(ByteArray(16), ByteArray(16), 50000, 53, buildDnsQueryPayload(42, 0x0100, "example.org", 28, 1)),
        )!!
        val response = DnsPacketCodec.buildServerFailureResponse(request)
        assertTrue(DnsPacketCodec.verifyUdpChecksum(response))
        assertTrue(DnsPacketCodec.isResponseFor(request, response.copyOfRange(48, response.size)))
        assertEquals(0x8182, DnsPacketCodec.readUInt16(response, 50))
    }

    private fun buildDnsQueryPayload(
        txId: Int,
        flags: Int,
        domain: String,
        qType: Int,
        qClass: Int,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        val header = ByteArray(12)
        DnsPacketCodec.writeUInt16(header, 0, txId)
        DnsPacketCodec.writeUInt16(header, 2, flags)
        DnsPacketCodec.writeUInt16(header, 4, 1)
        out.write(header)
        for (label in domain.split(".")) {
            val bytes = label.toByteArray(StandardCharsets.US_ASCII)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        val tail = ByteArray(4)
        DnsPacketCodec.writeUInt16(tail, 0, qType)
        DnsPacketCodec.writeUInt16(tail, 2, qClass)
        out.write(tail)
        return out.toByteArray()
    }

    private fun buildIpv4UdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)
        packet[0] = 0x45.toByte()
        DnsPacketCodec.writeUInt16(packet, 2, totalLen)
        packet[8] = 64.toByte()
        packet[9] = 17.toByte()
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)
        DnsPacketCodec.writeUInt16(packet, 20, srcPort)
        DnsPacketCodec.writeUInt16(packet, 22, dstPort)
        DnsPacketCodec.writeUInt16(packet, 24, udpLen)
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }

    private fun buildIpv6UdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val udpLen = 8 + payload.size
        val packet = ByteArray(40 + udpLen)
        packet[0] = 0x60.toByte()
        DnsPacketCodec.writeUInt16(packet, 4, udpLen)
        packet[6] = 17.toByte()
        packet[7] = 64.toByte()
        System.arraycopy(srcIp, 0, packet, 8, 16)
        System.arraycopy(dstIp, 0, packet, 24, 16)
        DnsPacketCodec.writeUInt16(packet, 40, srcPort)
        DnsPacketCodec.writeUInt16(packet, 42, dstPort)
        DnsPacketCodec.writeUInt16(packet, 44, udpLen)
        System.arraycopy(payload, 0, packet, 48, payload.size)
        return packet
    }
}
