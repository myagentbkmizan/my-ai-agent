package com.myagent.assistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.core.content.ContextCompat

class FloatingSpeechResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val spoken = intent.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            .orEmpty()
        if (spoken.isBlank()) return
        val serviceIntent = Intent(context, FloatingAgentService::class.java).apply {
            action = FloatingAgentService.ACTION_VOICE_RESULT
            putExtra(FloatingAgentService.EXTRA_VOICE_TEXT, spoken)
        }
        runCatching { ContextCompat.startForegroundService(context, serviceIntent) }
    }
}
