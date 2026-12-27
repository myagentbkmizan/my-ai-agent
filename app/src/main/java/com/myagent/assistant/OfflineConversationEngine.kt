package com.myagent.assistant

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Deterministic offline conversation fallback. It does not emulate a large language model. */
object OfflineConversationEngine {
    fun analyzeFile(name: String, extractedText: String, question: String): String {
        if (extractedText.isBlank()) return "সংযুক্ত ফাইল: $name। ফাইলটি লোকালি পড়ার মতো টেক্সট দেয়নি। ছবি/PDF-এর ভেতরের বিষয় বিশ্লেষণে on-device Vision/OCR মডেল প্রয়োজন; কোনো API ব্যবহার করা হবে না।"
        val lines = extractedText.lines()
        val terms = question.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 1 }
        val matches = if (terms.isEmpty()) emptyList() else lines.filter { line -> terms.any { line.lowercase(Locale.ROOT).contains(it) } }.take(12)
        val extension = name.substringAfterLast(".", "").lowercase(Locale.ROOT)
        val kind = when (extension) {
            "kt", "java", "js", "ts", "py" -> "কোড ফাইল"
            "csv", "xlsx" -> "ডেটা ফাইল"
            "json", "xml", "yml", "yaml" -> "স্ট্রাকচার্ড ডেটা"
            else -> "টেক্সট ডকুমেন্ট"
        }
        val summary = "$kind: $name\nঅক্ষর: ${extractedText.length} • লাইন: ${lines.size}\n"
        return summary + if (matches.isEmpty()) "প্রশ্নের সঙ্গে মেলা লাইন পাওয়া যায়নি।\nপ্রথম অংশ:\n" + extractedText.take(3500)
        else "মিল পাওয়া লাইন:\n" + matches.joinToString("\n").take(5000)
    }

    fun reply(message: String, memories: String = ""): String {
        val text = message.trim()
        val lower = text.lowercase(Locale.ROOT)
        if (lower.contains("তোমার নাম") || lower.contains("তুমি কে") || lower.contains("who are you") || lower.contains("your name")) {
            return "আসসালামু আলাইকুম। আমি মুনতাসীর বলতেছি, আপনাকে কিভাবে সাহায্য করতে পারি?"
        }
        if (text.matches(Regex("^(হ্যালো|হাই|hello|hi|আসসালামু আলাইকুম|সালাম)[!।\\s]*$", RegexOption.IGNORE_CASE))) {
            return "আসসালামু আলাইকুম। আমি মুনতাসীর বলতেছি, আপনাকে কিভাবে সাহায্য করতে পারি?"
        }
        val answer = when {
            lower.contains("কী কী মনে") || lower.contains("আমার স্মৃতি") || lower.contains("memory") ->
                if (memories.isBlank()) "এই প্রশ্নের সঙ্গে মেলে এমন লোকাল স্মৃতি পাওয়া যায়নি।" else "প্রাসঙ্গিক লোকাল স্মৃতি:\n$memories"
            lower.contains("আজ") && (lower.contains("তারিখ") || lower.contains("কত তারিখ")) ->
                SimpleDateFormat("EEEE, dd MMMM yyyy", Locale("bn", "BD")).format(Date())
            lower.contains("সময়") || lower.contains("কয়টা বাজে") || lower.contains("time now") ->
                SimpleDateFormat("hh:mm a", Locale("bn", "BD")).format(Date())
            lower.contains("তুমি কী পার") || lower.contains("তোমার ক্ষমতা") || lower.contains("what can you do") ->
                "Local Mode-এ আমি করতে পারি:\n• ব্যক্তিগত তথ্য মনে রাখা ও খোঁজা\n• কথোপকথনের নির্বাচিত তথ্য সংরক্ষণ\n• ফোনের ফোল্ডারে কোড ফাইল পড়া/লেখা (অনুমতি দিলে)\n• লোকাল রিমাইন্ডার\n• অনুমোদিত Accessibility ট্যাপ/সোয়াইপ\n• ডিজাইন টেমপ্লেট তৈরি\n\nসাধারণ জটিল প্রশ্নের ChatGPT-স্তরের উত্তর দিতে স্থানীয় ভাষা মডেল লাগবে; এই Local Brain নিজে LLM নয়।"
            else -> {
                val math = Regex("^\\s*(-?\\d+(?:\\.\\d+)?)\\s*([+*/-])\\s*(-?\\d+(?:\\.\\d+)?)\\s*[=?]?$").matchEntire(text)
                if (math != null) {
                    val a = math.groupValues[1].toDouble()
                    val b = math.groupValues[3].toDouble()
                    val result = when (math.groupValues[2]) {
                        "+" -> a + b
                        "-" -> a - b
                        "*" -> a * b
                        "/" -> if (b == 0.0) return "আসসালামু আলাইকুম। শূন্য দিয়ে ভাগ করা যায় না।" else a / b
                        else -> return "আসসালামু আলাইকুম। হিসাবটি বুঝতে পারিনি।"
                    }
                    "উত্তর: $result"
                } else if (memories.isNotBlank()) {
                    "তোমার বার্তাটি পেয়েছি। প্রাসঙ্গিক লোকাল স্মৃতি পাওয়া গেছে:\n$memories\n\nআমি এখন API-বিহীন Local Mode-এ আছি; এই জটিল প্রশ্নের পূর্ণ উত্তর তৈরি করতে স্থানীয় ভাষা মডেল প্রয়োজন।"
                } else {
                    "তোমার নির্দেশটি বুঝতে আরও নির্দিষ্ট তথ্য দরকার। আমি এখন সম্পূর্ণ API-বিহীন Local Mode-এ আছি। লোকাল মেমোরি, রিমাইন্ডার, কোড Workspace, ডিজাইন টেমপ্লেট ও অনুমোদিত ফোন নিয়ন্ত্রণের কাজ সরাসরি করতে পারি।"
                }
            }
        }
        return "আসসালামু আলাইকুম। $answer"
    }
}
