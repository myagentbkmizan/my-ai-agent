package com.myagent.assistant

import java.util.Locale

/** Normalizes spoken Bengali/English commands before the user reviews and sends them. */
object VoiceCommandRouter {
    fun normalize(transcript: String): String {
        val clean = transcript.trim().replace(Regex("\\s+"), " ")
        if (clean.isBlank()) return ""
        val lower = clean.lowercase(Locale.ROOT)
            .trimEnd('.', '!', '?', '।', ' ')
        val tap = Regex("^(?:ট্যাপ করো|ট্যাপ|tap)\\s*[:：]?\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,， ]\\s*(-?\\d+(?:\\.\\d+)?)$", RegexOption.IGNORE_CASE).matchEntire(lower)
        if (tap != null) return "ট্যাপ: ${tap.groupValues[1]},${tap.groupValues[2]}"
        val swipe = Regex("^(?:সোয়াইপ করো|সোয়াইপ করো|সোয়াইপ|সোয়াইপ|swipe)\\s*[:：]?\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,， ]\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,， ]\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,， ]\\s*(-?\\d+(?:\\.\\d+)?)$", RegexOption.IGNORE_CASE).matchEntire(lower)
        if (swipe != null) return "সোয়াইপ: ${(1..4).joinToString(",") { swipe.groupValues[it] }}"
        return when {
            lower in setOf("হোমে যাও", "হোম স্ক্রিনে যাও", "go home", "home screen", "take me home") -> "হোম"
            lower in setOf("পেছনে যাও", "ব্যাক যাও", "পিছনে যাও", "go back", "back") -> "ব্যাক"
            lower in setOf("সাম্প্রতিক অ্যাপ দেখাও", "রিসেন্ট অ্যাপ দেখাও", "recent apps", "show recent apps", "open recent apps") -> "রিসেন্টস"
            lower in setOf("স্ক্রিন পড়ে শোনাও", "স্ক্রিন পড়ে শোনাও", "স্ক্রিন পড়ো", "স্ক্রিনের লেখা পড়ে শোনাও", "স্ক্রিনে কী আছে", "স্ক্রিনে কি আছে", "read screen", "read what's on screen") -> "স্ক্রিন পড়ো"
            lower in setOf("নিচে স্ক্রল", "নিচে স্ক্রল করো", "scroll down") -> "নিচে স্ক্রল করো"
            lower in setOf("উপরে স্ক্রল", "উপরে স্ক্রল করো", "scroll up") -> "উপরে স্ক্রল করো"
            lower.startsWith("মনে রাখো ") || lower.startsWith("মনে রেখো ") -> clean
            lower.startsWith("রিমাইন্ডার ") || lower.startsWith("মনে করিয়ে দিও ") -> clean
            else -> clean
        }
    }
}
