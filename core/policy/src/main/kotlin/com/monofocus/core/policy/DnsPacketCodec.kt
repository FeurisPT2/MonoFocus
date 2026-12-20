package com.monofocus.core.policy

import java.nio.charset.StandardCharsets

object DnsPacketCodec {
    private const val IPV4_MIN_HEADER_BYTES = 20
    private const val IPV6_HEADER_BYTES = 40
    private const val UDP_HEADER_BYTES = 8
    private const val DNS_HEADER_BYTES = 12
    private const val IP_PROTOCOL_UDP = 17
    private const val DNS_PORT = 53
    private const val MAX_QNAME_LABEL_LENGTH = 63
    private const val MAX_QNAME_TOTAL_LENGTH = 255
    private const val RESPONSE_AND_OPCODE_MASK = 0xF800
    private const val RESPONSE_FLAG = 0x8000
    private const val RCODE_NXDOMAIN = 3
    private const val RCODE_SERVFAIL = 2

    enum class IpVersion {
        IPV4,
        IPV6,
    }

    data class ParsedDnsRequest(
        val ipVersion: IpVersion,
        val sourceIp: ByteArray,
        val destIp: ByteArray,
        val sourcePort: Int,
        val destPort: Int,
        val transactionId: Int,
        val queryDomain: String,
        val queryType: Int,
        val queryClass: Int,
        val questionSectionBytes: ByteArray,
        val dnsFlags: Int,
        val rawDnsPayload: ByteArray,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ParsedDnsRequest) return false
            return ipVersion == other.ipVersion &&
                sourceIp.contentEquals(other.sourceIp) &&
                destIp.contentEquals(other.destIp) &&
                sourcePort == other.sourcePort &&
                destPort == other.destPort &&
                transactionId == other.transactionId &&
                queryDomain == other.queryDomain &&
                queryType == other.queryType &&
                queryClass == other.queryClass &&
                questionSectionBytes.contentEquals(other.questionSectionBytes) &&
                dnsFlags == other.dnsFlags &&
                rawDnsPayload.contentEquals(other.rawDnsPayload)
        }

        override fun hashCode(): Int {
            var result = ipVersion.hashCode()
            result = 31 * result + sourceIp.contentHashCode()
            result = 31 * result + destIp.contentHashCode()
            result = 31 * result + sourcePort
            result = 31 * result + destPort
            result = 31 * result + transactionId
            result = 31 * result + queryDomain.hashCode()
            result = 31 * result + queryType
            result = 31 * result + queryClass
            result = 31 * result + questionSectionBytes.contentHashCode()
            result = 31 * result + dnsFlags
            result = 31 * result + rawDnsPayload.contentHashCode()
            return result
        }
    }

    fun parseTunPacket(
        packet: ByteArray,
        length: Int = packet.size,
        requireDnsPort: Boolean = true,
    ): ParsedDnsRequest? {
        if (length < IPV4_MIN_HEADER_BYTES || length > packet.size) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F

        val ipVersion: IpVersion
        val udpOffset: Int
        val ipPacketEnd: Int
        val sourceIp: ByteArray
        val destIp: ByteArray

        when (version) {
            4 -> {
                val ihlBytes = (packet[0].toInt() and 0x0F) * 4
                if (ihlBytes < IPV4_MIN_HEADER_BYTES || ihlBytes > length) return null
                val totalLength = readUInt16(packet, 2)
                if (totalLength < ihlBytes + UDP_HEADER_BYTES || totalLength > length) return null
                val flagsAndFrag = readUInt16(packet, 6)
                if ((flagsAndFrag and 0x3FFF) != 0) return null
                if ((packet[9].toInt() and 0xFF) != IP_PROTOCOL_UDP) return null
                ipVersion = IpVersion.IPV4
                udpOffset = ihlBytes
                ipPacketEnd = totalLength
                sourceIp = packet.copyOfRange(12, 16)
                destIp = packet.copyOfRange(16, 20)
            }

            6 -> {
                if (length < IPV6_HEADER_BYTES + UDP_HEADER_BYTES) return null
                val payloadLength = readUInt16(packet, 4)
                val totalLength = IPV6_HEADER_BYTES + payloadLength
                if (payloadLength < UDP_HEADER_BYTES || totalLength > length) return null
                if ((packet[6].toInt() and 0xFF) != IP_PROTOCOL_UDP) return null
                ipVersion = IpVersion.IPV6
                udpOffset = IPV6_HEADER_BYTES
                ipPacketEnd = totalLength
                sourceIp = packet.copyOfRange(8, 24)
                destIp = packet.copyOfRange(24, 40)
            }

            else -> return null
        }

        val sourcePort = readUInt16(packet, udpOffset)
        val destPort = readUInt16(packet, udpOffset + 2)
        val udpLength = readUInt16(packet, udpOffset + 4)
        if (requireDnsPort && destPort != DNS_PORT) return null
        if (udpLength < UDP_HEADER_BYTES || udpOffset + udpLength > ipPacketEnd) return null

        val dnsOffset = udpOffset + UDP_HEADER_BYTES
        val dnsLength = udpLength - UDP_HEADER_BYTES
        if (dnsLength < DNS_HEADER_BYTES) return null
        val dnsEnd = dnsOffset + dnsLength

        val transactionId = readUInt16(packet, dnsOffset)
        val dnsFlags = readUInt16(packet, dnsOffset + 2)
        // Only forward a standard query when every question has been checked.
        if ((dnsFlags and RESPONSE_AND_OPCODE_MASK) != 0) return null
        if (readUInt16(packet, dnsOffset + 4) != 1) return null

        val questionStart = dnsOffset + DNS_HEADER_BYTES
        var cursor = questionStart
        val labels = ArrayList<String>()
        var terminated = false

        while (cursor < dnsEnd) {
            val labelLen = packet[cursor].toInt() and 0xFF
            if (labelLen == 0) {
                cursor += 1
                terminated = true
                break
            }
            if ((labelLen and 0xC0) != 0 || labelLen > MAX_QNAME_LABEL_LENGTH) {
                return null
            }
            if (cursor + 1 + labelLen > dnsEnd) return null
            // The terminating zero also counts toward the 255-byte wire limit.
            if ((cursor - questionStart) + 1 + labelLen >= MAX_QNAME_TOTAL_LENGTH) return null
            val label = String(packet, cursor + 1, labelLen, StandardCharsets.US_ASCII)
            labels.add(label)
            cursor += 1 + labelLen
        }

        if (!terminated || cursor + 4 > dnsEnd) return null
        val queryType = readUInt16(packet, cursor)
        val queryClass = readUInt16(packet, cursor + 2)
        val questionEnd = cursor + 4

        return ParsedDnsRequest(
            ipVersion = ipVersion,
            sourceIp = sourceIp,
            destIp = destIp,
            sourcePort = sourcePort,
            destPort = destPort,
            transactionId = transactionId,
            queryDomain = labels.joinToString(".").lowercase(),
            queryType = queryType,
            queryClass = queryClass,
            questionSectionBytes = packet.copyOfRange(questionStart, questionEnd),
            dnsFlags = dnsFlags,
            rawDnsPayload = packet.copyOfRange(dnsOffset, dnsEnd),
        )
    }

    /** Match the reply to the original request before injecting it into the tunnel. */
    fun isResponseFor(request: ParsedDnsRequest, payload: ByteArray): Boolean {
        val question = request.questionSectionBytes
        if (payload.size < DNS_HEADER_BYTES + question.size) return false
        if (readUInt16(payload, 0) != request.transactionId ||
            (readUInt16(payload, 2) and RESPONSE_AND_OPCODE_MASK) != RESPONSE_FLAG ||
            readUInt16(payload, 4) != 1
        ) return false

        // Label length octets are <= 63. Only ASCII letters in QNAME may differ
        // in case. QTYPE and QCLASS are binary and must match byte-for-byte.
        for (index in question.indices) {
            val expected = question[index].toInt()
            val actual = payload[DNS_HEADER_BYTES + index].toInt()
            if (expected == actual) continue
            if (index >= question.size - 4 ||
                (expected or 0x20) !in 'a'.code..'z'.code ||
                (expected xor actual) != 0x20
            ) return false
        }
        return true
    }

    fun buildNxDomainPayload(request: ParsedDnsRequest): ByteArray =
        errorPayload(request, RCODE_NXDOMAIN)

    fun buildServerFailureResponse(request: ParsedDnsRequest): ByteArray =
        wrapUdpResponse(request, errorPayload(request, RCODE_SERVFAIL))

    private fun errorPayload(request: ParsedDnsRequest, rcode: Int): ByteArray {
        val question = request.questionSectionBytes
        val response = ByteArray(DNS_HEADER_BYTES + question.size)
        val rdBit = request.dnsFlags and 0x0100
        val responseFlags = RESPONSE_FLAG or rdBit or 0x0080 or rcode

        writeUInt16(response, 0, request.transactionId)
        writeUInt16(response, 2, responseFlags)
        writeUInt16(response, 4, 1) // QDCOUNT
        writeUInt16(response, 6, 0) // ANCOUNT
        writeUInt16(response, 8, 0) // NSCOUNT
        writeUInt16(response, 10, 0) // ARCOUNT
        System.arraycopy(question, 0, response, DNS_HEADER_BYTES, question.size)
        return response
    }

    fun wrapUdpResponse(
        request: ParsedDnsRequest,
        dnsResponsePayload: ByteArray,
    ): ByteArray {
        val udpLength = UDP_HEADER_BYTES + dnsResponsePayload.size
        val responseSrcIp = request.destIp
        val responseDstIp = request.sourceIp
        val responseSrcPort = request.destPort
        val responseDstPort = request.sourcePort

        return when (request.ipVersion) {
            IpVersion.IPV4 -> {
                require(responseSrcIp.size == 4 && responseDstIp.size == 4) {
                    "IPv4 addresses must be 4 bytes"
                }
                val totalLength = IPV4_MIN_HEADER_BYTES + udpLength
                require(totalLength <= 0xFFFF) { "IPv4 packet exceeds 65535 bytes" }
                val packet = ByteArray(totalLength)

                // IPv4 header
                packet[0] = 0x45.toByte() // Version 4, IHL 5 (20 bytes)
                packet[1] = 0x00
                writeUInt16(packet, 2, totalLength)
                writeUInt16(packet, 4, 0) // Identification
                writeUInt16(packet, 6, 0x4000) // Don't Fragment
                packet[8] = 64.toByte() // TTL
                packet[9] = IP_PROTOCOL_UDP.toByte()
                writeUInt16(packet, 10, 0) // Checksum placeholder
                System.arraycopy(responseSrcIp, 0, packet, 12, 4)
                System.arraycopy(responseDstIp, 0, packet, 16, 4)
                val ipChecksum = onesComplementChecksum(packet, 0, IPV4_MIN_HEADER_BYTES)
                writeUInt16(packet, 10, ipChecksum)

                // UDP header + payload
                val udpOffset = IPV4_MIN_HEADER_BYTES
                writeUInt16(packet, udpOffset, responseSrcPort)
                writeUInt16(packet, udpOffset + 2, responseDstPort)
                writeUInt16(packet, udpOffset + 4, udpLength)
                writeUInt16(packet, udpOffset + 6, 0) // Checksum placeholder
                System.arraycopy(
                    dnsResponsePayload,
                    0,
                    packet,
                    udpOffset + UDP_HEADER_BYTES,
                    dnsResponsePayload.size,
                )
                val udpChecksum = computeUdpChecksum(
                    ipVersion = IpVersion.IPV4,
                    srcIp = responseSrcIp,
                    dstIp = responseDstIp,
                    packet = packet,
                    udpOffset = udpOffset,
                    udpLength = udpLength,
                )
                writeUInt16(packet, udpOffset + 6, if (udpChecksum == 0) 0xFFFF else udpChecksum)
                packet
            }

            IpVersion.IPV6 -> {
                require(responseSrcIp.size == 16 && responseDstIp.size == 16) {
                    "IPv6 addresses must be 16 bytes"
                }
                require(udpLength <= 0xFFFF) { "IPv6 payload exceeds 65535 bytes" }
                val totalLength = IPV6_HEADER_BYTES + udpLength
                val packet = ByteArray(totalLength)

                // IPv6 header
                packet[0] = 0x60.toByte() // Version 6
                writeUInt16(packet, 4, udpLength)
                packet[6] = IP_PROTOCOL_UDP.toByte() // Next Header
                packet[7] = 64.toByte() // Hop Limit
                System.arraycopy(responseSrcIp, 0, packet, 8, 16)
                System.arraycopy(responseDstIp, 0, packet, 24, 16)

                // UDP header + payload
                val udpOffset = IPV6_HEADER_BYTES
                writeUInt16(packet, udpOffset, responseSrcPort)
                writeUInt16(packet, udpOffset + 2, responseDstPort)
                writeUInt16(packet, udpOffset + 4, udpLength)
                writeUInt16(packet, udpOffset + 6, 0) // Checksum placeholder
                System.arraycopy(
                    dnsResponsePayload,
                    0,
                    packet,
                    udpOffset + UDP_HEADER_BYTES,
                    dnsResponsePayload.size,
                )
                val udpChecksum = computeUdpChecksum(
                    ipVersion = IpVersion.IPV6,
                    srcIp = responseSrcIp,
                    dstIp = responseDstIp,
                    packet = packet,
                    udpOffset = udpOffset,
                    udpLength = udpLength,
                )
                writeUInt16(packet, udpOffset + 6, if (udpChecksum == 0) 0xFFFF else udpChecksum)
                packet
            }
        }
    }

    fun buildNxDomainResponse(request: ParsedDnsRequest): ByteArray =
        wrapUdpResponse(request, buildNxDomainPayload(request))

    fun verifyIpv4HeaderChecksum(packet: ByteArray, length: Int = packet.size): Boolean {
        if (length < IPV4_MIN_HEADER_BYTES || length > packet.size) return false
        if (((packet[0].toInt() ushr 4) and 0x0F) != 4) return false
        val ihlBytes = (packet[0].toInt() and 0x0F) * 4
        if (ihlBytes < IPV4_MIN_HEADER_BYTES || ihlBytes > length) return false
        return onesComplementChecksum(packet, 0, ihlBytes) == 0
    }

    fun verifyUdpChecksum(packet: ByteArray, length: Int = packet.size): Boolean {
        if (length < IPV4_MIN_HEADER_BYTES + UDP_HEADER_BYTES || length > packet.size) return false
        val version = (packet[0].toInt() ushr 4) and 0x0F
        return when (version) {
            4 -> {
                val ihlBytes = (packet[0].toInt() and 0x0F) * 4
                if (ihlBytes < IPV4_MIN_HEADER_BYTES || ihlBytes + UDP_HEADER_BYTES > length) return false
                val udpLength = readUInt16(packet, ihlBytes + 4)
                if (udpLength < UDP_HEADER_BYTES || ihlBytes + udpLength > length) return false
                val srcIp = packet.copyOfRange(12, 16)
                val dstIp = packet.copyOfRange(16, 20)
                computeUdpChecksum(IpVersion.IPV4, srcIp, dstIp, packet, ihlBytes, udpLength) == 0
            }

            6 -> {
                if (length < IPV6_HEADER_BYTES + UDP_HEADER_BYTES) return false
                val udpLength = readUInt16(packet, IPV6_HEADER_BYTES + 4)
                if (udpLength < UDP_HEADER_BYTES || IPV6_HEADER_BYTES + udpLength > length) return false
                val srcIp = packet.copyOfRange(8, 24)
                val dstIp = packet.copyOfRange(24, 40)
                computeUdpChecksum(IpVersion.IPV6, srcIp, dstIp, packet, IPV6_HEADER_BYTES, udpLength) == 0
            }

            else -> false
        }
    }

    private fun computeUdpChecksum(
        ipVersion: IpVersion,
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLength: Int,
    ): Int {
        var sum = 0L
        sum += sumBytes(srcIp, 0, srcIp.size)
        sum += sumBytes(dstIp, 0, dstIp.size)
        when (ipVersion) {
            IpVersion.IPV4 -> {
                sum += IP_PROTOCOL_UDP.toLong()
                sum += udpLength.toLong()
            }

            IpVersion.IPV6 -> {
                // RFC 8200 pseudo-header: 32-bit UDP length, 24 zero bits, 8-bit Next Header
                sum += ((udpLength ushr 16) and 0xFFFF).toLong()
                sum += (udpLength and 0xFFFF).toLong()
                sum += IP_PROTOCOL_UDP.toLong()
            }
        }
        sum += sumBytes(packet, udpOffset, udpLength)
        return finalizeOnesComplement(sum)
    }

    private fun onesComplementChecksum(bytes: ByteArray, offset: Int, length: Int): Int =
        finalizeOnesComplement(sumBytes(bytes, offset, length))

    private fun sumBytes(bytes: ByteArray, offset: Int, length: Int): Long {
        var sum = 0L
        var index = offset
        val end = offset + length
        while (index + 1 < end) {
            val word = ((bytes[index].toInt() and 0xFF) shl 8) or (bytes[index + 1].toInt() and 0xFF)
            sum += word.toLong()
            index += 2
        }
        if (index < end) {
            val paddedWord = (bytes[index].toInt() and 0xFF) shl 8
            sum += paddedWord.toLong()
        }
        return sum
    }

    private fun finalizeOnesComplement(initialSum: Long): Int {
        var sum = initialSum
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        return sum.inv().toInt() and 0xFFFF
    }

    internal fun readUInt16(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

    internal fun writeUInt16(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = ((value ushr 8) and 0xFF).toByte()
        bytes[offset + 1] = (value and 0xFF).toByte()
    }
}
