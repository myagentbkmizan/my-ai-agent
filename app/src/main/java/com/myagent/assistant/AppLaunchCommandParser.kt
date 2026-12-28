package com.myagent.assistant

import java.util.Locale

/** Recognizes explicit app-launch requests for the main chat and floating assistant. */
object AppLaunchCommandParser {
    data class Request(val appName: String, val packageName: String?)

    private val aliases = listOf(
        listOf("play store", "প্লে স্টোর") to "com.android.vending",
        listOf("chrome", "ক্রোম") to "com.android.chrome",
        listOf("youtube", "ইউটিউব") to "com.google.android.youtube",
        listOf("whatsapp", "হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ") to "com.whatsapp",
        listOf("facebook", "ফেসবুক") to "com.facebook.katana",
        listOf("messenger", "মেসেঞ্জার") to "com.facebook.orca",
        listOf("gmail", "জিমেইল") to "com.google.android.gm",
        listOf("settings", "সেটিংস") to "android.settings"
    )

    fun parse(command: String): Request? {
        val clean = command.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) return null
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains("website") || lower.contains("url") || lower.contains("ওয়েবসাইট") || lower.contains("ওয়েবসাইট")) return null
        val launchVerb = Regex("(খোলো|খুলে দাও|ওপেন করো|চালু করো|open|launch|open app)")
        if (!launchVerb.containsMatchIn(lower)) return null

        val alias = aliases.firstOrNull { (names, _) -> names.any { lower.contains(it) } }
        if (alias != null) {
            val appName = alias.first.firstOrNull { lower.contains(it) } ?: clean
            return Request(appName, alias.second)
        }

        val requested = clean
            .replace(Regex("(?i)\\b(open app|open|launch|app)\\b"), " ")
            .replace(Regex("(অ্যাপ্লিকেশন|অ্যাপ|খোলো|খুলে দাও|ওপেন করো|চালু করো)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim(' ', ':', '：', '।', '.', '!')
        if (requested.isBlank()) return null
        return Request(requested, null)
    }
}
