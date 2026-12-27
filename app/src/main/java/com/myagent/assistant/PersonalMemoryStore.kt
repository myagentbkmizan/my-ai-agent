package com.myagent.assistant

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Fully on-device personal memory. No ChatGPT/OpenAI connection or external memory service.
 * Stores explicit facts and a bounded recent-chat history in the app's private preferences.
 */
class PersonalMemoryStore(private val prefs: SharedPreferences) {
    companion object {
        private const val FACTS_KEY = "personal_memory_v2"
        private const val HISTORY_KEY = "personal_chat_history"
        private const val MAX_FACTS = 100
        private const val MAX_HISTORY = 100
    }

    @Synchronized
    fun remember(raw: String): String {
        val fact = raw.trim().take(600)
        if (fact.isBlank()) return "কী মনে রাখব, সেটি লিখে দাও।"
        val facts = readFacts()
        val exists = (0 until facts.length()).any {
            facts.optJSONObject(it)?.optString("text")?.equals(fact, true) == true
        }
        if (exists) return "এই তথ্যটি আগে থেকেই ব্যক্তিগত স্মৃতিতে আছে।"
        facts.put(JSONObject()
            .put("text", fact)
            .put("createdAt", System.currentTimeMillis())
            .put("updatedAt", System.currentTimeMillis())
            .put("category", categorize(fact)))
        while (facts.length() > MAX_FACTS) facts.remove(0)
        prefs.edit().putString(FACTS_KEY, facts.toString()).apply()
        return "ঠিক আছে, তথ্যটি এই ফোনে ব্যক্তিগত স্মৃতিতে সংরক্ষণ করেছি।"
    }

    @Synchronized
    fun forget(target: String): String {
        val key = target.trim()
        if (key.isBlank() || key.equals("সব", true) || key.equals("সবকিছু", true) || key.equals("all", true)) {
            prefs.edit().remove(FACTS_KEY).apply()
            return "এই অ্যাপের সব ব্যক্তিগত স্মৃতি মুছে দেওয়া হয়েছে।"
        }
        val old = readFacts()
        val kept = JSONArray()
        var removed = 0
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optString("text").contains(key, true)) removed++ else kept.put(item)
        }
        prefs.edit().putString(FACTS_KEY, kept.toString()).apply()
        return if (removed > 0) "$removedটি স্মৃতি মুছে দেওয়া হয়েছে।" else "এই শব্দের সঙ্গে মেলে এমন কোনো স্মৃতি পাওয়া যায়নি।"
    }

    fun listMemories(): String {
        val facts = readFacts()
        if (facts.length() == 0) return "এখনো কোনো ব্যক্তিগত স্মৃতি সংরক্ষিত নেই।"
        return (0 until facts.length()).mapNotNull { i ->
            facts.optJSONObject(i)?.let { "• [${it.optString("category")}] ${it.optString("text")}" }
        }.joinToString("\n")
    }

    fun context(): String {
        val facts = readFacts()
        if (facts.length() == 0) return ""
        return (0 until facts.length()).mapNotNull { i ->
            facts.optJSONObject(i)?.optString("text")?.takeIf { it.isNotBlank() }
        }.joinToString("\n") { "• $it" }.take(8000)
    }

    @Synchronized
    fun saveChat(role: String, text: String) {
        if (text.isBlank()) return
        val history = readHistory()
        history.put(JSONObject()
            .put("role", if (role == "user") "user" else "assistant")
            .put("text", text.take(6000))
            .put("timestamp", System.currentTimeMillis()))
        while (history.length() > MAX_HISTORY) history.remove(0)
        prefs.edit().putString(HISTORY_KEY, history.toString()).apply()
    }

    fun loadChat(): List<ChatMessage> {
        val history = readHistory()
        return (0 until history.length()).mapNotNull { i ->
            history.optJSONObject(i)?.let { item ->
                val role = item.optString("role")
                val text = item.optString("text")
                if (text.isBlank()) null else ChatMessage(text, role == "user")
            }
        }
    }

    fun clearChat() {
        prefs.edit().remove(HISTORY_KEY).apply()
    }

    private fun readFacts(): JSONArray =
        runCatching { JSONArray(prefs.getString(FACTS_KEY, "[]") ?: "[]") }
            .getOrElse { JSONArray() }

    private fun readHistory(): JSONArray =
        runCatching { JSONArray(prefs.getString(HISTORY_KEY, "[]") ?: "[]") }
            .getOrElse { JSONArray() }

    private fun categorize(text: String): String {
        val s = text.lowercase(Locale.ROOT)
        return when {
            listOf("পছন্দ", "ভালো লাগে", "prefer", "like").any { s.contains(it) } -> "পছন্দ"
            listOf("প্রজেক্ট", "অ্যাপ", "কাজ", "project").any(s::contains) -> "প্রজেক্ট"
            listOf("নাম", "আমাকে", "আমি", "my ").any(s::contains) -> "ব্যক্তিগত"
            else -> "অন্যান্য"
        }
    }
}
