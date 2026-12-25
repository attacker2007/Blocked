package com.blocked.engine.network

import java.nio.ByteBuffer

data class ParsedDnsPacket(
    val sourceIp: ByteArray,
    val destIp: ByteArray,
    val sourcePort: Int,
    val destPort: Int,
    val ipHeaderLength: Int,
    val transactionId: Int,
    val queryDomain: String,
    val queryType: Int,
    val queryClass: Int,
    val questionEndOffset: Int,
    val dnsPayloadStart: Int,
    val rawPacketLength: Int,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedDnsPacket) return false
        return sourceIp.contentEquals(other.sourceIp) &&
            destIp.contentEquals(other.destIp) &&
            sourcePort == other.sourcePort &&
            destPort == other.destPort &&
            transactionId == other.transactionId &&
            queryDomain == other.queryDomain &&
            queryType == other.queryType &&
            queryClass == other.queryClass
    }

    override fun hashCode(): Int {
        var result = sourceIp.contentHashCode()
        result = 31 * result + destIp.contentHashCode()
        result = 31 * result + sourcePort
        result = 31 * result + destPort
        result = 31 * result + transactionId
        result = 31 * result + queryDomain.hashCode()
        return result
    }
}

/**
 * Pure Kotlin RFC 1035 IPv4/UDP/DNS query parser and local NXDOMAIN reply synthesizer.
 * Used by BlockedVpnService to block domains strictly on-device with zero external DNS requests.
 */
object DnsPacketCodec {

    private const val IP_PROTOCOL_UDP = 17
    private const val DNS_PORT = 53
    private const val MIN_UDP_HEADER = 8
    private const val MIN_DNS_HEADER = 12
    private const val MAX_DOMAIN_LABELS = 128

    fun parseIpv4UdpDnsQuery(packet: ByteArray, length: Int = packet.size): ParsedDnsPacket? {
        if (length < 20 + MIN_UDP_HEADER + MIN_DNS_HEADER) return null

        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null

        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length < ihl + MIN_UDP_HEADER + MIN_DNS_HEADER) return null

        val protocol = packet[9].toInt() and 0xFF
        if (protocol != IP_PROTOCOL_UDP) return null

        val sourceIp = packet.copyOfRange(12, 16)
        val destIp = packet.copyOfRange(16, 20)

        val srcPort = readU16(packet, ihl)
        val dstPort = readU16(packet, ihl + 2)
        if (dstPort != DNS_PORT) return null

        val dnsStart = ihl + MIN_UDP_HEADER
        val flags = readU16(packet, dnsStart + 2)
        val isResponse = (flags and 0x8000) != 0
        if (isResponse) return null

        val qdCount = readU16(packet, dnsStart + 4)
        if (qdCount < 1) return null

        val txId = readU16(packet, dnsStart)
        val labels = mutableListOf<String>()
        var offset = dnsStart + MIN_DNS_HEADER
        var guard = 0

        while (offset < length && guard < MAX_DOMAIN_LABELS) {
            val labelLen = packet[offset].toInt() and 0xFF
            if (labelLen == 0) {
                offset += 1
                break
            }
            // Reject compression pointers in question name
            if ((labelLen and 0xC0) != 0) return null
            if (offset + 1 + labelLen > length) return null
            labels.add(String(packet, offset + 1, labelLen, Charsets.US_ASCII))
            offset += 1 + labelLen
            guard++
        }

        if (labels.isEmpty() || offset + 4 > length) return null

        val qType = readU16(packet, offset)
        val qClass = readU16(packet, offset + 2)
        val questionEnd = offset + 4

