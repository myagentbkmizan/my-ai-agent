package com.myagent.assistant

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local ChatGPT-style conversation list. Each conversation has an independent message history.
 * All data remains in app-private SharedPreferences.
 */
class ConversationStore(private val prefs: SharedPreferences) {
    companion object {
        private const val SESSIONS_KEY = "conversation_sessions_v1"
        private const val ACTIVE_KEY = "active_conversation_id"
        private const val MAX_SESSIONS = 40
        private const val MAX_MESSAGES = 100
    }

    @Synchronized
    fun sessions(): List<SessionSummary> {
        val data = readSessions()
        return (0 until data.length()).mapNotNull { i ->
            data.optJSONObject(i)?.let { item ->
                val id = item.optString("id")
                if (id.isBlank()) null else SessionSummary(
                    id = id,
                    title = item.optString("title", "নতুন চ্যাট"),
                    updatedAt = item.optLong("updatedAt")
                )
            }
        }.sortedByDescending { it.updatedAt }
    }

    @Synchronized
    fun activeId(): String {
        val saved = prefs.getString(ACTIVE_KEY, null)
        if (!saved.isNullOrBlank() && findSession(saved) != null) return saved
        val first = sessions().firstOrNull()
        if (first != null) {
            prefs.edit().putString(ACTIVE_KEY, first.id).apply()
            return first.id
        }
        return startNewChat()
    }

    @Synchronized
    fun startNewChat(): String {
        val id = UUID.randomUUID().toString()
        val data = readSessions()
        data.put(JSONObject()
            .put("id", id)
            .put("title", "নতুন চ্যাট")
            .put("updatedAt", System.currentTimeMillis())
            .put("messages", JSONArray()))
        while (data.length() > MAX_SESSIONS) data.remove(oldestIndex(data))
        prefs.edit().putString(SESSIONS_KEY, data.toString()).putString(ACTIVE_KEY, id).apply()
        return id
    }

    @Synchronized
    fun select(id: String): Boolean {
        if (findSession(id) == null) return false
        prefs.edit().putString(ACTIVE_KEY, id).apply()
        return true
    }

    @Synchronized
    fun addMessage(id: String, role: String, text: String, imageFileName: String? = null) {
        if (text.isBlank()) return
        val data = readSessions()
        val item = findSessionObject(data, id) ?: return
        val messages = item.optJSONArray("messages") ?: JSONArray()
        messages.put(JSONObject()
            .put("role", if (role == "user") "user" else "assistant")
            .put("text", text.take(6000))
            .put("timestamp", System.currentTimeMillis())
            .apply { if (!imageFileName.isNullOrBlank()) put("imageFileName", imageFileName) })
        while (messages.length() > MAX_MESSAGES) messages.remove(0)
        item.put("messages", messages)
        if (item.optString("title") == "নতুন চ্যাট" && role == "user") {
            item.put("title", text.replace(Regex("\\s+"), " ").take(36))
        }
        item.put("updatedAt", System.currentTimeMillis())
        prefs.edit().putString(SESSIONS_KEY, data.toString()).apply()
    }

    fun loadMessages(id: String): List<ChatMessage> {
        val item = findSession(id) ?: return emptyList()
        val messages = item.optJSONArray("messages") ?: JSONArray()
        return (0 until messages.length()).mapNotNull { i ->
            messages.optJSONObject(i)?.let { message ->
                val text = message.optString("text")
                if (text.isBlank()) null else ChatMessage(text, message.optString("role") == "user", message.optString("imageFileName").takeIf { it.isNotBlank() })
            }
        }
    }

    @Synchronized
    fun delete(id: String) {
        val old = readSessions()
        val kept = JSONArray()
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optString("id") != id) kept.put(item)
        }
        val editor = prefs.edit().putString(SESSIONS_KEY, kept.toString())
        if (prefs.getString(ACTIVE_KEY, null) == id) editor.remove(ACTIVE_KEY)
        editor.apply()
    }

    private fun findSession(id: String): JSONObject? = findSessionObject(readSessions(), id)

    private fun findSessionObject(data: JSONArray, id: String): JSONObject? {
        for (i in 0 until data.length()) {
            val item = data.optJSONObject(i) ?: continue
            if (item.optString("id") == id) return item
        }
        return null
    }

    private fun oldestIndex(data: JSONArray): Int {
        var index = 0
        var oldest = Long.MAX_VALUE
        for (i in 0 until data.length()) {
            val time = data.optJSONObject(i)?.optLong("updatedAt") ?: Long.MIN_VALUE
            if (time < oldest) { oldest = time; index = i }
        }
        return index
    }

    private fun readSessions(): JSONArray =
        runCatching { JSONArray(prefs.getString(SESSIONS_KEY, "[]") ?: "[]") }
            .getOrElse { JSONArray() }
}

data class SessionSummary(val id: String, val title: String, val updatedAt: Long)
