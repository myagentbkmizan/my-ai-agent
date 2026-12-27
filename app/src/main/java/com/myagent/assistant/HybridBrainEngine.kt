package com.myagent.assistant

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * API-free personal brain index. Facts, episodes and user knowledge stay on this device.
 * This is deterministic retrieval, not a language model.
 */
class HybridBrainEngine(private val prefs: SharedPreferences) {
    companion object {
        private const val KEY = "hybrid_brain_records_v1"
        private const val LIMIT = 600
        private const val MAX_CONTEXT = 9000
    }

    @Synchronized
    fun learn(text: String, kind: String = "fact", source: String = "user"): Boolean {
        val value = text.trim().take(HybridBrainPolicy.MAX_RECORD_CHARS)
        if (!HybridBrainPolicy.acceptsRecordLength(value.length) || isSensitive(value)) return false
        val records = read()
        val normalized = normalize(value)
        for (i in 0 until records.length()) {
            val old = records.optJSONObject(i) ?: continue
            if (normalize(old.optString("text")) == normalized) {
                old.put("hits", old.optInt("hits", 0) + 1)
                    .put("updatedAt", System.currentTimeMillis())
                prefs.edit().putString(KEY, records.toString()).apply()
                return true
            }
        }
        records.put(JSONObject()
            .put("id", "m_" + System.currentTimeMillis().toString(36) + "_" + records.length())
            .put("text", value)
            .put("kind", kind.take(32))
            .put("source", source.take(32))
            .put("createdAt", System.currentTimeMillis())
            .put("updatedAt", System.currentTimeMillis())
            .put("hits", 0)
            .put("pinned", false))
        while (records.length() > LIMIT) records.remove(oldestUnpinned(records))
        prefs.edit().putString(KEY, records.toString()).apply()
        return true
    }

    /** Conservative capture: only explicit first-person facts/preferences are learned automatically. */
    fun observeConversation(role: String, text: String): Int {
        if (role != "user") return 0
        val clean = text.trim()
        if (clean.length !in 8..700 || isSensitive(clean)) return 0
        val patterns = listOf(
            Regex("(?:আমার নাম|আমাকে বলে|my name is)\\s*[:：]?\\s*([^.!?।]{2,80})", RegexOption.IGNORE_CASE),
            Regex("(?:আমি পছন্দ করি|আমার পছন্দ|আমি চাই সবসময়|i prefer|i like)\\s*[:：]?\\s*([^.!?।]{3,180})", RegexOption.IGNORE_CASE),
            Regex("(?:আমার লক্ষ্য|আমার প্রজেক্ট|my goal|my project is)\\s*[:：]?\\s*([^.!?।]{3,180})", RegexOption.IGNORE_CASE)
        )
        var saved = 0
        val meaningful = listOf("প্রজেক্ট", "প্রকল্প", "পরিকল্পনা", "সিদ্ধান্ত", "সমস্যা", "লক্ষ্য", "i want", "my project", "my goal").any { clean.lowercase(Locale.ROOT).contains(it) }
        if (meaningful && learn(clean, "episode", "conversation")) saved++
        patterns.forEach { pattern ->
            pattern.findAll(clean).forEach { match ->
                val fact = match.value.trim()
                if (learn(fact, if (fact.contains("পছন্দ") || fact.contains("prefer")) "preference" else "profile", "conversation")) saved++
            }
        }
        return saved
    }

    fun recall(query: String, limit: Int = 8): List<String> {
        require(HybridBrainPolicy.acceptsQueryLength(query.length)) {
            "মেমোরি সার্চের query সর্বোচ্চ ৫০০ অক্ষরের হতে পারবে।"
        }
        if (limit <= 0) return emptyList()
        require(HybridBrainPolicy.acceptsRecallLimit(limit)) {
            "একবারে সর্বোচ্চ ২০টি স্মৃতি ফেরত নেওয়া যাবে।"
        }
        val terms = tokenize(query)
        val records = read()
        val now = System.currentTimeMillis()
        val ranked = (0 until records.length()).mapNotNull { i ->
            val item = records.optJSONObject(i) ?: return@mapNotNull null
            val text = item.optString("text").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val body = tokenize(text)
            val overlap = terms.sumOf { term -> if (term in body) 2.0 else if (body.any { it.contains(term) || term.contains(it) && it.length > 3 }) 0.5 else 0.0 }
            val ageDays = ((now - item.optLong("updatedAt", now)).coerceAtLeast(0) / 86_400_000.0)
            val recency = 1.0 / (1.0 + ageDays / 45.0)
            val score = if (terms.isEmpty()) 1.0 else overlap + recency * 0.25 + if (item.optBoolean("pinned")) 2.0 else 0.0
            if (terms.isNotEmpty() && overlap == 0.0 && !item.optBoolean("pinned")) null
            else Triple(text, score, item)
        }.sortedByDescending { it.second }.take(limit)
        ranked.forEach { it.third.put("hits", it.third.optInt("hits", 0) + 1).put("updatedAt", now) }
        if (ranked.isNotEmpty()) prefs.edit().putString(KEY, records.toString()).apply()
        return ranked.map { it.first }
    }

    fun context(query: String): String = recall(query).joinToString("\n") { "• $it" }.take(MAX_CONTEXT)

    @Synchronized
    fun remove(query: String): Int {
        require(HybridBrainPolicy.acceptsQueryLength(query.length)) {
            "মেমোরি মুছতে দেওয়া query সর্বোচ্চ ৫০০ অক্ষরের হতে পারবে।"
        }
        val old = read()
        val keep = JSONArray()
        var removed = 0
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (query.isBlank() || item.optString("text").contains(query, true)) removed++ else keep.put(item)
        }
        prefs.edit().putString(KEY, keep.toString()).apply()
        return removed
    }

    fun exportJson(): String = JSONObject()
        .put("schema", "my-ai-hybrid-brain")
        .put("version", 1)
        .put("exportedAt", System.currentTimeMillis())
        .put("records", read()).toString(2)

    @Synchronized
    fun importJson(raw: String): Int {
        if (!HybridBrainPolicy.acceptsImportLength(raw.length)) return 0
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return 0
        if (root.optString("schema") != "my-ai-hybrid-brain") return 0
        val incoming = root.optJSONArray("records") ?: return 0
        var count = 0
        for (i in 0 until incoming.length()) {
            val item = incoming.optJSONObject(i) ?: continue
            if (learn(item.optString("text"), item.optString("kind", "fact"), "import")) count++
        }
        return count
    }

    fun count(): Int = read().length()

    private fun read() = runCatching { JSONArray(prefs.getString(KEY, "[]") ?: "[]") }.getOrElse { JSONArray() }
    private fun normalize(value: String) = value.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]"), "")
    private fun tokenize(value: String) = value.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 1 }.toSet()
    private fun isSensitive(value: String): Boolean {
        val s = value.lowercase(Locale.ROOT)
        return listOf("password", "পাসওয়ার্ড", "পাসওয়ার্ড", "api key", "secret", "otp", "pin code", "কার্ড নম্বর", "bank account").any(s::contains)
    }
    private fun oldestUnpinned(records: JSONArray): Int {
        var selected = 0
        var oldest = Long.MAX_VALUE
        for (i in 0 until records.length()) {
            val item = records.optJSONObject(i) ?: continue
            if (item.optBoolean("pinned")) continue
            val time = item.optLong("updatedAt", 0)
            if (time < oldest) { oldest = time; selected = i }
        }
        return selected
    }
}
