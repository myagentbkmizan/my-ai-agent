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

}
