package com.myagent.assistant

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.runBlocking

/**
 * On-device text LLM for Muntasir. Model weights are downloaded separately
 * into app-private storage and are never packaged inside the APK.
 * All runtime operations are serialized on one dedicated worker thread.
 */
class OfflineLlmEngine(context: Context) : AutoCloseable {
    companion object {
        const val MODEL_NAME = "Qwen3-0.6B"
        const val MODEL_SIZE_LABEL = "প্রায় ৫৮৬ MB"
        private const val MODEL_URL =
            "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B.litertlm"
        private const val MIN_MODEL_BYTES = 500_000_000L
        private const val MAX_MODEL_BYTES = 700_000_000L
    }

    private val appContext = context.applicationContext
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val modelFile = File(File(appContext.filesDir, "offline-models"), "Qwen3-0.6B.litertlm")

    @Volatile
    var isReady: Boolean = false
        private set

    fun isModelPresent(): Boolean =
        modelFile.isFile && modelFile.length() in MIN_MODEL_BYTES..MAX_MODEL_BYTES

    fun modelBytes(): Long = if (modelFile.isFile) modelFile.length() else 0L

    fun downloadModel(
        onProgress: (Int) -> Unit,
        onComplete: (Result<File>) -> Unit
    ) {
        worker.execute {
            val part = File(modelFile.parentFile, modelFile.name + ".part")
            try {
                if (isModelPresent()) {
                    main.post { onProgress(100); onComplete(Result.success(modelFile)) }
                    return@execute
                }
                modelFile.parentFile?.mkdirs()
                part.delete()
                val connection = (URL(MODEL_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 30000
                    readTimeout = 0
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Muntasir-Android/1.0")
                }
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) throw IllegalStateException("মডেল সার্ভার HTTP $code")
                    val expected = connection.contentLengthLong
                    if (expected > 0L && expected !in MIN_MODEL_BYTES..MAX_MODEL_BYTES) {
                        throw IllegalStateException("মডেলের ফাইল সাইজ প্রত্যাশিত সীমার বাইরে: $expected bytes")
                    }
                    var downloaded = 0L
                    connection.inputStream.buffered().use { input ->
                        part.outputStream().buffered().use { output ->
                            val buffer = ByteArray(128 * 1024)
                            while (true) {
                                val count = input.read(buffer)
                                if (count < 0) break
                                downloaded += count
                                if (downloaded > MAX_MODEL_BYTES) {
                                    throw IllegalStateException("ডাউনলোড ৭০০ MB ছাড়িয়েছে; নিরাপত্তার জন্য বন্ধ করা হয়েছে।")
                                }
                                output.write(buffer, 0, count)
                                if (expected > 0L) {
                                    val percent = ((downloaded * 100L) / expected).toInt().coerceIn(0, 99)
                                    main.post { onProgress(percent) }
                                }
                            }
                        }
                    }
                    if (downloaded !in MIN_MODEL_BYTES..MAX_MODEL_BYTES) {
                        throw IllegalStateException("ডাউনলোড অসম্পূর্ণ বা ভুল ফাইল: $downloaded bytes")
                    }
                    if (modelFile.exists()) modelFile.delete()
                    if (!part.renameTo(modelFile)) {
                        part.copyTo(modelFile, overwrite = true)
                        part.delete()
                    }
                    main.post { onProgress(100); onComplete(Result.success(modelFile)) }
                } finally {
                    connection.disconnect()
                }
            } catch (error: Exception) {
                part.delete()
                main.post { onComplete(Result.failure(error)) }
            }
        }
    }

    fun load(onComplete: (Result<Unit>) -> Unit) {
        worker.execute {
            var candidate: Engine? = null
            try {
                if (!isModelPresent()) throw IllegalStateException("আগে Offline AI Model ডাউনলোড করুন।")
                val config = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = Backend.CPU(),
                    cacheDir = appContext.cacheDir.absolutePath
                )
                candidate = Engine(config)
                candidate.initialize()
                val loaded = candidate
                val chat = loaded.createConversation(
                    ConversationConfig(
                        systemInstruction = Contents.of(
                            "You are Muntasir, a helpful personal AI assistant. " +
                                "Always reply in Bengali unless the user asks for another language. " +
                                "Be accurate, concise, honest about limitations, and never claim an action was completed unless it was."
                        )
                    )
                )
                engine = loaded
                conversation = chat
                isReady = true
                candidate = null
                main.post { onComplete(Result.success(Unit)) }
            } catch (error: Exception) {
                isReady = false
                // Do not close an Engine whose initialize() threw.
                candidate = null
                main.post { onComplete(Result.failure(error)) }
            }
        }
    }

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    fun generate(prompt: String, onComplete: (Result<String>) -> Unit) {
        worker.execute {
            try {
                val chat = conversation ?: throw IllegalStateException("Offline AI এখনো Load হয়নি।")
                val response = StringBuilder()
                runBlocking {
                    chat.sendMessageAsync(prompt).collect { chunk ->
                        response.append(chunk.toString())
                    }
                }
                val answer = response.toString().trim()
                if (answer.isBlank()) throw IllegalStateException("Offline model কোনো উত্তর দেয়নি।")
                main.post { onComplete(Result.success(answer)) }
            } catch (error: Exception) {
                main.post { onComplete(Result.failure(error)) }
            }
        }
    }

    override fun close() {
        worker.execute {
            isReady = false
            conversation?.let { runCatching { it.close() } }
            conversation = null
            engine?.let { runCatching { it.close() } }
            engine = null
        }
    }
}
