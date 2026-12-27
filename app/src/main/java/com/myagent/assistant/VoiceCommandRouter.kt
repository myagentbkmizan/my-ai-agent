package com.myagent.assistant

import java.util.Locale

/** Normalizes spoken Bengali/English commands before the user reviews and sends them. */
object VoiceCommandRouter {
    fun normalize(transcript: String): String {
        val clean = transcript.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) return ""
        val lower = clean.lowercase(Locale.ROOT)
            .trimEnd('.', '!', '?', '।', ' ')
        return when {
            lower in setOf("হোমে যাও", "হোম স্ক্রিনে যাও", "go home", "home screen", "take me home") -> "হোম"
            lower in setOf("পেছনে যাও", "ব্যাক যাও", "পিছনে যাও", "go back", "back") -> "ব্যাক"
            lower in setOf("সাম্প্রতিক অ্যাপ দেখাও", "রিসেন্ট অ্যাপ দেখাও", "recent apps", "show recent apps", "open recent apps") -> "রিসেন্টস"
            lower in setOf("স্ক্রিন পড়ে শোনাও", "স্ক্রিন পড়ে শোনাও", "স্ক্রিন পড়ো", "স্ক্রিনের লেখা পড়ে শোনাও", "read screen", "read what's on screen") -> "স্ক্রিন পড়ো"
            lower.startsWith("মনে রাখো ") || lower.startsWith("মনে রেখো ") -> clean
            lower.startsWith("রিমাইন্ডার ") || lower.startsWith("মনে করিয়ে দিও ") -> clean
            else -> clean
        }
    }
}
