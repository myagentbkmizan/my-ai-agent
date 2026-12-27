package com.myagent.assistant

/** Accepts only ordinary web URLs for browser navigation; never accepts executable schemes. */
internal object BrowserUrlResolver {
    fun resolve(input: String): String? {
        val raw = input.trim()
        if (raw.isBlank() || raw.length > 2048 || raw.any { it.isWhitespace() }) return null
        val candidate = if (raw.contains("://")) raw else "https://$raw"
        val uri = runCatching { java.net.URI(candidate) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = uri.host ?: return null
        if (host.isBlank() || host.startsWith(".") || host.endsWith(".")) return null
        if (uri.userInfo != null || isPrivateOrLocalHost(host)) return null
        return uri.toASCIIString()
    }

    private fun isPrivateOrLocalHost(rawHost: String): Boolean {
        val host = rawHost.lowercase().removePrefix("[").removeSuffix("]")
        if (host == "localhost" || host.endsWith(".localhost") ||
            host.endsWith(".local") || host.endsWith(".internal")) return true
        // Reject non-canonical numeric IPv4 forms (127.1, integer, octal, hex)
        // because URL stacks may normalize them to loopback/private addresses.
        if (host.matches(Regex("[0-9.]+")) && !isCanonicalIpv4(host)) return true
        if (host.startsWith("0x") || host.split(".").any { it.startsWith("0x") }) return true
        if (isPrivateIpv4(host)) return true
        if (host.contains(':')) return isPrivateIpv6(host.substringBefore('%'))
        return false
    }

    /** Parses only an IPv6 literal; no hostname lookup is performed for colon-containing input. */
    private fun isPrivateIpv6(host: String): Boolean {
        val address = runCatching { java.net.InetAddress.getByName(host) }.getOrNull() ?: return true
        val bytes = address.address
        if (bytes.size == 4) return isPrivateIpv4(bytes.joinToString(".") { (it.toInt() and 0xff).toString() })
        if (address.isAnyLocalAddress || address.isLoopbackAddress ||
            address.isLinkLocalAddress || address.isSiteLocalAddress || address.isMulticastAddress) return true
        if (bytes.size != 16) return true
        val first = bytes[0].toInt() and 0xff
        val second = bytes[1].toInt() and 0xff
        if ((first and 0xfe) == 0xfc || (first == 0xfe && (second and 0xc0) == 0x80) ||
            (first == 0xfe && (second and 0xc0) == 0xc0)) return true

        val mappedIpv4 = bytes.take(10).all { it.toInt() == 0 } &&
            bytes[10].toInt() == -1 && bytes[11].toInt() == -1
        if (mappedIpv4 && isPrivateIpv4(ipv4Text(bytes, 12))) return true

        // 6to4 and the well-known NAT64 prefix can embed private IPv4 destinations.
        if (first == 0x20 && second == 0x02 && isPrivateIpv4(ipv4Text(bytes, 2))) return true
        val nat64Prefix = byteArrayOf(0x00, 0x64, 0xff.toByte(), 0x9b.toByte(), 0, 0, 0, 0, 0, 0, 0, 0)
        if (bytes.copyOfRange(0, 12).contentEquals(nat64Prefix) && isPrivateIpv4(ipv4Text(bytes, 12))) return true

        // Teredo embeds a client IPv4 address in inverted form; block the tunnel prefix.
        if (first == 0x20 && second == 0x01 && bytes[2].toInt() == 0 && bytes[3].toInt() == 0) return true
        return false
    }

    private fun ipv4Text(bytes: ByteArray, offset: Int): String =
        (offset until offset + 4).joinToString(".") { (bytes[it].toInt() and 0xff).toString() }

    private fun isCanonicalIpv4(host: String): Boolean {
        val parts = host.split(".")
        return parts.size == 4 && parts.all { part ->
            part.isNotEmpty() &&
                !(part.length > 1 && part.startsWith("0")) &&
                part.toIntOrNull()?.let { it in 0..255 } == true
        }
    }

    private fun isPrivateIpv4(host: String): Boolean {
        if (!isCanonicalIpv4(host)) return false
        val octets = host.split(".").map(String::toInt)
        val a = octets[0]
        val b = octets[1]
        val c = octets[2]
        return a == 0 || a == 10 || a == 127 || a >= 224 ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            (a == 192 && b == 0 && c in setOf(0, 2)) ||
            (a == 192 && b == 88 && c == 99) ||
            (a == 198 && b in 18..19) ||
            (a == 198 && b == 51 && c == 100) ||
            (a == 203 && b == 0 && c == 113) ||
            (a == 100 && b in 64..127)
    }
}
