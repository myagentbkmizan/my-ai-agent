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
        if (host.contains(':')) {
            val normalized = host.substringBefore('%')
            val mappedIpv4 = normalized.substringAfterLast(':', "")
            if (normalized.startsWith("::ffff:", true) && isPrivateIpv4(mappedIpv4)) return true
            return normalized == "::1" || normalized == "::" ||
                normalized.startsWith("fc", true) || normalized.startsWith("fd", true) ||
                normalized.startsWith("fe8", true) || normalized.startsWith("fe9", true) ||
                normalized.startsWith("fea", true) || normalized.startsWith("feb", true)
        }
        return false
    }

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
