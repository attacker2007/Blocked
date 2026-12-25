package com.blocked.engine

import com.blocked.engine.model.BlockingMethod
import com.blocked.engine.model.BlockingRule
import com.blocked.engine.model.ExceptionType
import com.blocked.engine.model.RuleException
import com.blocked.engine.model.TargetFeature
import com.blocked.engine.network.DnsPacketCodec
import com.blocked.engine.network.DomainDecision
import com.blocked.engine.network.DomainMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer

class DnsAndDomainMatcherTest {

    @Test
    fun domainMatchingRespectsDotBoundariesAndExceptions() {
        assertTrue(DomainMatcher.matchesDomain("sub.example.com", "example.com"))
        assertTrue(DomainMatcher.matchesDomain("example.com", "*.example.com"))
        assertFalse(DomainMatcher.matchesDomain("notexample.com", "example.com"))

        val dnsRule = BlockingRule(
            id = "dns-1",
            name = "Block Social Domains",
            targetFeature = TargetFeature.NETWORK_DOMAIN,
            blockingMethod = BlockingMethod.VPN_LOCAL_DNS,
            domainPatterns = listOf("example.com"),
            exceptions = listOf(RuleException("ex", ExceptionType.WHITELIST_DOMAIN, "docs.example.com")),
        )
        val shortsRule = BlockingRule(
            id = "yt-shorts",
            name = "YouTube Shorts Only",
            targetPackage = "com.google.android.youtube",
            targetFeature = TargetFeature.YOUTUBE_SHORTS,
            blockingMethod = BlockingMethod.ACCESSIBILITY_FEATURE,
            domainPatterns = listOf("youtube.com"), // must be ignored by DNS matcher!
        )

        val blocked = DomainMatcher.evaluate("m.example.com", listOf(dnsRule, shortsRule), 1, 600, 100L)
        assertTrue(blocked is DomainDecision.Block)

        val excepted = DomainMatcher.evaluate("docs.example.com", listOf(dnsRule, shortsRule), 1, 600, 100L)
        assertTrue(excepted is DomainDecision.AllowByException)

        val ytAllowed = DomainMatcher.evaluate("www.youtube.com", listOf(dnsRule, shortsRule), 1, 600, 100L)
        assertEquals(DomainDecision.Allow, ytAllowed)
    }

    @Test
    fun dnsPacketCodecParsesQueryAndBuildsValidNxDomainResponse() {
        val rawQuery = buildSyntheticIpv4UdpDnsQuery(
            txId = 0x1A2B,
            domain = "ads.example.com",
            srcPort = 54321,
        )
        val parsed = DnsPacketCodec.parseIpv4UdpDnsQuery(rawQuery)
        assertNotNull(parsed)
        assertEquals(0x1A2B, parsed!!.transactionId)
        assertEquals("ads.example.com", parsed.queryDomain)
        assertEquals(54321, parsed.sourcePort)
        assertEquals(53, parsed.destPort)

        val reply = DnsPacketCodec.buildNxDomainResponse(rawQuery, parsed)
        // IPv4 version=4, IHL=5
        assertEquals(0x45, reply[0].toInt() and 0xFF)
        // Source/dest IPs swapped
        assertEquals(10, reply[12].toInt() and 0xFF)
        assertEquals(89, reply[13].toInt() and 0xFF)
        assertEquals(0, reply[14].toInt() and 0xFF)
        assertEquals(1, reply[15].toInt() and 0xFF)
        assertEquals(2, reply[19].toInt() and 0xFF)
        // UDP ports swapped
        val replySrcPort = ((reply[20].toInt() and 0xFF) shl 8) or (reply[21].toInt() and 0xFF)
        val replyDstPort = ((reply[22].toInt() and 0xFF) shl 8) or (reply[23].toInt() and 0xFF)
        assertEquals(53, replySrcPort)
        assertEquals(54321, replyDstPort)
        // DNS transaction ID echoed & RCODE = 3 (NXDOMAIN), QR = 1
        val replyTxId = ((reply[28].toInt() and 0xFF) shl 8) or (reply[29].toInt() and 0xFF)
        val replyFlags = ((reply[30].toInt() and 0xFF) shl 8) or (reply[31].toInt() and 0xFF)
        assertEquals(0x1A2B, replyTxId)
        assertEquals(0x8183, replyFlags)
    }

    private fun buildSyntheticIpv4UdpDnsQuery(txId: Int, domain: String, srcPort: Int): ByteArray {
        val labels = domain.split(".")
        val qnameSize = labels.sumOf { it.length + 1 } + 1
        val dnsSize = 12 + qnameSize + 4
        val udpSize = 8 + dnsSize
        val totalSize = 20 + udpSize

        val buf = ByteBuffer.allocate(totalSize)
        // IPv4 header
        buf.put(0x45.toByte())
        buf.put(0x00.toByte())
        buf.putShort(totalSize.toShort())
        buf.putShort(0.toShort())
        buf.putShort(0.toShort())
        buf.put(64.toByte())
        buf.put(17.toByte()) // UDP
        buf.putShort(0.toShort())
        buf.put(byteArrayOf(10, 89, 0, 2))
        buf.put(byteArrayOf(10, 89, 0, 1))
        // UDP header
        buf.putShort(srcPort.toShort())
        buf.putShort(53.toShort())
        buf.putShort(udpSize.toShort())
        buf.putShort(0.toShort())
        // DNS header
        buf.putShort(txId.toShort())
        buf.putShort(0x0100.toShort()) // Standard query, RD=1
        buf.putShort(1.toShort()) // QDCOUNT=1
        buf.putShort(0.toShort())
        buf.putShort(0.toShort())
        buf.putShort(0.toShort())
        // QNAME
        for (label in labels) {
            buf.put(label.length.toByte())
            buf.put(label.toByteArray(Charsets.US_ASCII))
        }
        buf.put(0.toByte())
        // QTYPE=A (1), QCLASS=IN (1)
        buf.putShort(1.toShort())
        buf.putShort(1.toShort())
        return buf.array()
    }
}
