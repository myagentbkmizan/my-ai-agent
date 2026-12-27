package com.myagent.assistant

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class LocalReminder(val id: String, val title: String, val triggerAt: Long)

/** Local reminders; no cloud or paid API. Uses inexact alarms to avoid exact-alarm special access. */
class LocalTaskEngine(private val context: Context) {
    companion object {
        const val ACTION_FIRE = "com.myagent.assistant.REMINDER_FIRE"
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_TITLE = "reminder_title"
        private const val KEY = "local_reminders_v1"
        private const val CHANNEL = "my_agent_reminders"
    }

    fun schedule(title: String, triggerAt: Long): LocalReminder? {
        val clean = title.trim().take(180)
        if (clean.isBlank() || triggerAt <= System.currentTimeMillis()) return null
        val id = UUID.randomUUID().toString()
        val item = LocalReminder(id, clean, triggerAt)
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_FIRE
            putExtra(EXTRA_ID, id)
            putExtra(EXTRA_TITLE, clean)
        }
        val pending = PendingIntent.getBroadcast(context, id.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        val data = read().put(JSONObject().put("id", id).put("title", clean).put("triggerAt", triggerAt))
        context.getSharedPreferences("agent", 0).edit().putString(KEY, data.toString()).apply()
        return item
    }

    fun list(): List<LocalReminder> {
        val data = read()
        return (0 until data.length()).mapNotNull { i ->
            data.optJSONObject(i)?.let { LocalReminder(it.optString("id"), it.optString("title"), it.optLong("triggerAt")) }
        }.filter { it.triggerAt > System.currentTimeMillis() }.sortedBy { it.triggerAt }
    }

    fun cancel(id: String): Boolean {
        val prefs = context.getSharedPreferences("agent", 0)
        val old = read()
        val keep = JSONArray()
        var found = false
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optString("id") == id) {
                found = true
                val intent = Intent(context, ReminderReceiver::class.java).apply { action = ACTION_FIRE }
                PendingIntent.getBroadcast(context, id.hashCode(), intent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let {
                    (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(it)
                    it.cancel()
                }
            } else keep.put(item)
        }
        prefs.edit().putString(KEY, keep.toString()).apply()
        return found
    }

    internal fun removeFinished(id: String) {
        val old = read()
        val keep = JSONArray()
        for (i in 0 until old.length()) {\n            val item = old.optJSONObject(i) ?: continue\n            if (item.optString("id") != id) keep.put(item)\n        }
        context.getSharedPreferences("agent", 0).edit().putString(KEY, keep.toString()).apply()
    }

    private fun read() = runCatching {
        JSONArray(context.getSharedPreferences("agent", 0).getString(KEY, "[]") ?: "[]")
    }.getOrElse { JSONArray() }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != LocalTaskEngine.ACTION_FIRE) return
        val title = intent.getStringExtra(LocalTaskEngine.EXTRA_TITLE) ?: "নতুন রিমাইন্ডার"
        val id = intent.getStringExtra(LocalTaskEngine.EXTRA_ID) ?: ""
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel("my_agent_reminders", "My AI Agent reminders", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, "my_agent_reminders")
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("My AI Agent")
            .setContentText(title)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(id.hashCode(), notification)
        LocalTaskEngine(context).removeFinished(id)
    }
}