        return ParsedDnsPacket(
            sourceIp = sourceIp,
            destIp = destIp,
            sourcePort = srcPort,
            destPort = dstPort,
            ipHeaderLength = ihl,
            transactionId = txId,
            queryDomain = labels.joinToString(".").lowercase(),
            queryType = qType,
            queryClass = qClass,
            questionEndOffset = questionEnd,
            dnsPayloadStart = dnsStart,
            rawPacketLength = length,
        )
    }

    /**
     * Builds a complete IPv4/UDP DNS NXDOMAIN response packet addressed back to the querying app.
     */
    fun buildNxDomainResponse(rawQuery: ByteArray, parsed: ParsedDnsPacket): ByteArray {
        val questionLength = parsed.questionEndOffset - (parsed.dnsPayloadStart + MIN_DNS_HEADER)
        val dnsLength = MIN_DNS_HEADER + questionLength
        val udpLength = MIN_UDP_HEADER + dnsLength
        val totalLength = 20 + udpLength

        val response = ByteArray(totalLength)
        val buf = ByteBuffer.wrap(response)

        // IPv4 Header (20 bytes)
        buf.put(0x45.toByte()) // Version 4, IHL 5
        buf.put(0x00.toByte()) // DSCP/ECN
        buf.putShort(totalLength.toShort())
        buf.putShort(0.toShort()) // Identification
        buf.putShort(0x4000.toShort()) // Don't fragment
        buf.put(64.toByte()) // TTL
        buf.put(IP_PROTOCOL_UDP.toByte())
        buf.putShort(0.toShort()) // Header checksum placeholder
        buf.put(parsed.destIp) // Swap src & dst
        buf.put(parsed.sourceIp)

        // Compute IPv4 header checksum
        val ipChecksum = internetChecksum(response, 0, 20)
        writeU16(response, 10, ipChecksum)

        // UDP Header (8 bytes)
        buf.putShort(parsed.destPort.toShort()) // 53
        buf.putShort(parsed.sourcePort.toShort())
        buf.putShort(udpLength.toShort())
        buf.putShort(0.toShort()) // UDP checksum (0 valid for IPv4; we compute it below)

        // DNS Header (12 bytes)
        buf.putShort(parsed.transactionId.toShort())
        buf.putShort(0x8183.toShort()) // QR=1, RD=1, RA=1, RCODE=3 (NXDOMAIN)
        buf.putShort(1.toShort()) // QDCOUNT = 1
        buf.putShort(0.toShort()) // ANCOUNT = 0
        buf.putShort(0.toShort()) // NSCOUNT = 0
        buf.putShort(0.toShort()) // ARCOUNT = 0

        // Copy original Question section verbatim
        System.arraycopy(
            rawQuery,
            parsed.dnsPayloadStart + MIN_DNS_HEADER,
            response,
            20 + MIN_UDP_HEADER + MIN_DNS_HEADER,
            questionLength,
        )

        // Compute UDP checksum over pseudo-header + UDP segment
        val udpChecksum = computeUdpChecksum(response, parsed.destIp, parsed.sourceIp, 20, udpLength)
        writeU16(response, 20 + 6, udpChecksum)

        return response
    }

    /**
     * Wraps a raw DNS payload returned from an upstream socket back into an IPv4/UDP packet.
     */
    fun wrapDnsPayloadAsIpv4Udp(
        dnsPayload: ByteArray,
        payloadLength: Int,
        parsed: ParsedDnsPacket,
    ): ByteArray {
        val udpLength = MIN_UDP_HEADER + payloadLength
        val totalLength = 20 + udpLength
        val response = ByteArray(totalLength)
        val buf = ByteBuffer.wrap(response)

        buf.put(0x45.toByte())
        buf.put(0x00.toByte())
        buf.putShort(totalLength.toShort())
        buf.putShort(0.toShort())
        buf.putShort(0x4000.toShort())
        buf.put(64.toByte())
        buf.put(IP_PROTOCOL_UDP.toByte())
        buf.putShort(0.toShort())
        buf.put(parsed.destIp)
        buf.put(parsed.sourceIp)

        writeU16(response, 10, internetChecksum(response, 0, 20))

        buf.putShort(parsed.destPort.toShort())
        buf.putShort(parsed.sourcePort.toShort())
        buf.putShort(udpLength.toShort())
        buf.putShort(0.toShort())

        System.arraycopy(dnsPayload, 0, response, 28, payloadLength)
        writeU16(response, 26, computeUdpChecksum(response, parsed.destIp, parsed.sourceIp, 20, udpLength))
        return response
    }

    /**
     * Extracts just the raw DNS query bytes (for forwarding to upstream DNS for allowed domains).
     */
    fun extractDnsPayload(rawQuery: ByteArray, parsed: ParsedDnsPacket): ByteArray {
        return rawQuery.copyOfRange(parsed.dnsPayloadStart, parsed.rawPacketLength)
    }

    private fun computeUdpChecksum(
        packet: ByteArray,
        srcIp: ByteArray,
        dstIp: ByteArray,
        udpOffset: Int,
        udpLength: Int,
    ): Int {
        var sum = 0L
        sum += ((srcIp[0].toInt() and 0xFF) shl 8) or (srcIp[1].toInt() and 0xFF)
        sum += ((srcIp[2].toInt() and 0xFF) shl 8) or (srcIp[3].toInt() and 0xFF)
        sum += ((dstIp[0].toInt() and 0xFF) shl 8) or (dstIp[1].toInt() and 0xFF)
        sum += ((dstIp[2].toInt() and 0xFF) shl 8) or (dstIp[3].toInt() and 0xFF)
        sum += IP_PROTOCOL_UDP
        sum += udpLength

        var i = 0
        while (i < udpLength) {
            val high = packet[udpOffset + i].toInt() and 0xFF
            val low = if (i + 1 < udpLength) packet[udpOffset + i + 1].toInt() and 0xFF else 0
            sum += (high shl 8) or low
            i += 2
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        val checksum = sum.inv().toInt() and 0xFFFF
        return if (checksum == 0) 0xFFFF else checksum
    }

    private fun internetChecksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i < end) {
            val high = data[i].toInt() and 0xFF
            val low = if (i + 1 < end) data[i + 1].toInt() and 0xFF else 0
            sum += (high shl 8) or low
            i += 2
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv().toInt() and 0xFFFF
    }

    private fun readU16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun writeU16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = ((value ushr 8) and 0xFF).toByte()
        data[offset + 1] = (value and 0xFF).toByte()
    }
}
