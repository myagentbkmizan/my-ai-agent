package com.myagent.assistant

import org.junit.Assert.*
import org.junit.Test

class BrowserUrlResolverTest {
    @Test fun addsHttpsToDomain() {
        assertEquals("https://example.com", BrowserUrlResolver.resolve("example.com"))
    }
    @Test fun keepsHttpAndHttpsUrls() {
        assertEquals("http://example.com/path", BrowserUrlResolver.resolve("http://example.com/path"))
        assertEquals("https://example.com", BrowserUrlResolver.resolve("https://example.com"))
    }
    @Test fun rejectsExecutableAndMalformedSchemes() {
        assertNull(BrowserUrlResolver.resolve("javascript:alert(1)"))
        assertNull(BrowserUrlResolver.resolve("file:///etc/passwd"))
        assertNull(BrowserUrlResolver.resolve("intent://example.com"))
        assertNull(BrowserUrlResolver.resolve("https://user:pass@example.com"))
    }
    @Test fun rejectsLocalAndPrivateNetworkTargets() {
        assertNull(BrowserUrlResolver.resolve("http://localhost"))
        assertNull(BrowserUrlResolver.resolve("http://127.0.0.1/admin"))
        assertNull(BrowserUrlResolver.resolve("http://192.168.1.1"))
        assertNull(BrowserUrlResolver.resolve("http://10.0.0.8"))
        assertNull(BrowserUrlResolver.resolve("http://printer.local"))
    }
    @Test fun rejectsOverlongInput() {
        assertNull(BrowserUrlResolver.resolve("a".repeat(2049) + ".com"))
    }
    @Test fun rejectsWhitespaceAndMissingHost() {
        assertNull(BrowserUrlResolver.resolve("example .com"))
        assertNull(BrowserUrlResolver.resolve("https:///path"))
        assertNull(BrowserUrlResolver.resolve(""))
    }

    @Test fun rejectsIpv4MappedPrivateIpv6Targets() {
        assertNull(BrowserUrlResolver.resolve("http://[::ffff:127.0.0.1]"))
        assertNull(BrowserUrlResolver.resolve("http://[::ffff:192.168.1.10]"))
    }


    @Test fun rejectsAmbiguousNumericAndReservedIpv4Targets() {
        listOf(
            "http://2130706433",
            "http://127.1",
            "http://0177.0.0.1",
            "http://0x7f000001",
            "http://192.0.2.10",
            "http://198.51.100.4",
            "http://203.0.113.9"
        ).forEach { assertNull("Expected blocked URL: $it", BrowserUrlResolver.resolve(it)) }
        assertEquals("https://8.8.8.8", BrowserUrlResolver.resolve("8.8.8.8"))
    }

    @Test fun rejectsAdditionalPrivateIpv6Representations() {
        listOf(
            "http://[::ffff:7f00:1]",
            "http://[::ffff:c0a8:101]",
            "http://[2002:7f00:1::]",
            "http://[64:ff9b::7f00:1]",
            "http://[fc00::1]",
            "http://[fe80::1]",
            "http://[ff02::1]",
            "http://[2001:0::1]"
        ).forEach { assertNull("Expected blocked IPv6 URL: $it", BrowserUrlResolver.resolve(it)) }
        assertEquals(
            "https://[2606:4700:4700::1111]",
            BrowserUrlResolver.resolve("https://[2606:4700:4700::1111]")
        )
    }
}
