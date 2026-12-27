package com.myagent.assistant

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import java.util.Locale

class WakeWordService : Service(), TextToSpeech.OnInitListener {
    companion object {
        const val ACTION_STOP = "com.myagent.assistant.STOP_WAKE_LISTENING"
        private const val CHANNEL_ID = "wake_word_channel"
        private const val NOTIFICATION_ID = 7301
    }
    private val handler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var handlingWakeWord = false
    private var destroyed = false

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        tts = TextToSpeech(this, this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIFICATION_ID, buildNotification("“হ্যালো এআই” বলার অপেক্ষায়"))
        destroyed = false
        startRecognition()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startRecognition() {
        if (destroyed || handlingWakeWord) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            updateNotification("এই ফোনে Speech Recognition পাওয়া যাচ্ছে না")
            handler.postDelayed({ startRecognition() }, 5000)
            return
        }
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { speech ->
                speech.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: android.os.Bundle?) { updateNotification("“হ্যালো এআই” শোনার অপেক্ষায়") }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {}
                    override fun onError(error: Int) {
                        if (!handlingWakeWord && !destroyed) handler.postDelayed({ startRecognition() }, if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1600 else 800)
                    }
                    override fun onResults(results: android.os.Bundle?) {
                        val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (isWakePhrase(phrase)) onWakePhrase() else handler.postDelayed({ startRecognition() }, 300)
                    }
                    override fun onPartialResults(partialResults: android.os.Bundle?) {
                        val phrase = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                        if (isWakePhrase(phrase)) onWakePhrase()
                    }
                    override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
                })
                val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                }
                speech.startListening(speechIntent)
            }
        } catch (_: Exception) {
            handler.postDelayed({ startRecognition() }, 1800)
        }
    }

    private fun isWakePhrase(text: String): Boolean {
        val normalized = text.lowercase(Locale.ROOT).replace(Regex("[\\s\\p{Punct}\\u200c\\u200d]+"), "")
        return normalized.contains("হ্যালোএআই") || normalized.contains("হ্যালোআই") || normalized.contains("হ্যালোএয়াই")
    }

    private fun onWakePhrase() {
        if (handlingWakeWord || destroyed) return
        handlingWakeWord = true
        try { recognizer?.cancel() } catch (_: Exception) {}
        updateNotification("ডাক শুনেছি — উত্তর দিচ্ছি")
        if (ttsReady && tts != null) {
            tts?.speak("হ্যাঁ, আমি আছি। বলো, কী করতে হবে?", TextToSpeech.QUEUE_FLUSH, null, "wake-reply")
        } else {
            handlingWakeWord = false
            handler.postDelayed({ startRecognition() }, 1000)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val result = tts?.setLanguage(Locale("bn", "BD"))
            ttsReady = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    if (utteranceId == "wake-reply") handler.post {
                        handlingWakeWord = false
                        handler.postDelayed({ startRecognition() }, 500)
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    handlingWakeWord = false
                    handler.postDelayed({ startRecognition() }, 1000)
                }
            })
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "AI wake-word listening", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Shows when My AI Agent listens for the wake phrase"
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val stopIntent = Intent(this, WakeWordService::class.java).setAction(ACTION_STOP)
        val pending = PendingIntent.getService(this, 7302, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("My AI Agent সক্রিয়")
            .setContentText(message)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "শোনা বন্ধ", pending)
            .build()
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification(message))
    }

    override fun onDestroy() {
        destroyed = true
        handler.removeCallbacksAndMessages(null)
        try { recognizer?.cancel(); recognizer?.destroy() } catch (_: Exception) {}
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}