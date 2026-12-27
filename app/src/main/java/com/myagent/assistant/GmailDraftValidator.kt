package com.myagent.assistant

/** Validates a user-reviewed Gmail/email draft; it never sends mail. */
internal object GmailDraftValidator {
    data class Draft(val recipient: String, val subject: String, val body: String)
    fun validate(recipient: String, subject: String, body: String): Draft? {
        val to = recipient.trim()
        if (to.length !in 3..254 || to.any { it.isWhitespace() }) return null
        val at = to.indexOf('@')
        if (at <= 0 || at != to.lastIndexOf('@') || at == to.lastIndex) return null
        val domain = to.substring(at + 1)
        if (!domain.contains('.') || domain.startsWith('.') || domain.endsWith('.')) return null
        if (subject.length > 200 || body.length > 20_000) return null
        return Draft(to, subject.trim(), body)
    }
}
