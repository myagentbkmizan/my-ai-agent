package com.myagent.assistant

/** Normalizes spoken Bengali/English commands before the user reviews and sends them. */
object VoiceCommandRouter {
    fun normalize(transcript: String): String {
        val clean = transcript.trim().replace(Regex("\\s+"), " ")
        val lower = clean.lowercase()
        return when {
            lower in setOf("হোমে যাও", "go home", "home screen") -> "হোম"
            lower in setOf("পেছনে যাও", "ব্যাক যাও", "go back") -> "ব্যাক"
            lower in setOf("সাম্প্রতিক অ্যাপ দেখাও", "recent apps") -> "রিসেন্টস"
            lower in setOf("স্ক্রিন পড়ে শোনাও", "স্ক্রিন পড়ো", "read screen") -> "স্ক্রিন পড়ো"
            lower.startsWith("মনে রাখো ") -> clean
            lower.startsWith("রিমাইন্ডার ") -> clean
            else -> clean
        }
    }
}
