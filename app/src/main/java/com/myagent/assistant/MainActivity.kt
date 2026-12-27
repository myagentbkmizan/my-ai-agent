package com.myagent.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AssistantScreen() } }
    }
}

private data class ChatMessage(val text: String, val fromUser: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssistantScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("agent", 0) }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "https://my-ai-agent-api.asifkhanmubin70.workers.dev") ?: "https://my-ai-agent-api.asifkhanmubin70.workers.dev") }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Cloudflare AI backend প্রস্তুত।") }
    val messages = remember { mutableStateListOf(ChatMessage("আসসালামু আলাইকুম! আমি My AI Agent। Cloudflare AI backend-এ সংযুক্ত হতে প্রস্তুত।", false)) }
    val scope = rememberCoroutineScope()
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var voiceEnabled by remember { mutableStateOf(prefs.getBoolean("voice_enabled", true)) }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) { }
        tts = engine
        onDispose { engine.stop(); engine.shutdown(); tts = null }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) draft = spoken
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "আপনার নির্দেশ বলুন")
            }
            runCatching { speechLauncher.launch(intent) }.onFailure { status = "এই ডিভাইসে Speech Recognition পাওয়া যায়নি।" }
        } else status = "ভয়েস ব্যবহারের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।"
    }

    fun sendMessage() {
        val text = draft.trim()
        if (text.isEmpty() || busy) return
        if (!endpoint.startsWith("https://")) {
            status = "নিরাপদ HTTPS backend URL দিন।"
            return
        }
        messages.add(ChatMessage(text, true))
        draft = ""
        busy = true
        status = "AI উত্তর তৈরি করছে…"
        val conversation = messages.filterNot { !it.fromUser && it.text.startsWith("আসসালামু আলাইকুম!") }.takeLast(16)
        scope.launch {
            try {
                val reply = withContext(Dispatchers.IO) {
                    val base = endpoint.trim().trimEnd('/')
                    val connection = (URL("$base/chat").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 15000
                        readTimeout = 60000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    try {
                        val history = JSONArray()
                        conversation.forEach { item ->
                            history.put(JSONObject().put("role", if (item.fromUser) "user" else "model").put("text", item.text))
                        }
                        val requestBody = JSONObject().put("message", text).put("history", history)
                        connection.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }
                        val code = connection.responseCode
                        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                        val body = stream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        if (code !in 200..299) throw IllegalStateException(json.optString("error", "সার্ভার সমস্যা ($code)"))
                        json.optString("reply").ifBlank { "AI কোনো উত্তর দেয়নি।" }
                    } finally { connection.disconnect() }
                }
                messages.add(ChatMessage(reply, false))
                status = "সংযুক্ত"
                if (voiceEnabled) {
                    tts?.language = Locale("bn", "BD")
                    tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "agent-reply")
                }
            } catch (e: Exception) {
                messages.add(ChatMessage("দুঃখিত, সংযোগে সমস্যা হয়েছে: ${e.message ?: "অজানা সমস্যা"}", false))
                status = "সংযোগ ব্যর্থ"
            } finally { busy = false }
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = {
            Column {
                Text("My AI Agent", fontWeight = FontWeight.Bold)
                Text(status, style = MaterialTheme.typography.labelSmall)
            }
        }, actions = {
            TextButton(onClick = {
                voiceEnabled = !voiceEnabled
                prefs.edit().putBoolean("voice_enabled", voiceEnabled).apply()
                if (!voiceEnabled) tts?.stop()
            }) {
                Text(if (voiceEnabled) "ভয়েস চালু" else "ভয়েস বন্ধ")
            }
            TextButton(onClick = { tts?.stop() }) {
                Text("থামাও")
            }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            OutlinedTextField(
                value = endpoint, onValueChange = { endpoint = it; prefs.edit().putString("endpoint", it).apply() },
                label = { Text("AI Backend HTTPS URL") },
                placeholder = { Text("https://your-server.example.com") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                        Surface(
                            color = if (message.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 300.dp)
                        ) { Text(message.text, Modifier.padding(12.dp)) }
                    }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f),
                    placeholder = { Text("বাংলায় লিখুন…") }, maxLines = 4
                )
                IconButton(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                        }
                        runCatching { speechLauncher.launch(intent) }.onFailure { status = "Speech Recognition চালু করা যায়নি।" }
                    } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Icon(Icons.Default.Mic, contentDescription = "ভয়েস ইনপুট") }
                IconButton(onClick = { sendMessage() }, enabled = !busy && draft.isNotBlank()) {
                    Icon(Icons.Default.Send, contentDescription = "পাঠান")
                }
            }
            Text("ফোনের অন্য অ্যাপ নিয়ন্ত্রণ এখনো যুক্ত হয়নি; Accessibility অনুমতি ও আলাদা নিরাপদ বাস্তবায়ন প্রয়োজন।", style = MaterialTheme.typography.labelSmall)
        }
    }
}
