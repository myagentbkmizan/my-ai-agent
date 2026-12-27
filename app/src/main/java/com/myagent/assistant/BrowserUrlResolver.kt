package com.myagent.assistant

/** Accepts only ordinary web URLs for browser navigation; never accepts executable schemes. */
internal object BrowserUrlResolver {
    fun resolve(input: String): String? {
        val raw = input.trim().take(2048)
        if (raw.isBlank() || raw.any { it.isWhitespace() }) return null
        val candidate = if (raw.contains("://")) raw else "https://$raw"
        val uri = runCatching { java.net.URI(candidate) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        val host = uri.host ?: return null
        if (host.isBlank() || host.startsWith(".") || host.endsWith(".")) return null
        if (uri.userInfo != null) return null
        return uri.toASCIIString()
    }
}
