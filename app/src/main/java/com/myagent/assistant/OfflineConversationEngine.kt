package com.myagent.assistant

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Deterministic offline conversation fallback. It does not emulate a large language model. */
object OfflineConversationEngine {
    fun reply(message: String, memories: String = ""): String {
        val text = message.trim()
        val lower = text.lowercase(Locale.ROOT)
        if (text.matches(Regex("^(হ্যালো|হাই|hello|hi|আসসালামু আলাইকুম|সালাম)[!।\\s]*$", RegexOption.IGNORE_CASE))) {
            return "ওয়ালাইকুম আসসালাম। আমি My AI Agent-এর Local Brain মোডে আছি। API Key ছাড়াই লোকাল মেমোরি, ফাইল Workspace, রিমাইন্ডার ও ফোনের অনুমোদিত নিয়ন্ত্রণে সাহায্য করতে পারি।"
        }
        if (lower.contains("কী কী মনে") || lower.contains("আমার স্মৃতি") || lower.contains("memory")) {
            return if (memories.isBlank()) "এই প্রশ্নের সঙ্গে মেলে এমন লোকাল স্মৃতি পাওয়া যায়নি।" else "প্রাসঙ্গিক লোকাল স্মৃতি:\\n$memories"
        }
        if (lower.contains("আজ") && (lower.contains("তারিখ") || lower.contains("কত তারিখ"))) {
            return SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("bn", "BD")).format(Date())
        }
        if (lower.contains("সময়") || lower.contains("কয়টা বাজে") || lower.contains("time now")) {
            return SimpleDateFormat("hh:mm a", Locale("bn", "BD")).format(Date())
        }
        if (lower.contains("তুমি কী পার") || lower.contains("তোমার ক্ষমতা") || lower.contains("what can you do")) {
            return "Local Mode-এ আমি করতে পারি:\\n• ব্যক্তিগত তথ্য মনে রাখা ও খোঁজা\\n• কথোপকথনের নির্বাচিত তথ্য সংরক্ষণ\\n• ফোনের ফোল্ডারে কোড ফাইল পড়া/লেখা (অনুমতি দিলে)\\n• লোকাল রিমাইন্ডার\\n• অনুমোদিত Accessibility ট্যাপ/সোয়াইপ\\n• ডিজাইন টেমপ্লেট তৈরি\\n\\nসাধারণ জটিল প্রশ্নের ChatGPT-স্তরের উত্তর দিতে স্থানীয় ভাষা মডেল লাগবে; এই Local Brain নিজে LLM নয়।"
        }
        val math = Regex("^\\s*(-?\\d+(?:\\.\\d+)?)\\s*([+*/-])\\s*(-?\\d+(?:\\.\\d+)?)\\s*[=?]?$").matchEntire(text)
        if (math != null) {
            val a = math.groupValues[1].toDouble()
            val b = math.groupValues[3].toDouble()
            val result = when (math.groupValues[2]) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> if (b == 0.0) return "শূন্য দিয়ে ভাগ করা যায় না।" else a / b
                else -> return "হিসাবটি বুঝতে পারিনি।"
            }
            return "উত্তর: $result"
        }
        if (memories.isNotBlank()) {
            return "তোমার বার্তাটি পেয়েছি। প্রাসঙ্গিক লোকাল স্মৃতি পাওয়া গেছে:\\n$memories\\n\\nআমি এখন API-বিহীন Local Mode-এ আছি; এই জটিল প্রশ্নের পূর্ণ উত্তর তৈরি করতে স্থানীয় ভাষা মডেল প্রয়োজন।"
        }
        return "তোমার নির্দেশটি বুঝতে আরও নির্দিষ্ট তথ্য দরকার। আমি এখন সম্পূর্ণ API-বিহীন Local Mode-এ আছি। লোকাল মেমোরি, রিমাইন্ডার, কোড Workspace, ডিজাইন টেমপ্লেট ও অনুমোদিত ফোন নিয়ন্ত্রণের কাজ সরাসরি করতে পারি।"
    }
}
