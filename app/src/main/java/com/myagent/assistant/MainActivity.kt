package com.myagent.assistant

import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import java.io.File
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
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
import java.util.zip.ZipInputStream
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { AssistantScreen() } }
    }
}

data class ChatMessage(val text: String, val fromUser: Boolean, val imageFileName: String? = null)

private fun muntasirGreeting(text: String): String = if (text.startsWith("আসসালামু আলাইকুম")) text else "আসসালামু আলাইকুম। $text"
private data class AgentAttachment(val name: String, val mime: String, val data: String, val extractedText: String)

private fun compressImageForAi(bytes: ByteArray): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    var sample = 1
    while (bounds.outWidth / sample > 2560 || bounds.outHeight / sample > 2560) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        ?: throw IllegalStateException("ছবিটি ডিকোড করা যায়নি।")
    val scale = minOf(1f, 1280f / maxOf(bitmap.width, bitmap.height).toFloat())
    val scaled = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1), true) else bitmap
    val compressed = java.io.ByteArrayOutputStream().use { out ->
        scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
        out.toByteArray()
    }
    if (scaled !== bitmap) scaled.recycle()
    bitmap.recycle()
    return compressed
}

private fun xmlText(xml: String): String = xml
    .replace(Regex("<(w:)?(p|row|si|t|v|c|sheetData|tr|td)[^>]*>", RegexOption.IGNORE_CASE), " ")
    .replace(Regex("<[^>]+>"), " ")
    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
    .replace("&quot;", "\"").replace("&#39;", "'")
    .replace(Regex("\\s+"), " ").trim()

private fun extractZipText(bytes: ByteArray, filename: String): String {
    val output = StringBuilder()
    ZipInputStream(bytes.inputStream()).use { zip ->
        var entry = zip.nextEntry
        while (entry != null && output.length < 50000) {
            val path = entry.name.lowercase(Locale.ROOT)
            val wanted = when {
                filename.endsWith(".docx", true) -> path == "word/document.xml"
                filename.endsWith(".xlsx", true) -> path == "xl/sharedstrings.xml" || path.matches(Regex("xl/worksheets/sheet[0-9]+\\.xml"))
                else -> path.endsWith(".txt") || path.endsWith(".csv") || path.endsWith(".json") || path.endsWith(".md") || path.endsWith(".xml") || path.endsWith(".kt") || path.endsWith(".java") || path.endsWith(".js") || path.endsWith(".py")
            }
            if (!entry.isDirectory && wanted) {
                val content = zip.readBytes().toString(Charsets.UTF_8)
                output.append("\n[").append(entry.name).append("]\n")
                    .append(if (path.endsWith(".xml")) xmlText(content) else content.take(20000))
                    .append("\n")
            }
            zip.closeEntry()
            entry = zip.nextEntry
        }
    }
    return output.toString().take(50000)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AssistantScreen() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("agent", 0) }
    var endpoint by remember { mutableStateOf(prefs.getString("endpoint", "https://my-ai-agent-api.asifkhanmubin70.workers.dev") ?: "https://my-ai-agent-api.asifkhanmubin70.workers.dev") }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("মুনতাসীর প্রস্তুত। AI সংযোগ যাচাই হচ্ছে…") }
    var selectedProvider by remember {
        val migrationNeeded = prefs.getInt("provider_migration_version", 0) < 2
        val savedProvider = prefs.getString("ai_provider", "gemini") ?: "gemini"
        mutableStateOf(if (migrationNeeded && savedProvider == "local") "gemini" else savedProvider)
    }
    var providerMenuExpanded by remember { mutableStateOf(false) }
    var imageMode by remember { mutableStateOf(false) }
    var searchMode by remember { mutableStateOf(false) }
    var providerStatus by remember { mutableStateOf("AI Provider সংযোগের অবস্থা যাচাই হচ্ছে…") }
    val offlineLlm = remember { OfflineLlmEngine(context) }
    var offlineModelPresent by remember { mutableStateOf(false) }
    var offlineModelReady by remember { mutableStateOf(false) }
    var offlineModelBusy by remember { mutableStateOf(false) }
    var offlineModelProgress by remember { mutableIntStateOf(0) }
    var offlineModelStatus by remember { mutableStateOf("Qwen3 Offline Model এখনো ডাউনলোড হয়নি।") }
    var attachment by remember { mutableStateOf<AgentAttachment?>(null) }
    var generatedFileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingImageSaveName by remember { mutableStateOf<String?>(null) }
    val memoryStore = remember { PersonalMemoryStore(prefs) }
    val hybridBrain = remember { HybridBrainEngine(prefs) }
    val personalBrain = remember { PersonalBrainOrchestrator() }
    val autonomousController = remember { AutonomousAgentController() }
    val taskEngine = remember { LocalTaskEngine(context) }
    var projectFolderUri by remember { mutableStateOf(prefs.getString("project_folder_uri", null)) }
    val conversationStore = remember { ConversationStore(prefs) }
    val initialChatId = remember {
        if (conversationStore.sessions().isNotEmpty()) conversationStore.activeId()
        else {
            val id = conversationStore.startNewChat()
            memoryStore.loadChat().forEach { old -> conversationStore.addMessage(id, if (old.fromUser) "user" else "assistant", old.text) }
            id
        }
    }
    var currentChatId by remember { mutableStateOf(initialChatId) }
    val sessions = remember { mutableStateListOf<SessionSummary>().apply { addAll(conversationStore.sessions()) } }
    val messages = remember { mutableStateListOf<ChatMessage>().apply {
        addAll(conversationStore.loadMessages(currentChatId))
        if (isEmpty()) add(ChatMessage("আসসালামু আলাইকুম। আমি মুনতাসীর বলতেছি, আপনাকে কিভাবে সাহায্য করতে পারি?", false))
    } }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    var voiceEnabled by remember { mutableStateOf(prefs.getBoolean("voice_enabled", true)) }
    var wakeEnabled by remember { mutableStateOf(prefs.getBoolean("wake_enabled", false)) }

    LaunchedEffect(Unit) {
        offlineModelPresent = offlineLlm.isModelPresent()
        if (offlineModelPresent) offlineModelStatus = "Qwen3 মডেল ফোনে সংরক্ষিত • Load করলে অফলাইনে চলবে।"
        if (prefs.getInt("provider_migration_version", 0) < 2) {
            val savedProvider = prefs.getString("ai_provider", "gemini") ?: "gemini"
            val migratedProvider = if (savedProvider == "local") "gemini" else selectedProvider
            prefs.edit().putInt("provider_migration_version", 2).putString("ai_provider", migratedProvider).apply()
            if (selectedProvider != migratedProvider) selectedProvider = migratedProvider
        }
    }

    LaunchedEffect(endpoint) {
        providerStatus = "Cloudflare AI সংযোগ যাচাই হচ্ছে…"
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val base = endpoint.trim().trimEnd('/')
                require(base.startsWith("https://")) { "HTTPS backend URL দিন।" }
                val connection = (URL(base + "/health").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                try {
                    val code = connection.responseCode
                    val raw = (if (code in 200..299) connection.inputStream else connection.errorStream).bufferedReader().use { it.readText() }
                    if (code !in 200..299) throw IllegalStateException("Backend HTTP " + code)
                    JSONObject(raw)
                } finally { connection.disconnect() }
            }
        }
        providerStatus = result.fold(
            onSuccess = { health -> if (health.optBoolean("geminiConfigured", false)) "Cloudflare সংযুক্ত • আসল AI Provider প্রস্তুত" else "Cloudflare সংযুক্ত, কিন্তু Worker Secrets-এ GEMINI_API_KEY নেই।" },
            onFailure = { error -> "Backend সংযোগ হয়নি: " + (error.message ?: "নেটওয়ার্ক সমস্যা") }
        )
    }

    DisposableEffect(offlineLlm) {
        onDispose { offlineLlm.close() }
    }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) { }
        tts = engine
        onDispose { engine.stop(); engine.shutdown(); tts = null }
    }

    fun loadOfflineModel() {
        if (!offlineModelPresent) {
            offlineModelStatus = "আগে মডেল ডাউনলোড করুন।"
            return
        }
        offlineModelBusy = true
        offlineModelStatus = "ফোনে Offline AI মডেল Load হচ্ছে…"
        offlineLlm.load { result ->
            offlineModelBusy = false
            result.fold(
                onSuccess = {
                    offlineModelReady = true
                    offlineModelStatus = "Qwen3 Offline AI প্রস্তুত • ইন্টারনেট ছাড়াই Text Chat চলবে।"
                    status = "পূর্ণ Offline Text AI চালু হয়েছে।"
                },
                onFailure = { error ->
                    offlineModelReady = false
                    offlineModelStatus = "মডেল চালু হয়নি: ${error.message ?: "অজানা সমস্যা"}"
                    status = "Offline AI Load ব্যর্থ"
                }
            )
        }
    }

    fun downloadOfflineModel() {
        if (offlineModelBusy) return
        offlineModelBusy = true
        offlineModelProgress = 0
        offlineModelStatus = "Qwen3 মডেল ডাউনলোড হচ্ছে • Wi-Fi ব্যবহার করুন…"
        offlineLlm.downloadModel(
            onProgress = { progress -> offlineModelProgress = progress },
            onComplete = { result ->
                result.fold(
                    onSuccess = {
                        offlineModelPresent = true
                        offlineModelStatus = "মডেল ডাউনলোড সম্পন্ন • এখন Load হচ্ছে…"
                        loadOfflineModel()
                    },
                    onFailure = { error ->
                        offlineModelBusy = false
                        offlineModelStatus = "ডাউনলোড ব্যর্থ: ${error.message ?: "নেটওয়ার্ক সমস্যা"}"
                        status = "Offline Model Download ব্যর্থ"
                    }
                )
            }
        )
    }

    fun startWakeListening() {
        val serviceIntent = Intent(context, WakeWordService::class.java)
        androidx.core.content.ContextCompat.startForegroundService(context, serviceIntent)
        wakeEnabled = true
        prefs.edit().putBoolean("wake_enabled", true).apply()
        status = "“হ্যালো এআই” শোনার সেবা চালু হয়েছে।"
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
            projectFolderUri = uri.toString()
            prefs.edit().putString("project_folder_uri", uri.toString()).apply()
            status = "কোড Workspace ফোল্ডার নির্বাচন হয়েছে।"
        }
    }
    val brainExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(hybridBrain.exportJson().toByteArray(Charsets.UTF_8)) }
                    ?: throw IllegalStateException("ফাইল লেখা যায়নি")
                status = "Personal Brain Export সম্পন্ন হয়েছে।"
            }.onFailure { status = "Export ব্যর্থ: ${it.message}" }
        }
    }
    val brainImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: throw IllegalStateException("ফাইল পড়া যায়নি")
                val count = hybridBrain.importJson(raw)
                status = "Personal Brain-এ ${count}টি স্মৃতি Import হয়েছে।"
            }.onFailure { status = "Import ব্যর্থ: ${it.message}" }
        }
    }

    val excelExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
    ) { uri: Uri? ->
        if (uri != null) runCatching {
            val bytes = generatedFileBytes ?: throw IllegalStateException("Excel ডেটা পাওয়া যায়নি।")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("Excel ফাইল লেখা যায়নি।")
            status = "বাস্তব XLSX ফাইল তৈরি ও সংরক্ষণ হয়েছে।"
        }.onFailure { status = "Excel সংরক্ষণ ব্যর্থ: ${it.message}" }
        generatedFileBytes = null
    }
    val pdfExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) runCatching {
            val bytes = generatedFileBytes ?: throw IllegalStateException("PDF ডেটা পাওয়া যায়নি।")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw IllegalStateException("PDF ফাইল লেখা যায়নি।")
            status = "বাস্তব PDF ফাইল তৈরি ও সংরক্ষণ হয়েছে।"
        }.onFailure { status = "PDF সংরক্ষণ ব্যর্থ: ${it.message}" }
        generatedFileBytes = null
    }

    val imageSaveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri: Uri? ->
        val fileName = pendingImageSaveName
        if (uri != null && fileName != null) runCatching {
            val source = File(context.filesDir, fileName)
            require(source.isFile) { "তৈরি ছবির ফাইল পাওয়া যায়নি।" }
            context.contentResolver.openOutputStream(uri)?.use { output -> source.inputStream().use { it.copyTo(output) } }
                ?: throw IllegalStateException("ছবি সংরক্ষণের ফাইল খোলা যায়নি।")
            status = "ছবিটি ফোনে সংরক্ষণ হয়েছে।"
        }.onFailure { status = "ছবি সংরক্ষণ ব্যর্থ: \${it.message}" }
        pendingImageSaveName = null
    }

    val wakePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startWakeListening()
        else status = "ওয়েক-ওয়ার্ডের জন্য মাইক্রোফোন অনুমতি প্রয়োজন।"
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        status = if (granted) "রিমাইন্ডার নোটিফিকেশন অনুমতি দেওয়া হয়েছে।" else "নোটিফিকেশন অনুমতি না থাকলে রিমাইন্ডার দেখানো নাও যেতে পারে।"
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
        if (uris.isNotEmpty()) scope.launch {
            try {
                if (uris.size > 30) throw IllegalStateException("একসাথে সর্বোচ্চ ৩০টি ছবি/ফাইল নির্বাচন করা যাবে।")
                status = "ফাইলগুলো যাচাই করা হচ্ছে…"
                val selected = withContext(Dispatchers.IO) {
                    var totalBytes = 0L
                    val names = mutableListOf<String>()
                    val textParts = mutableListOf<String>()
                    val modelFiles = JSONArray()
                    var modelPayloadBytes = 0
                    for (uri in uris) {
                        val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null } ?: "attachment"
                        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                            val out = java.io.ByteArrayOutputStream(); val buffer = ByteArray(64 * 1024)
                            while (true) { val n=input.read(buffer); if(n<0) break; totalBytes+=n; if(totalBytes>100L*1024L*1024L) throw IllegalStateException("সব ফাইল মিলিয়ে ১০০ MB সীমা অতিক্রম করেছে।"); out.write(buffer,0,n) }
                            out.toByteArray()
                        } ?: throw IllegalStateException("$name ফাইল খোলা যায়নি।")
                        val ext=name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                        val textExt=setOf("txt","md","csv","json","xml","html","htm","kt","java","js","ts","py","css","sql","log","yml","yaml")
                        val extracted=when { ext in textExt -> bytes.toString(Charsets.UTF_8).take(50000); ext == "xlsx" -> ExcelFileEngine.readText(bytes); ext == "pdf" -> PdfFileEngine.extractText(context, bytes); ext in setOf("docx","zip") -> extractZipText(bytes,name); else -> "" }
                        if(ext in setOf("docx","xlsx","zip") && extracted.isBlank()) throw IllegalStateException("$name ফাইলে পড়ার মতো টেক্সট পাওয়া যায়নি।")
                        if(extracted.isBlank() && !mime.startsWith("image/") && mime!="application/pdf") throw IllegalStateException("$name ফাইলের ধরন সমর্থিত নয়।")
                        if(mime.startsWith("image/")) {
                            val compressed = compressImageForAi(bytes)
                            modelPayloadBytes += compressed.size
                            if (modelPayloadBytes > 7 * 1024 * 1024) throw IllegalStateException("ছবিগুলো ফোনে ১০০ MB পর্যন্ত রাখা যাবে, তবে এক AI অনুরোধে পাঠানোর জন্য ছবির মোট সাইজ ৭ MB-এর মধ্যে রাখুন।")
                            modelFiles.put(JSONObject().put("mimeType", "image/jpeg").put("data", Base64.encodeToString(compressed, Base64.NO_WRAP)))
                        } else if (mime == "application/pdf") {
                            if (bytes.size > 7 * 1024 * 1024) throw IllegalStateException("PDF ফাইলটি ৭ MB-এর বড়। AI বিশ্লেষণের জন্য ছোট PDF দিন।")
                            modelPayloadBytes += bytes.size
                            modelFiles.put(JSONObject().put("mimeType", "application/pdf").put("data", Base64.encodeToString(bytes, Base64.NO_WRAP)))
                        }
                        names.add(name)
                        if(extracted.isNotBlank()) textParts.add("[$name]\n$extracted")
                    }
                    AgentAttachment(names.joinToString(", "), "application/json", modelFiles.toString(), textParts.joinToString("\n\n"))
                }
                // Keep previously selected files when the user adds another batch.
                val previous = attachment
                val merged = if (previous == null) selected else {
                    val oldFiles = JSONArray(previous.data)
                    val newFiles = JSONArray(selected.data)
                    val oldCount = previous.name.split(", ").count { it.isNotBlank() }
                    val newCount = selected.name.split(", ").count { it.isNotBlank() }
                    if (oldCount + newCount > 30) throw IllegalStateException("আগের ফাইলসহ সর্বোচ্চ ৩০টি ছবি/ফাইল রাখা যাবে। আগে কিছু ফাইল বাদ দিন।")
                    for (i in 0 until newFiles.length()) oldFiles.put(newFiles.getJSONObject(i))
                    AgentAttachment(
                        listOf(previous.name, selected.name).filter { it.isNotBlank() }.joinToString(", "),
                        "application/json",
                        oldFiles.toString(),
                        listOf(previous.extractedText, selected.extractedText).filter { it.isNotBlank() }.joinToString("\n\n")
                    )
                }
                val mergedPayloadBytes = JSONArray(merged.data).let { files ->
                    (0 until files.length()).sumOf { index ->
                        val encoded = files.optJSONObject(index)?.optString("data").orEmpty()
                        ((encoded.length * 3L) / 4L).toInt()
                    }
                }
                if (mergedPayloadBytes > 7 * 1024 * 1024) {
                    throw IllegalStateException("সব নির্বাচিত ছবি/PDF মিলিয়ে AI পাঠানোর ৭ MB সীমা অতিক্রম করেছে। কম ছবি নির্বাচন করুন বা ছোট ফাইল দিন।")
                }
                attachment = merged
                val totalCount = merged.name.split(", ").count { it.isNotBlank() }
                status = "${totalCount}টি ফাইল সংযুক্ত • সর্বোচ্চ ৩০টি • ফোনে মোট ১০০ MB পর্যন্ত"
            } catch(e:Exception) { status=e.message ?: "ফাইল সংযুক্ত করা যায়নি।" }
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) draft = VoiceCommandRouter.normalize(spoken)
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

    fun processFileCreationCommand(text: String): String? {
        val excel = Regex("^(?:এক্সেল|excel) তৈরি করো?\\s*[:：]\\s*([\\s\\S]+)$", RegexOption.IGNORE_CASE).matchEntire(text.trim())
        if (excel != null) {
            val rows = excel.groupValues[1].lines().filter { it.isNotBlank() }.map { line ->
                line.split("|").map { it.trim() }
            }
            generatedFileBytes = ExcelFileEngine.createWorkbook(rows)
            excelExportLauncher.launch("Muntasir_${System.currentTimeMillis()}.xlsx")
            return "Excel Workbook তৈরি হয়েছে। এখন ফাইল সংরক্ষণের জায়গা নির্বাচন করুন। প্রতিটি Row নতুন লাইনে এবং Column | চিহ্ন দিয়ে আলাদা করুন।"
        }
        val pdf = Regex("^(?:পিডিএফ|pdf) তৈরি করো?\\s*[:：]\\s*([\\s\\S]+)$", RegexOption.IGNORE_CASE).matchEntire(text.trim())
        if (pdf != null) {
            generatedFileBytes = PdfFileEngine.createPdf(context, pdf.groupValues[1], "মুনতাসীরের PDF")
            pdfExportLauncher.launch("Muntasir_${System.currentTimeMillis()}.pdf")
            return "PDF তৈরি হয়েছে। এখন ফাইল সংরক্ষণের জায়গা নির্বাচন করুন।"
        }
        return null
    }

    fun processMemoryCommand(text: String): String? {
        val clean = text.trim()
        val storeMatch = Regex("^(মনে রাখো|মনে রাখবে|মনে রেখো|remember)\\s*[:：-]?\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(clean)
        val forgetMatch = Regex("^(ভুলে যাও|মুছে ফেলো|forget)\\s*[:：-]?\\s*(.*)$", RegexOption.IGNORE_CASE).matchEntire(clean)
        if (storeMatch != null) { val fact = storeMatch.groupValues[2]; memoryStore.remember(fact); hybridBrain.learn(fact, "fact", "explicit-command"); return "তথ্যটি লোকাল Personal Brain-এ সংরক্ষণ হয়েছে।" }
        if (forgetMatch != null) { val target = forgetMatch.groupValues[2]; val old = memoryStore.forget(target); val removed = hybridBrain.remove(if (target.isBlank() || target.equals("সব", true) || target.equals("all", true)) "" else target); return "$old লোকাল Brain থেকে ${removed}টি রেকর্ড সরানো হয়েছে।" }
        if (clean.matches(Regex("^(আমার )?(স্মৃতি|মেমোরি)( দেখাও| কী কী মনে আছে)?[?？]?$", RegexOption.IGNORE_CASE))) return memoryStore.listMemories() + "\nলোকাল Brain রেকর্ড:\n" + hybridBrain.recall("", 30).joinToString("\n") { "• $it" }
        val brainSave = Regex("^(জ্ঞান মনে রাখো|brain save)\\s*[:：]?\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(clean)
        if (brainSave != null) return if (hybridBrain.learn(brainSave.groupValues[2], "knowledge", "explicit-command")) "জ্ঞানভান্ডারে সংরক্ষণ হয়েছে।" else "তথ্যটি সংরক্ষণ করা যায়নি।"
        val brainSearch = Regex("^(জ্ঞান খোঁজো|brain search)\\s*[:：]?\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(clean)
        if (brainSearch != null) return hybridBrain.recall(brainSearch.groupValues[2], 12).joinToString("\n").ifBlank { "মিল পাওয়া যায়নি।" }
        if (clean.matches(Regex("^(চ্যাট|কথোপকথন) (মুছে ফেলো|পরিষ্কার করো)$", RegexOption.IGNORE_CASE))) {
            conversationStore.delete(currentChatId)
            currentChatId = conversationStore.startNewChat()
            sessions.clear(); sessions.addAll(conversationStore.sessions())
            messages.clear()
            return "বর্তমান চ্যাট মুছে নতুন চ্যাট শুরু হয়েছে। ব্যক্তিগত স্মৃতিগুলো অক্ষত আছে।"
        }
        return null
    }

    fun memoryContext(query: String): String = listOf(memoryStore.context(query), hybridBrain.context(query)).filter { it.isNotBlank() }.joinToString("\n")

    fun generateImage() {
        val prompt = draft.trim()
        if (prompt.isBlank() || busy) return
        if (attachment != null) { status = "ছবি তৈরির আগে সংযুক্ত ফাইল বাদ দিন।"; return }
        if (!endpoint.startsWith("https://")) { status = "নিরাপদ HTTPS backend URL দিন।"; return }
        val requestChatId = currentChatId
        messages.add(ChatMessage(prompt, true))
        conversationStore.addMessage(requestChatId, "user", "ছবি তৈরি: " + prompt)
        sessions.clear(); sessions.addAll(conversationStore.sessions())
        draft = ""
        busy = true
        status = "ছবি তৈরি হচ্ছে…"
        scope.launch {
            try {
                val imageFileName = withContext(Dispatchers.IO) {
                    val connection = (URL(endpoint.trimEnd('/') + "/image").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"; connectTimeout = 10000; readTimeout = 65000; doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    try {
                        val body = JSONObject().put("prompt", prompt).toString()
                        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                        val code = connection.responseCode
                        val responseText = (if (code in 200..299) connection.inputStream else connection.errorStream).bufferedReader().use { it.readText() }
                        val result = JSONObject(responseText)
                        if (code !in 200..299) throw IllegalStateException(result.optString("error", "ছবি তৈরি করা যায়নি ($code)"))
                        val encoded = result.optString("image")
                        if (encoded.isBlank()) throw IllegalStateException("Image provider কোনো ছবি ফেরত দেয়নি।")
                        val bytes = Base64.decode(encoded, Base64.DEFAULT)
                        val name = "agent_image_" + System.currentTimeMillis() + ".png"
                        context.openFileOutput(name, android.content.Context.MODE_PRIVATE).use { it.write(bytes) }
                        name
                    } finally { connection.disconnect() }
                }
                val imageMessage = ChatMessage("ছবি তৈরি সম্পন্ন হয়েছে।", false, imageFileName)
                if (currentChatId == requestChatId) messages.add(imageMessage)
                conversationStore.addMessage(requestChatId, "assistant", imageMessage.text, imageFileName)
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                status = "ছবি তৈরি সম্পন্ন"
            } catch (e: Exception) {
                val error = "ছবি তৈরি হয়নি: ${e.message ?: "অজানা সমস্যা"}"
                if (currentChatId == requestChatId) messages.add(ChatMessage(error, false))
                conversationStore.addMessage(requestChatId, "assistant", error)
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                status = "ছবি তৈরি ব্যর্থ"
            } finally { busy = false }
        }
    }

    fun searchWeb() {
        val query = draft.trim()
        if (query.isBlank() || busy) return
        if (!endpoint.startsWith("https://")) { status = "নিরাপদ HTTPS backend URL দিন।"; return }
        val requestChatId = currentChatId
        messages.add(ChatMessage("ওয়েবে খুঁজুন: " + query, true))
        conversationStore.addMessage(requestChatId, "user", "ওয়েব অনুসন্ধান: " + query)
        sessions.clear(); sessions.addAll(conversationStore.sessions())
        draft = ""
        busy = true
        status = "ওয়েবে অনুসন্ধান চলছে…"
        scope.launch {
            try {
                val summary = withContext(Dispatchers.IO) {
                    val connection = (URL(endpoint.trimEnd('/') + "/search").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"; connectTimeout = 10000; readTimeout = 45000; doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                    try {
                        val body = JSONObject().put("query", query).toString()
                        connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                        val code = connection.responseCode
                        val responseText = (if (code in 200..299) connection.inputStream else connection.errorStream).bufferedReader().use { it.readText() }
                        val result = JSONObject(responseText)
                        if (code !in 200..299) throw IllegalStateException(result.optString("error", "Search failed ($code)"))
                        val entries = result.optJSONArray("results") ?: JSONArray()
                        val aiSummary = result.optString("summary").trim()
                        val searchResults = if (entries.length() == 0) "কোনো অনুসন্ধান ফল পাওয়া যায়নি।"
                        else (0 until entries.length()).mapNotNull { i ->
                            entries.optJSONObject(i)?.let { item ->
                                val title = item.optString("title")
                                val description = item.optString("description")
                                val url = item.optString("url")
                                "• $title\n$description\n$url"
                            }
                        }.joinToString("\n\n").take(12000)
                        listOf(aiSummary, searchResults).filter { it.isNotBlank() }.joinToString("\n\n")
                    } finally { connection.disconnect() }
                }
                val resultMessage = ChatMessage(summary, false)
                if (currentChatId == requestChatId) messages.add(resultMessage)
                conversationStore.addMessage(requestChatId, "assistant", summary)
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                status = "ওয়েব অনুসন্ধান সম্পন্ন"
            } catch (e: Exception) {
                val error = "ওয়েব অনুসন্ধান হয়নি: ${e.message ?: "অজানা সমস্যা"}"
                if (currentChatId == requestChatId) messages.add(ChatMessage(error, false))
                conversationStore.addMessage(requestChatId, "assistant", error)
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                status = "ওয়েব অনুসন্ধান ব্যর্থ"
            } finally { busy = false }
        }
    }

    fun processBrowserCommand(text: String): String? {
        val match = Regex("^(?:গেম খোলো|ক্রোমে খোলো|ওয়েবসাইট খোলো|ওয়েবসাইট খোলো|open url|open website)\\s*[:：]?\\s*(https?://\\S+|[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}\\S*)$", RegexOption.IGNORE_CASE).matchEntire(text.trim())
            ?: return null
        val raw = match.groupValues[1].trim().trimEnd('।', '.', ',', ')')
        val safeUrl = BrowserUrlResolver.resolve(raw)
            ?: return "ওয়েব ঠিকানাটি সঠিক নয়। শুধু বৈধ HTTP/HTTPS ঠিকানা খোলা যাবে।"
        val uri = Uri.parse(safeUrl)
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val chromeIntent = Intent(intent).setPackage("com.android.chrome")
            if (context.packageManager.resolveActivity(chromeIntent, 0) != null) context.startActivity(chromeIntent)
            else context.startActivity(intent)
            "Chrome/ডিফল্ট ব্রাউজারে ওয়েবসাইট খোলার নির্দেশ পাঠানো হয়েছে। এরপর স্ক্রিনে যা দেখা যাচ্ছে তা পড়তে বলুন: “স্ক্রিন বিশ্লেষণ করো”।"
        } catch (e: Exception) {
            "ওয়েবসাইট খোলা যায়নি: ${e.message ?: "ব্রাউজার পাওয়া যায়নি"}"
        }
    }

    fun processTaskPlanCommand(text: String): String? {
        val prefix = "পরিকল্পনা করো:"
        if (!text.trim().startsWith(prefix)) return null
        val plan = AutonomousTaskPlanner.create(text.trim().substringAfter(':'))
        return buildString {
            append(if (plan.needsClarification) "কাজের বিস্তারিত প্রয়োজন।" else "প্রস্তাবিত কাজের পরিকল্পনা (এখনো কার্যকর করা হয়নি):")
            plan.steps.forEachIndexed { index, step ->
                append("\n").append(index + 1).append(". ").append(step.instruction)
            }
        }
    }

    fun processGmailDraftCommand(text: String): String? {
        val prefix = "ইমেইল ড্রাফট:"
        if (!text.trim().startsWith(prefix, ignoreCase = true)) return null
        val fields = text.trim().substringAfter(':').split('|', limit = 3)
        if (fields.size != 3) return "ফরম্যাট: ইমেইল ড্রাফট: recipient@example.com | বিষয় | বার্তার খসড়া"
        val draft = GmailDraftValidator.validate(fields[0], fields[1], fields[2])
            ?: return "ইমেইল ঠিকানা বা খসড়ার দৈর্ঘ্য সঠিক নয়।"
        return try {
            val mailto = Uri.parse("mailto:" + Uri.encode(draft.recipient))
                .buildUpon()
                .appendQueryParameter("subject", draft.subject)
                .appendQueryParameter("body", draft.body)
                .build()
            val intent = Intent(Intent.ACTION_SENDTO, mailto)
            val gmailIntent = Intent(intent).setPackage("com.google.android.gm")
            if (context.packageManager.resolveActivity(gmailIntent, 0) != null) {
                context.startActivity(gmailIntent)
            } else {
                context.startActivity(Intent.createChooser(intent, "ইমেইল খসড়া খুলুন"))
            }
            "ইমেইল খসড়া Gmail/মেইল অ্যাপে খোলা হয়েছে। পাঠানোর আগে নিজে যাচাই করে Send চাপুন; মুনতাসীর নিজে ইমেইল পাঠায়নি।"
        } catch (error: Exception) {
            "ইমেইল খসড়া খোলা যায়নি: ${error.message ?: "মেইল অ্যাপ পাওয়া যায়নি"}"
        }
    }

    fun processGameAnalysisCommand(text: String): String? {
        val clean = text.trim()
        val match = Regex("^(?:স্লট )?গেম বিশ্লেষণ\\s+RTP\\s*[:=]?\\s*(\\d+(?:\\.\\d+)?)\\s+(?:বাজি|bet)\\s*[:=]?\\s*(\\d+(?:\\.\\d+)?)\\s+(?:স্পিন|spins?)\\s*[:=]?\\s*(\\d+)$", RegexOption.IGNORE_CASE).matchEntire(clean)
        if (match != null) {
            return runCatching {
                val report = SlotGameAnalysis.calculate(match.groupValues[1].toDouble(), match.groupValues[2].toDouble(), match.groupValues[3].toInt())
                SlotGameAnalysis.format(report)
            }.getOrElse { "গেম বিশ্লেষণ করা যায়নি: ${it.message}" }
        }
        if (clean.equals("গেম স্ক্রিন বিশ্লেষণ", true) || clean.equals("স্লট গেম বিশ্লেষণ", true)) {
            val observation = autonomousController.observe()
            if (!observation.accessibilityEnabled) return "গেম স্ক্রিনের লেখা পড়তে Android Accessibility চালু করুন।"
            val screen = observation.screenText
            if (screen.isBlank()) return "এই গেমের স্ক্রিন থেকে পাঠযোগ্য লেখা পাওয়া যায়নি। এখনো ছবি দেখে বোঝার Vision যুক্ত হয়নি।"
            val hints = listOf("RTP", "paytable", "pay table", "wild", "scatter", "bonus", "balance", "bet", "spin")
                .filter { screen.contains(it, ignoreCase = true) }
            return "স্ক্রিনে পাওয়া লেখা:\n" + screen.take(6000) +
                "\n\nসম্ভাব্য গেম-তথ্য: " + hints.ifEmpty { listOf("কোনো পরিচিত গেম-লেবেল পাওয়া যায়নি") }.joinToString(", ") +
                "\nএটি শুধু Accessibility-তে পাওয়া টেক্সট; ছবি, অ্যানিমেশন, RNG বা পরবর্তী ফল বিশ্লেষণ করে না।"
        }
        return null
    }

    fun processAccessibilityCommand(text: String): String? {
        val value = text.trim().lowercase(Locale.ROOT)
        if (value in setOf("কাজ বন্ধ করো", "বন্ধ হও", "stop agent", "stop automation")) {
            autonomousController.stop()
            return "চলমান স্বয়ংক্রিয় অ্যাকশন বন্ধ করা হয়েছে।"
        }
        if (value in setOf("স্ক্রিন বিশ্লেষণ করো", "বর্তমান স্ক্রিন বিশ্লেষণ করো", "দেখো এখন স্ক্রিনে কী আছে", "স্ক্রিন পড়ো", "স্ক্রিনের লেখা পড়ো")) {
            val observation = autonomousController.observe()
            if (!observation.accessibilityEnabled) {
                return "Accessibility বন্ধ আছে। Android Settings থেকে মুনতাসীরের Accessibility Service চালু করে আবার বলুন: স্ক্রিন বিশ্লেষণ করো।"
            }
            val snapshot = observation.snapshot
            val packageName = snapshot?.packageName?.ifBlank { "অজানা অ্যাপ" } ?: "অ্যাপের তথ্য পাওয়া যায়নি"
            val content = observation.screenText.ifBlank { snapshot?.readableText.orEmpty() }
                .ifBlank { "স্ক্রিনের পাঠযোগ্য লেখা পাওয়া যায়নি। অ্যাপটি custom/secure UI ব্যবহার করতে পারে।" }
            val elements = snapshot?.elements.orEmpty()
                .filter { it.label.isNotBlank() || it.clickable || it.editable || it.scrollable }
                .take(80)
                .joinToString("\n") { element ->
                    val flags = listOfNotNull(
                        if (element.clickable) "ক্লিকযোগ্য" else null,
                        if (element.editable) "ইনপুট" else null,
                        if (element.scrollable) "স্ক্রলযোগ্য" else null
                    ).joinToString(", ")
                    "${element.role.ifBlank { "UI" }}: ${element.label.ifBlank { "(লেবেল নেই)" }}${if (flags.isBlank()) "" else " [$flags]"}"
                }
            val controls = observation.visibleControls.take(50).joinToString("\n")
            val buttons = snapshot?.buttons.orEmpty().take(50).joinToString("\n") { button ->
                "${button.label} [${button.role}${if (button.enabled) "" else ", নিষ্ক্রিয়"}] @ ${button.bounds}"
            }
            val changes = observation.changes?.let { diff ->
                if (!diff.hasChanged) "আগের পর্যবেক্ষণের তুলনায় দৃশ্যমান পরিবর্তন ধরা পড়েনি।"
                else "যোগ হয়েছে: ${diff.added.size}, সরেছে: ${diff.removed.size}, বদলেছে: ${diff.changed.size}, অ্যাপ বদলেছে: ${if (diff.packageChanged) "হ্যাঁ" else "না"}" +
                    (if (diff.errorMessages.isEmpty()) "" else "\nসম্ভাব্য ত্রুটি বার্তা: ${diff.errorMessages.joinToString(" | ")}")
            } ?: "এটি এই কাজের প্রথম স্ক্রিন পর্যবেক্ষণ।"
            return "Accessibility: চালু\nসক্রিয় অ্যাপ: $packageName\n\nস্ক্রিনের লেখা:\n${content.take(8000)}\n\nUI উপাদান:\n${elements.ifBlank { "কোনো UI উপাদান শনাক্ত হয়নি।" }}\n\nদৃশ্যমান কন্ট্রোল:\n${controls.ifBlank { "কোনো কন্ট্রোল শনাক্ত হয়নি।" }}\n\nশনাক্ত বাটন:\n${buttons.ifBlank { "কোনো দৃশ্যমান বাটন শনাক্ত হয়নি।" }}\n\nস্ক্রিন পরিবর্তন:\n$changes"
        }
        val clickLabel = Regex("^(?:বাটন চাপো|লেখায় চাপো|ক্লিক করো|click text)\\s*[:：]?\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(text.trim())
        if (clickLabel != null) {
            autonomousController.beginTask()
            val result = autonomousController.clickVisibleText(clickLabel.groupValues[1].trim())
            return result.message
        }
        if (value in setOf("স্ক্রল করো", "নিচে স্ক্রল করো", "scroll down")) {
            autonomousController.beginTask()
            return autonomousController.scroll(true).message
        }
        if (value in setOf("উপরে স্ক্রল করো", "scroll up")) {
            autonomousController.beginTask()
            return autonomousController.scroll(false).message
        }
        if (value in setOf("হোম", "home", "হোমে যাও")) return if (AgentAccessibilityService.goHome()) "Home নির্দেশ পাঠানো হয়েছে।" else "Accessibility চালু করুন।"
        if (value in setOf("ব্যাক", "back", "পেছনে যাও")) return if (AgentAccessibilityService.goBack()) "Back নির্দেশ পাঠানো হয়েছে।" else "Accessibility চালু করুন।"
        if (value in setOf("রিসেন্টস", "recent apps", "সাম্প্রতিক অ্যাপ")) return if (AgentAccessibilityService.openRecents()) "Recent Apps খোলা হয়েছে।" else "Accessibility চালু করুন।"
        if (value in setOf("স্ক্রিন পড়ো", "স্ক্রিন দেখাও", "read screen")) { val screen = AgentAccessibilityService.activeScreenText(); return if (screen.isBlank()) "স্ক্রিনের লেখা পাওয়া যায়নি। Accessibility চালু আছে কি না দেখুন।" else "স্ক্রিনের লেখা:\n" + screen }
        val tap = Regex("^(?:ট্যাপ|tap)\\s+(\\d{1,4})\\s*[,，]\\s*(\\d{1,4})$").matchEntire(value)
        if (tap != null) return if (AgentAccessibilityService.tap(tap.groupValues[1].toFloat(), tap.groupValues[2].toFloat())) "ট্যাপ পাঠানো হয়েছে।" else "ট্যাপ ব্যর্থ; Accessibility চালু করুন।"
        val swipe = Regex("^(?:সোয়াইপ|সোয়াইপ|swipe)\\s+(\\d{1,4})\\s*[,，]\\s*(\\d{1,4})\\s+(?:থেকে|to)\\s+(\\d{1,4})\\s*[,，]\\s*(\\d{1,4})$").matchEntire(value)
        if (swipe != null) return if (AgentAccessibilityService.swipe(swipe.groupValues[1].toFloat(), swipe.groupValues[2].toFloat(), swipe.groupValues[3].toFloat(), swipe.groupValues[4].toFloat())) "সোয়াইপ পাঠানো হয়েছে।" else "সোয়াইপ ব্যর্থ; Accessibility চালু করুন।"
        if (value.startsWith("লিখে দাও:") || value.startsWith("type:")) return if (AgentAccessibilityService.typeIntoFocusedField(text.substringAfter(":").trim())) "ফোকাস করা ঘরে লেখা হয়েছে।" else "ফোকাস করা ঘর পাওয়া যায়নি।"
        return null
    }

    fun processWorkspaceCommand(text: String): String? {
        val uriText = projectFolderUri ?: return if (text.startsWith("কোড ফাইল")) "আগে মেনু থেকে কোড ফোল্ডার নির্বাচন করুন।" else null
        val uri = Uri.parse(uriText)
        val workspace = LocalCodingWorkspace(context)
        val clean = text.trim()
        if (clean == "কোড ফাইল দেখাও") return workspace.listFiles(uri).joinToString("\n").ifBlank { "ফোল্ডারে ফাইল নেই।" }
        val read = Regex("^কোড ফাইল পড়ো\\s*[:：]\\s*(.+)$").matchEntire(clean)
        if (read != null) return workspace.readText(uri, read.groupValues[1].trim()) ?: "ফাইল পড়া যায়নি।"
        val write = Regex("^কোড ফাইল লিখো\\s*[:：]\\s*(.+?)\\s*[|｜]\\s*([\\s\\S]+)$").matchEntire(clean)
        if (write != null) return if (workspace.writeText(uri, write.groupValues[1].trim(), write.groupValues[2])) "ফাইল Workspace-এ লেখা হয়েছে।" else "ফাইল লেখা যায়নি।"
        return null
    }

    fun processReminderCommand(text: String): String? {
        val clean = text.trim()
        val cancel = Regex("^(?:রিমাইন্ডার বাতিল|cancel reminder)\\s*[:：]?\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(clean)
        if (cancel != null) return if (taskEngine.cancel(cancel.groupValues[1].trim())) "রিমাইন্ডার বাতিল করা হয়েছে।" else "এই ID-তে রিমাইন্ডার পাওয়া যায়নি।"
        if (clean.matches(Regex("^(রিমাইন্ডার|reminders?)( দেখাও| তালিকা)?$", RegexOption.IGNORE_CASE))) return taskEngine.list().joinToString("\n") { "• ID: ${it.id.take(8)} | ${it.title} — ${LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it.triggerAt), ZoneId.systemDefault())}" }.ifBlank { "কোনো রিমাইন্ডার নেই।" }
        val match = Regex("^(?:রিমাইন্ডার|remind me)\\s*[:：]?\\s*(\\d{4}-\\d{2}-\\d{2}\\s+\\d{2}:\\d{2})\\s*[|｜-]\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(clean) ?: return null
        return try { val date = LocalDateTime.parse(match.groupValues[1], DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")); val saved = taskEngine.schedule(match.groupValues[2], date.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()); if (saved != null && android.os.Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS); if (saved == null) "সময় ভবিষ্যতের হতে হবে।" else "রিমাইন্ডার সংরক্ষিত: ${saved.title} — $date" } catch (_: Exception) { "ফরম্যাট: রিমাইন্ডার 2026-12-29 09:00 | কাজের নাম" }
    }

    fun processAppLaunch(text: String): String? {
        val raw = text.trim()
        if (raw.isBlank()) return null
        val value = raw.lowercase(Locale.ROOT)
        val launchVerb = Regex("(খোলো|খুলে দাও|খুলে|খুলুন|ওপেন করো|ওপেন|চালু করো|চালু করে দাও|চালু|open|launch|start)", RegexOption.IGNORE_CASE)
        if (!launchVerb.containsMatchIn(value)) return null

        val settingsRequested = value.contains("সেটিংস") || value.contains("settings")
        if (settingsRequested) {
            return runCatching {
                context.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "সেটিংস খোলার নির্দেশ পাঠানো হয়েছে।"
            }.getOrElse { "সেটিংস খোলা যায়নি: ${it.message ?: "ফোনের অনুমতি বা সিস্টেম সমস্যা"}" }
        }

        val aliases = listOf(
            listOf("প্লে স্টোর", "প্লে স্টোর অ্যাপ", "play store", "google play") to "com.android.vending",
            listOf("ক্রোম", "গুগল ক্রোম", "chrome", "google chrome") to "com.android.chrome",
            listOf("ইউটিউব", "youtube") to "com.google.android.youtube",
            listOf("হোয়াটসঅ্যাপ", "হোয়াটসঅ্যাপ", "হোয়াটস অ্যাপ", "whatsapp", "what's app") to "com.whatsapp",
            listOf("ফেসবুক", "facebook") to "com.facebook.katana",
            listOf("মেসেঞ্জার", "messenger") to "com.facebook.orca",
            listOf("জিমেইল", "gmail", "গুগল মেইল", "google mail") to "com.google.android.gm",
            listOf("ইনস্টাগ্রাম", "instagram") to "com.instagram.android",
            listOf("টেলিগ্রাম", "telegram") to "org.telegram.messenger",
            listOf("টিকটক", "tiktok") to "com.zhiliaoapp.musically",
            listOf("গুগল ম্যাপস", "গুগল ম্যাপ", "google maps", "maps") to "com.google.android.apps.maps"
        )
        val alias = aliases.firstOrNull { (names, _) -> names.any { value.contains(it) } }
        val packageManager = context.packageManager

        fun launchPackage(packageName: String, label: String): String {
            val intent = packageManager.getLaunchIntentForPackage(packageName)
                ?: return "“$label” ইনস্টল করা নেই অথবা Android এটি চালু করার অনুমতি দিচ্ছে না।"
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "“$label” অ্যাপ খোলার নির্দেশ পাঠানো হয়েছে।"
        }

        return try {
            if (alias != null) {
                val label = alias.first.first()
                launchPackage(alias.second, label)
            } else {
                val requestedName = raw
                    .replace(Regex("(অ্যাপ্লিকেশন|অ্যাপ|খোলো|খুলে দাও|খুলে|খুলুন|ওপেন করো|ওপেন|চালু করো|চালু করে দাও|চালু|open|launch|start)", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("[\\p{Punct}\\s]+"), " ")
                    .trim()
                if (requestedName.isBlank() || requestedName.equals("অ্যাপ", ignoreCase = true)) return null

                // Android 11+ package visibility: enumerate launchable apps, not every installed package.
                val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val launchableApps = packageManager.queryIntentActivities(launcherIntent, 0)
                    .mapNotNull { resolveInfo ->
                        val activity = resolveInfo.activityInfo ?: return@mapNotNull null
                        val label = resolveInfo.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                        if (label.isBlank() || activity.packageName.isBlank()) null
                        else activity.packageName to label
                    }
                    .distinctBy { it.first }

                fun normalizeName(name: String): String =
                    name.lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]"), "")

                val wanted = normalizeName(requestedName)
                val exact = launchableApps.filter { (_, label) -> normalizeName(label) == wanted }
                val matches = if (exact.isNotEmpty()) exact else launchableApps.filter { (_, label) ->
                    val candidate = normalizeName(label)
                    wanted.length >= 3 && (candidate.contains(wanted) || wanted.contains(candidate))
                }

                if (matches.size > 1) {
                    return "একাধিক অ্যাপ মিলে গেছে: " + matches.take(8).joinToString("、") { it.second } + "। কোনটি খুলব বলুন।"
                }
                val match = matches.singleOrNull()
                    ?: return "ফোনের হোম-স্ক্রিনে চালু করা যায় এমন অ্যাপের মধ্যে “$requestedName” পাওয়া যায়নি।"
                launchPackage(match.first, match.second)
            }
        } catch (e: Exception) {
            "অ্যাপ খোলা যায়নি: ${e.message ?: "ফোনের অনুমতি বা অ্যাপ সমস্যা"}"
        }
    }

    fun sendMessage() {
        val text = draft.trim()
        val file = attachment
        if ((text.isEmpty() && file == null) || busy) return
        if (file == null) {
            val fileReply = processFileCreationCommand(text)
            if (fileReply != null) {
                messages.add(ChatMessage(text, true))
                messages.add(ChatMessage(muntasirGreeting(fileReply), false))
                conversationStore.addMessage(currentChatId, "user", text)
                conversationStore.addMessage(currentChatId, "assistant", muntasirGreeting(fileReply))
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                draft = ""
                status = "লোকাল ফাইল ইঞ্জিন চালু"
                return
            }
        }
        if (file == null) {
            val imageIntent = Regex("((ছবি|ইমেজ|image|poster|পোস্টার).*(তৈরি|বানাও|আঁক|generate|create))|((তৈরি|বানাও|আঁক|generate|create).*(ছবি|ইমেজ|image|poster|পোস্টার))", RegexOption.IGNORE_CASE).containsMatchIn(text)
            val searchIntent = Regex("(সার্চ কর|সার্চ করে|ওয়েবে খোঁজ|ওয়েবে খোঁজ|ইন্টারনেটে খোঁজ|খুঁজে দাও|খুঁজে বের কর|অনলাইনে খুঁজ|search (the )?web|search online|look up online)", RegexOption.IGNORE_CASE).containsMatchIn(text)
            if (imageIntent) { generateImage(); return }
            if (searchIntent) { searchWeb(); return }
        }
        if (file == null) {
            val specialReply = processAccessibilityCommand(text) ?: processTaskPlanCommand(text) ?: processBrowserCommand(text) ?: processGmailDraftCommand(text) ?: processGameAnalysisCommand(text) ?: processWorkspaceCommand(text) ?: processReminderCommand(text)
            if (specialReply != null) { messages.add(ChatMessage(text, true)); messages.add(ChatMessage(muntasirGreeting(specialReply), false)); conversationStore.addMessage(currentChatId, "user", text); conversationStore.addMessage(currentChatId, "assistant", muntasirGreeting(specialReply)); sessions.clear(); sessions.addAll(conversationStore.sessions()); draft = ""; status = "লোকাল টুল কাজ সম্পন্ন"; return }
            val appReply = processAppLaunch(text)
            if (appReply != null) {
                messages.add(ChatMessage(text, true))
                messages.add(ChatMessage(muntasirGreeting(appReply), false))
                conversationStore.addMessage(currentChatId, "user", text)
                conversationStore.addMessage(currentChatId, "assistant", muntasirGreeting(appReply))
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                draft = ""
                status = "ফোনের অ্যাপ চালু করার নির্দেশ সম্পন্ন"
                return
            }
            val reminderReply = processReminderCommand(text)
            if (reminderReply != null) {
                messages.add(ChatMessage(text, true)); messages.add(ChatMessage(muntasirGreeting(reminderReply), false))
                conversationStore.addMessage(currentChatId, "user", text); conversationStore.addMessage(currentChatId, "assistant", muntasirGreeting(reminderReply))
                sessions.clear(); sessions.addAll(conversationStore.sessions()); draft = ""; status = "লোকাল রিমাইন্ডার আপডেট হয়েছে"; return
            }
            val memoryReply = processMemoryCommand(text)
            if (memoryReply != null) {
                messages.add(ChatMessage(text, true))
                messages.add(ChatMessage(muntasirGreeting(memoryReply), false))
                conversationStore.addMessage(currentChatId, "user", text)
                conversationStore.addMessage(currentChatId, "assistant", muntasirGreeting(memoryReply))
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                draft = ""
                status = "ব্যক্তিগত স্মৃতি আপডেট হয়েছে"
                return
            }
        }
        if (selectedProvider != "local" && !endpoint.startsWith("https://")) {
            status = "নিরাপদ HTTPS backend URL দিন।"
            return
        }
        val basePrompt = if (file != null && file.extractedText.isNotBlank()) {
            val documentQuery = text.ifBlank { "সংযুক্ত ফাইলটি পড়ে বিশ্লেষণ করো।" }
            val relevantChunks = DocumentTextIndex.search(file.extractedText, documentQuery, maxResults = 5, maxChars = 2500)
                .ifEmpty { DocumentTextIndex.chunk(file.extractedText, maxChars = 2500).take(3) }
            val selectedDocumentText = relevantChunks.joinToString("\n\n") { "[অংশ ${it.index + 1}]\n${it.text}" }.take(12000)
            documentQuery + "\n\nসংযুক্ত ফাইল: " + file.name + "\n" + selectedDocumentText
        } else if (file != null) {
            text.ifBlank { "সংযুক্ত ফাইলটি বিশ্লেষণ করো: " + file.name }
        } else text
        memoryStore.captureExplicitPreference(text)
        hybridBrain.observeConversation("user", text)
        val savedMemory = memoryContext(basePrompt)
        val prompt = personalBrain.preparePrompt(basePrompt, savedMemory, selectedProvider)
        if (selectedProvider == "local") {
            if (!offlineLlm.isReady) {
                status = if (offlineModelPresent) "Offline AI মডেল Load করুন।" else "আগে Settings থেকে Offline AI Model ডাউনলোড করুন।"
                return
            }
            if (file != null && file.extractedText.isBlank()) {
                status = "বর্তমান Offline Text Model ছবি/PDF-এর ছবির অংশ সরাসরি বুঝতে পারে না; টেক্সট-ভিত্তিক ফাইল দিন।"
                return
            }
            val requestChatId = currentChatId
            messages.add(ChatMessage(if (file != null) "📎 ${file.name}\n$text" else text, true))
            conversationStore.addMessage(requestChatId, "user", if (file != null) "📎 ${file.name} $text" else text)
            sessions.clear(); sessions.addAll(conversationStore.sessions())
            draft = ""
            attachment = null
            busy = true
            status = "ফোনের Offline AI উত্তর তৈরি করছে…"
            offlineLlm.generate(prompt) { result ->
                val localReply = result.fold(
                    onSuccess = { muntasirGreeting(it) },
                    onFailure = { "দুঃখিত, Offline AI উত্তর তৈরি করতে পারেনি: ${it.message ?: "অজানা সমস্যা"}" }
                )
                conversationStore.addMessage(requestChatId, "assistant", localReply)
                if (currentChatId == requestChatId) messages.add(ChatMessage(localReply, false))
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                status = if (result.isSuccess) "Offline AI • ফোনেই উত্তর তৈরি হয়েছে" else "Offline AI ত্রুটি"
                busy = false
                if (voiceEnabled) {
                    tts?.language = Locale("bn", "BD")
                    tts?.speak(localReply, TextToSpeech.QUEUE_FLUSH, null, "agent-local-reply")
                }
            }
            return
        }
        messages.add(ChatMessage(if (file != null) "📎 ${file.name}\n$text" else text, true))
        conversationStore.addMessage(currentChatId, "user", if (file != null) "📎 ${file.name} $text" else text)
        sessions.clear(); sessions.addAll(conversationStore.sessions())
        draft = ""
        attachment = null
        busy = true
        status = "AI উত্তর তৈরি করছে…"
        val requestChatId = currentChatId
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
                        conversation.dropLast(1).forEach { item ->
                            history.put(JSONObject().put("role", if (item.fromUser) "user" else "model").put("text", item.text))
                        }
                        val requestBody = JSONObject().put("message", prompt).put("history", history).put("provider", selectedProvider)
                        if (file != null && file.data.isNotBlank()) {
                            val modelFiles = JSONArray(file.data)
                            if (modelFiles.length() > 0) requestBody.put("attachment", JSONObject().put("files", modelFiles).put("name", file.name))
                        }
                        connection.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }
                        val code = connection.responseCode
                        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                        val body = stream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        if (code !in 200..299) throw IllegalStateException(json.optString("error", "সার্ভার সমস্যা ($code)"))
                        json.optString("reply").ifBlank { "AI কোনো উত্তর দেয়নি।" }
                    } finally { connection.disconnect() }
                }
                conversationStore.addMessage(requestChatId, "assistant", reply)
                if (currentChatId == requestChatId) messages.add(ChatMessage(reply, false))
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                status = "সংযুক্ত"
                if (voiceEnabled) {
                    tts?.language = Locale("bn", "BD")
                    tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "agent-reply")
                }
            } catch (e: Exception) {
                val errorReply = "দুঃখিত, সংযোগে সমস্যা হয়েছে: ${e.message ?: "অজানা সমস্যা"}"
                conversationStore.addMessage(requestChatId, "assistant", errorReply)
                if (currentChatId == requestChatId) messages.add(ChatMessage(errorReply, false))
                sessions.clear(); sessions.addAll(conversationStore.sessions())
                status = "সংযোগ ব্যর্থ"
            } finally { busy = false }
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Icon(painterResource(id = R.drawable.ic_agent_mark), contentDescription = "মুনতাসীর লোগো", modifier = Modifier.padding(6.dp).size(32.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("My Personal AI", fontWeight = FontWeight.Bold)
                        Text("আপনার ব্যক্তিগত AI workspace", style = MaterialTheme.typography.labelSmall)
                    }
                }
                Button(onClick = {
                    currentChatId = conversationStore.startNewChat()
                    messages.clear()
                    messages.add(ChatMessage("আসসালামু আলাইকুম। আমি মুনতাসীর বলতেছি, আপনাকে কিভাবে সাহায্য করতে পারি?", false))
                    sessions.clear(); sessions.addAll(conversationStore.sessions())
                    scope.launch { drawerState.close() }
                }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("নতুন চ্যাট")
                }
                OutlinedButton(onClick = { context.startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text(if (AgentAccessibilityService.isEnabled()) "ফোন নিয়ন্ত্রণ চালু" else "Accessibility সেটিংস খুলুন") }
                OutlinedButton(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text(if (projectFolderUri == null) "কোড ফোল্ডার নির্বাচন" else "কোড Workspace পরিবর্তন") }
                OutlinedButton(onClick = { val names = DesignStudioEngine.templates().map { template -> val json = DesignStudioEngine.toJson(template); val filename = "design_${template.id}_${System.currentTimeMillis()}.json"; context.openFileOutput(filename, android.content.Context.MODE_PRIVATE).use { it.write(json.toByteArray(Charsets.UTF_8)) }; filename }; val result = "তিনটি editable Design Studio JSON template তৈরি হয়েছে:\n" + names.joinToString("\n"); messages.add(ChatMessage(result, false)); conversationStore.addMessage(currentChatId, "assistant", result); status = "৩টি Design template saved" }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text("৩টি Design Studio টেমপ্লেট তৈরি") }
                Text("সাম্প্রতিক চ্যাট", modifier = Modifier.padding(start = 18.dp, top = 18.dp, bottom = 8.dp), style = MaterialTheme.typography.titleSmall)
                sessions.forEach { session ->
                    NavigationDrawerItem(
                        label = { Text(session.title, maxLines = 1) },
                        selected = session.id == currentChatId,
                        onClick = {
                            conversationStore.select(session.id)
                            currentChatId = session.id
                            messages.clear()
                            messages.addAll(conversationStore.loadMessages(session.id))
                            if (messages.isEmpty()) messages.add(ChatMessage("এই চ্যাটে নতুন বার্তা লিখুন।", false))
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 8.dp),
                        icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) }
                    )
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                OutlinedButton(onClick = { brainExportLauncher.launch("my_ai_brain_export.json") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text("Personal Brain Export") }
                OutlinedButton(onClick = { brainImportLauncher.launch(arrayOf("application/json", "text/plain")) }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text("Personal Brain Import") }
                HorizontalDivider(Modifier.padding(vertical = 10.dp))
                Text("Settings & Connection", modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
                Text("Offline AI Model", modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.titleMedium)
                Text("Qwen3-0.6B • প্রায় ৫৮৬ MB • CPU-তে চলে • একবার ডাউনলোডের পর ইন্টারনেট ছাড়াই ব্যবহার", modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.bodySmall)
                Text(offlineModelStatus, modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelSmall)
                if (offlineModelBusy && offlineModelProgress > 0) {
                    LinearProgressIndicator(progress = offlineModelProgress / 100f, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                    Text("${offlineModelProgress}%", modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelSmall)
                }
                if (!offlineModelPresent) {
                    OutlinedButton(onClick = { downloadOfflineModel() }, enabled = !offlineModelBusy, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text(if (offlineModelBusy) "মডেল ডাউনলোড হচ্ছে…" else "Offline AI Model ডাউনলোড") }
                } else if (!offlineModelReady) {
                    OutlinedButton(onClick = { loadOfflineModel() }, enabled = !offlineModelBusy, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text(if (offlineModelBusy) "মডেল Load হচ্ছে…" else "Offline AI Model চালু করুন") }
                } else {
                    Text("Offline AI Ready", modifier = Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                }
                OutlinedTextField(value = endpoint, onValueChange = { endpoint = it }, label = { Text("AI Backend HTTPS URL") }, placeholder = { Text("https://your-server.example.com") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp))
                Button(onClick = { prefs.edit().putString("endpoint", endpoint.trim()).apply(); status = "Backend URL সংরক্ষণ হয়েছে।" }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) { Text("Backend URL সংরক্ষণ") }
                ExposedDropdownMenuBox(expanded = providerMenuExpanded, onExpandedChange = { providerMenuExpanded = !providerMenuExpanded }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    OutlinedTextField(value = when (selectedProvider) { "gemini" -> "Google Gemini"; "openai" -> "OpenAI"; "deepseek" -> "DeepSeek"; "groq" -> "Groq"; "openrouter" -> "OpenRouter"; "anthropic" -> "Claude"; else -> "Local AI (Qwen3 Offline)" }, onValueChange = {}, readOnly = true, label = { Text("AI Provider") }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = providerMenuExpanded) }, modifier = Modifier.menuAnchor().fillMaxWidth())
                    ExposedDropdownMenu(expanded = providerMenuExpanded, onDismissRequest = { providerMenuExpanded = false }) {
                        listOf("gemini" to "Google Gemini (Cloud AI)", "local" to "Local Brain (Offline)", "openai" to "OpenAI", "deepseek" to "DeepSeek", "groq" to "Groq", "openrouter" to "OpenRouter", "anthropic" to "Claude").forEach { (id, label) ->
                            DropdownMenuItem(text = { Text(label) }, onClick = {
                                selectedProvider = id
                                prefs.edit().putString("ai_provider", id).apply()
                                providerMenuExpanded = false
                                status = if (id == "local") { if (offlineLlm.isReady) "পূর্ণ Offline AI চালু হয়েছে।" else "Offline AI ব্যবহারের আগে Settings থেকে মডেল Download ও Load করুন।" } else label + " নির্বাচিত হয়েছে; Worker-এ সংশ্লিষ্ট API Key থাকতে হবে।"
                            })
                        }
                    }
                }
                Text(providerStatus, modifier = Modifier.padding(horizontal = 16.dp), style = MaterialTheme.typography.labelSmall)
                ListItem(headlineContent = { Text("“হ্যালো এআই” ওয়েক-ওয়ার্ড") }, supportingContent = { Text(if (wakeEnabled) "ব্যাকগ্রাউন্ডে শোনার চেষ্টা করছে" else "ব্যাকগ্রাউন্ড ভয়েস কমান্ড") }, trailingContent = {
                    Switch(checked = wakeEnabled, onCheckedChange = { enabled ->
                        if (enabled) { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startWakeListening() else wakePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                        else { context.stopService(Intent(context, WakeWordService::class.java)); wakeEnabled = false; prefs.edit().putBoolean("wake_enabled", false).apply(); status = "ওয়েক-ওয়ার্ড বন্ধ।" }
                    })
                })
                Text("এজেন্ট টুলস", modifier = Modifier.padding(18.dp), style = MaterialTheme.typography.titleSmall)
                AgentCapabilityRegistry.all.forEach { capability ->
                    ListItem(headlineContent = { Text(capability.title) }, supportingContent = { Text(capability.note) }, leadingContent = { Icon(Icons.Default.AutoAwesome, contentDescription = null) })
                }
                Text("লোকাল Brain: ${hybridBrain.count()}টি স্মৃতি • রিমাইন্ডার: ${taskEngine.list().size}টি", modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    ) {
    Scaffold(topBar = {
        TopAppBar(title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(painterResource(id = R.drawable.ic_agent_mark), contentDescription = "My AI Agent logo", modifier = Modifier.padding(5.dp).size(26.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("মুনতাসীর", fontWeight = FontWeight.Bold)
                    Text(status, style = MaterialTheme.typography.labelSmall)
                }
            }
        }, navigationIcon = {
            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                Icon(Icons.Default.Menu, contentDescription = "চ্যাট তালিকা খুলুন")
            }
        }, actions = {
            TextButton(onClick = {
                if (android.provider.Settings.canDrawOverlays(context)) {
                    val serviceIntent = Intent(context, FloatingAgentService::class.java)
                    androidx.core.content.ContextCompat.startForegroundService(context, serviceIntent)
                    status = "Floating Agent চালু হয়েছে। অন্য অ্যাপে গিয়েও কোণায় থাকবে।"
                } else {
                    status = "Floating Agent চালুর জন্য Display over other apps অনুমতি দিন।"
                    val permissionIntent = Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                    context.startActivity(permissionIntent)
                }
            }) { Text("Floating") }
            IconButton(onClick = { currentChatId = conversationStore.startNewChat(); messages.clear(); messages.add(ChatMessage("নতুন চ্যাট শুরু হয়েছে। কী করতে পারি?", false)); sessions.clear(); sessions.addAll(conversationStore.sessions()) }) {
                Icon(Icons.Default.Add, contentDescription = "নতুন চ্যাট")
            }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(
                    onClick = {
                        status = "বর্তমান স্ক্রিন ক্যাপচার হচ্ছে…"
                        val started = AgentAccessibilityService.captureScreen { bitmap, error ->
                            if (bitmap == null) {
                                status = error ?: "স্ক্রিন ক্যাপচার ব্যর্থ। Accessibility চালু আছে কি না দেখুন।"
                            } else {
                                try {
                                    val buffer = java.io.ByteArrayOutputStream()
                                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, buffer)
                                    val compressed = compressImageForAi(buffer.toByteArray())
                                    if (compressed.size > 7 * 1024 * 1024) {
                                        status = "স্ক্রিনশট ৭ MB সীমা ছাড়িয়েছে; পাঠানো হয়নি।"
                                    } else {
                                        val files = JSONArray().put(
                                            JSONObject()
                                                .put("mimeType", "image/jpeg")
                                                .put("data", Base64.encodeToString(compressed, Base64.NO_WRAP))
                                        )
                                        attachment = AgentAttachment("বর্তমান স্ক্রিনশট.jpg", "application/json", files.toString(), "")
                                        draft = "এই স্ক্রিনশটটি বিশ্লেষণ করো। কী দেখা যাচ্ছে, কোন গুরুত্বপূর্ণ লেখা ও বাটন আছে, এবং পরবর্তী নিরাপদ পদক্ষেপ কী হতে পারে বলো।"
                                        status = "স্ক্রিনশট প্রস্তুত। পাঠালে Gemini Cloud-এ বিশ্লেষণ হবে।"
                                    }
                                } catch (error: Exception) {
                                    status = "স্ক্রিনশট প্রস্তুত করা যায়নি: ${error.message ?: "অজানা ত্রুটি"}"
                                } finally {
                                    bitmap.recycle()
                                }
                            }
                        }
                        if (!started && !AgentAccessibilityService.isEnabled()) {
                            status = "আগে Android Accessibility অনুমতি চালু করুন।"
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.padding(end = 4.dp)
                ) { Text("স্ক্রিন ক্যাপচার") }
                FilledTonalButton(onClick = { val facts = hybridBrain.recall(draft, 8); status = if (facts.isEmpty()) "এই প্রশ্নের জন্য কোনো লোকাল স্মৃতি মেলেনি।" else "মেমোরিতে ${facts.size}টি প্রাসঙ্গিক তথ্য পাওয়া গেছে।"; messages.add(ChatMessage(muntasirGreeting("Personal Brain\n" + facts.joinToString("\n") { "• $it" }.ifBlank { "কোনো মিল পাওয়া যায়নি।" }), false)) }) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null); Spacer(Modifier.width(5.dp)); Text("Brain")
                }
                FilterChip(selected = imageMode, onClick = { imageMode = !imageMode; if (imageMode) searchMode = false }, label = { Text("ছবি") })
                FilterChip(selected = searchMode, onClick = { searchMode = !searchMode; if (searchMode) imageMode = false }, label = { Text("সার্চ") })
            }
            Spacer(Modifier.height(6.dp))

            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { message ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                        if (!message.fromUser) {
                            Image(painterResource(R.drawable.ic_agent_mark), contentDescription = "My AI Agent", modifier = Modifier.padding(end = 8.dp, top = 4.dp).size(28.dp))
                        }
                        Surface(
                            color = if (message.fromUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(if (message.fromUser) 22.dp else 8.dp),
                            tonalElevation = if (message.fromUser) 1.dp else 0.dp,
                            modifier = Modifier.widthIn(max = 310.dp)
                        ) {
                            Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(message.text, style = MaterialTheme.typography.bodyLarge)
                                val imageBitmap = remember(message.imageFileName) {
                                    message.imageFileName?.let { name ->
                                        runCatching { BitmapFactory.decodeFile(File(context.filesDir, name).absolutePath)?.asImageBitmap() }.getOrNull()
                                    }
                                }
                                if (imageBitmap != null) {
                                    Image(bitmap = imageBitmap, contentDescription = "তৈরি করা ছবি", modifier = Modifier.widthIn(max = 270.dp).heightIn(max = 320.dp))
                                    if (message.imageFileName != null) {
                                        OutlinedButton(onClick = {
                                            pendingImageSaveName = message.imageFileName
                                            imageSaveLauncher.launch(message.imageFileName)
                                        }, enabled = !busy) { Text("ছবি ফোনে সংরক্ষণ") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(26.dp),
                tonalElevation = 2.dp
            ) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (attachment != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AttachFile, contentDescription = null)
                            Text("${attachment!!.name.split(", ").size}/30 ফাইল • সর্বোচ্চ ১০০ MB", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 2)
                            TextButton(onClick = { attachment = null }) { Text("বাদ দিন") }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }, enabled = !busy) {
                            Icon(Icons.Default.AttachFile, contentDescription = "ফাইল সংযুক্ত করুন")
                        }
                        OutlinedTextField(
                            value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f),
                            placeholder = { Text(when { imageMode -> "কেমন ছবি তৈরি করব?"; searchMode -> "ওয়েবে কী খুঁজব?"; else -> "যেকোনো কিছু জিজ্ঞেস করুন" }) },
                            maxLines = 5,
                            shape = RoundedCornerShape(20.dp)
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
                        FilledIconButton(onClick = { when { imageMode -> generateImage(); searchMode -> searchWeb(); else -> sendMessage() } }, enabled = !busy && (draft.isNotBlank() || (!imageMode && !searchMode && attachment != null))) {
                            Icon(Icons.Default.Send, contentDescription = "পাঠান")
                        }
                    }
                }
            }
            Text(
                when { imageMode -> "ছবি তৈরির জন্য Worker-এ OPENAI_API_KEY প্রয়োজন।"; searchMode -> "ওয়েব সার্চের জন্য BRAVE_SEARCH_API_KEY প্রয়োজন।"; else -> if (selectedProvider == "local") "একসাথে ৩০টি ফাইল • ফোনে মোট ১০০ MB পর্যন্ত। Offline Local Mode-এ ছবি বোঝার জন্য আলাদা Vision মডেল প্রয়োজন।" else "একসাথে ৩০টি ফাইল • ফোনে মোট ১০০ MB পর্যন্ত • AI-তে পাঠানো ছবি/PDF কমপ্রেসড মোট ৭ MB পর্যন্ত।" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
    }
}