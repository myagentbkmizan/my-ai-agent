package com.myagent.assistant

import android.app.Notification
import android.app.PendingIntent
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.speech.RecognizerIntent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

/**
 * User-started floating command surface. It stays above other apps while this
 * foreground service is active. Commands are sent to the configured Muntasir backend.
 */
class FloatingAgentService : Service() {
    private lateinit var windowManager: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private var statusView: TextView? = null
    private var inputView: EditText? = null
    private var bubbleParams: WindowManager.LayoutParams? = null

    override fun onCreate() {
        super.onCreate()
        startAgentForeground()
        if (Settings.canDrawOverlays(this)) {
            windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
            showBubble()
        } else {
            stopSelf()
        }
    }

    private fun startAgentForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        val channelId = "muntasir_floating_agent"
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(channelId, "মুনতাসীর Floating Agent", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("মুনতাসীর চালু আছে")
            .setContentText("ভাসমান কমান্ড আইকন সক্রিয়")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(41, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(41, notification)
        }
    }

    private fun showBubble() {
        if (bubble != null) return
        val label = TextView(this).apply {
            text = "মু"
            textSize = 17f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF3157C8.toInt())
            elevation = dp(8).toFloat()
            contentDescription = "মুনতাসীর খুলুন"
        }
        val saved = getSharedPreferences("agent", MODE_PRIVATE)
        val initial = OverlayPositionPolicy.clamp(
            saved.getInt("floating_x", dp(12)),
            saved.getInt("floating_y", dp(180)),
            resources.displayMetrics.widthPixels,
            resources.displayMetrics.heightPixels,
            dp(54),
            dp(54)
        )
        val params = WindowManager.LayoutParams(
            dp(54), dp(54),
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = initial.x
            y = initial.y
        }
        bubbleParams = params
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false
        label.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY
                    startX = params.x; startY = params.y; moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (kotlin.math.abs(dx) + kotlin.math.abs(dy) > dp(6)) moved = true
                    val position = OverlayPositionPolicy.clamp(
                        startX + dx, startY + dy,
                        resources.displayMetrics.widthPixels,
                        resources.displayMetrics.heightPixels,
                        dp(54), dp(54)
                    )
                    params.x = position.x
                    params.y = position.y
                    runCatching { windowManager.updateViewLayout(label, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        togglePanel()
                    } else {
                        getSharedPreferences("agent", MODE_PRIVATE).edit()
                            .putInt("floating_x", params.x)
                            .putInt("floating_y", params.y)
                            .apply()
                    }
                    true
                }
                else -> true
            }
        }
        bubble = label
        runCatching { windowManager.addView(label, params) }.onFailure { bubble = null; stopSelf() }
    }

    private fun togglePanel() {
        if (panel != null) {
            removePanel()
            return
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(0xFFF7F8FC.toInt())
            elevation = dp(12).toFloat()
        }
        val heading = TextView(this).apply {
            text = "মুনতাসীর • Floating Agent"
            textSize = 16f
            setTextColor(0xFF18213A.toInt())
        }
        statusView = TextView(this).apply {
            text = "আসসালামু আলাইকুম। কী করতে বলবেন?"
            textSize = 12f
            setTextColor(0xFF38445C.toInt())
            setPadding(0, dp(7), 0, dp(7))
        }
        inputView = EditText(this).apply {
            hint = "এখানে নির্দেশ লিখুন…"
            textSize = 14f
            minLines = 1
            maxLines = 3
            setSingleLine(false)
        }
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.END }
        val close = Button(this).apply { text = "বন্ধ"; setOnClickListener { removePanel() } }
        val voice = Button(this).apply {
            text = "🎙 কথা বলুন"
            setOnClickListener { startVoiceRecognition() }
        }
        val send = Button(this).apply {
            text = "পাঠান"
            setOnClickListener {
                val command = inputView?.text?.toString()?.trim().orEmpty()
                if (command.isNotBlank()) sendCommand(command)
            }
        }
        actions.addView(close)
        actions.addView(voice)
        actions.addView(send)
        root.addView(heading)
        root.addView(statusView)
        root.addView(inputView)
        root.addView(actions)
        val params = WindowManager.LayoutParams(
            OverlayPanelPolicy.width(resources.displayMetrics.widthPixels, dp(300), dp(12)),
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(110)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        panel = root
        runCatching { windowManager.addView(root, params) }.onFailure {
            panel = null
            statusView?.text = "ভাসমান প্যানেল খোলা যায়নি: ${it.message}"
        }
    }

    /**
     * Run explicit, bounded Android UI commands locally so the floating surface
     * uses the same Accessibility bridge as the main assistant.
     */
    private val actionController = AutonomousAgentController()

    private fun handleLocalCommand(command: String): String? {
        val value = command.trim()
        val normalized = value.lowercase(java.util.Locale.ROOT)
        if (normalized in setOf("প্রস্তাবিত অ্যাকশন অনুমোদন করো", "অনুমোদন করো", "approve suggested action")) {
            return executePendingScreenDecision()
        }
        if (normalized in setOf("প্রস্তাবিত অ্যাকশন বাতিল করো", "সাজেশন বাতিল করো", "reject suggested action")) {
            pendingScreenDecision = null
            pendingScreenDecisionSnapshot = null
            return "AI-এর প্রস্তাবিত অ্যাকশন বাতিল করা হয়েছে; কোনো অ্যাকশন করা হয়নি।"
        }
        val taskCommand = MultiStepTaskCommandParser.parse(value)
        if (taskCommand != null) return handleMultiStepTaskCommand(taskCommand)
        val visionRequest = ScreenVisionCommandParser.parse(value)
        if (visionRequest != null) {
            startScreenVisionAnalysis(visionRequest)
            return "স্ক্রিনের ছবি নিরাপদে ক্যাপচার করে নির্বাচিত AI-তে বিশ্লেষণের জন্য পাঠানো হচ্ছে। কোনো বাটনে নিজে থেকে চাপ দেওয়া হবে না।"
        }
        val appRequest = AppLaunchCommandParser.parse(value)
        if (appRequest != null) return launchRequestedApp(appRequest)
        val uiCommand = FloatingUiCommandParser.parse(value)
        if (uiCommand != null) return executeUiCommand(uiCommand)
        if (normalized in setOf("নতুন কাজ শুরু করো", "নতুন টাস্ক শুরু করো", "begin task", "start new task")) {
            actionController.beginTask()
            return "নতুন কাজ শুরু হয়েছে। সর্বোচ্চ ২০টি অ্যাকশন করা যাবে; প্রতিটি ফলাফল আলাদাভাবে যাচাই করুন।"
        }
        if (normalized in setOf("কাজ বন্ধ করো", "বন্ধ হও", "stop agent", "stop automation")) {
            actionController.stop()
            return "চলমান স্বয়ংক্রিয় অ্যাকশন বন্ধ করার নির্দেশ দেওয়া হয়েছে।"
        }
        if (normalized in setOf("স্ক্রিন বিশ্লেষণ করো", "বর্তমান স্ক্রিন বিশ্লেষণ করো", "দেখো এখন স্ক্রিনে কী আছে")) {
            val observation = actionController.observe()
            if (!observation.accessibilityEnabled) return "ফোনের Accessibility অনুমতি চালু নেই। Settings থেকে মুনতাসীর Accessibility চালু করুন।"
            val screenChanges = observation.changes?.let { diff ->
                buildString {
                    append("\n\nস্ক্রিনে পরিবর্তন: ")
                    if (!diff.hasChanged) append("আগের পর্যবেক্ষণের তুলনায় দৃশ্যমান পরিবর্তন নেই।")
                    else {
                        append("নতুন ${diff.added.size}, সরানো ${diff.removed.size}, পরিবর্তিত ${diff.changed.size}টি উপাদান।")
                        if (diff.packageChanged) append(" অ্যাপ/প্যাকেজ পরিবর্তিত হয়েছে।")
                    }
                    if (diff.errorMessages.isNotEmpty()) {
                        append("\nসম্ভাব্য ত্রুটি: ")
                        append(diff.errorMessages.joinToString(" | "))
                    }
                }
            }.orEmpty()
            return "বর্তমান স্ক্রিনের পাঠযোগ্য লেখা:\n" +
                observation.screenText.ifBlank { "স্ক্রিনে পাঠযোগ্য লেখা পাওয়া যায়নি।" }.take(6000) +
                "\n\nদৃশ্যমান কন্ট্রোল:\n" +
                observation.visibleControls.take(40).joinToString("\n").ifBlank { "কোনো কন্ট্রোল শনাক্ত হয়নি।" } +
                "\n\nশনাক্ত বাটন:\n" +
                observation.snapshot?.buttons.orEmpty().take(40).joinToString("\n") { button ->
                    "${button.label} [${button.role}${if (button.enabled) "" else ", নিষ্ক্রিয়"}] @ ${button.bounds}"
                }.ifBlank { "কোনো দৃশ্যমান বাটন শনাক্ত হয়নি।" } +
                screenChanges
        }
        val click = Regex("^(?:বাটন চাপো|লেখায় চাপো|ক্লিক করো|click text)\\s*[:：]?\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(value)
        if (click != null) {
            val result = actionController.clickVisibleText(click.groupValues[1].trim())
            return result.message
        }
        val type = Regex("^(?:লিখো|টাইপ করো|ফিল্ডে লেখো|type)\\s*[:：]?\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(value)
        if (type != null) {
            if (!AgentAccessibilityService.isEnabled()) {
                return "ফোনের Accessibility অনুমতি চালু নেই। আগে সেটি চালু করুন।"
            }
            val result = actionController.typeText(type.groupValues[1].trim())
            return result.message
        }
        val metrics = resources.displayMetrics
        val tap = AgentCoordinateCommandParser.parseTap(value)
        if (tap != null) {
            if (!ScreenCoordinateValidator.isPointWithin(tap.x, tap.y, metrics.widthPixels, metrics.heightPixels)) {
                return "ট্যাপের স্থান ভুল। স্ক্রিনের মধ্যে থাকা x,y পিক্সেল স্থান দিন; উদাহরণ: ট্যাপ: 300,700"
            }
            return actionController.tap(tap.x, tap.y).message
        }
        val swipe = AgentCoordinateCommandParser.parseSwipe(value)
        if (swipe != null) {
            if (!ScreenCoordinateValidator.isSwipeWithin(
                    swipe.startX, swipe.startY, swipe.endX, swipe.endY,
                    metrics.widthPixels, metrics.heightPixels
                )) {
                return "সোয়াইপের স্থান ভুল। চারটি x,y পিক্সেল স্থান স্ক্রিনের মধ্যে দিন; উদাহরণ: সোয়াইপ: 300,900,300,300"
            }
            return actionController.swipe(swipe.startX, swipe.startY, swipe.endX, swipe.endY).message
        }
        if (normalized in setOf("নিচে স্ক্রল করো", "স্ক্রল করো", "scroll down")) {
            return actionController.scroll(true).message
        }
        if (normalized in setOf("উপরে স্ক্রল করো", "scroll up")) {
            return actionController.scroll(false).message
        }
        if (normalized in setOf("পেছনে যাও", "ব্যাক করো", "go back")) {
            return actionController.back().message
        }
        if (normalized in setOf("হোমে যাও", "হোম স্ক্রিনে যাও", "go home", "home")) {
            return actionController.goHome().message
        }
        if (normalized in setOf("সাম্প্রতিক অ্যাপ দেখাও", "রিসেন্ট অ্যাপ খোলো", "recent apps", "open recents")) {
            return actionController.openRecents().message
        }
        val verify = Regex("^(?:যাচাই করো|লেখা যাচাই করো|verify)\\s*[:：]?\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(value)
        if (verify != null) {
            val result = actionController.verifyExpectedText(verify.groupValues[1].trim())
            return result.message
        }
        val recover = Regex("^(?:নিরাপদে থামো|কাজ থামাও|safe stop|recover safely)\\s*[:：]?\\s*(.*)$", RegexOption.IGNORE_CASE).matchEntire(value)
        if (recover != null) {
            val result = actionController.recoverSafely(recover.groupValues[1])
            return result.message
        }
        return null
    }


    private fun executeUiCommand(command: FloatingUiCommandParser.Command): String {
        return when (command.kind) {
            FloatingUiCommandParser.Kind.BEGIN_TASK -> {
                actionController.beginTask()
                "নতুন কাজ শুরু হয়েছে। সর্বোচ্চ ২০টি অ্যাকশন করা যাবে; প্রতিটি ফলাফল আলাদাভাবে যাচাই করুন।"
            }
            FloatingUiCommandParser.Kind.STOP -> {
                actionController.stop()
                "চলমান স্বয়ংক্রিয় অ্যাকশন বন্ধ করার নির্দেশ দেওয়া হয়েছে।"
            }
            FloatingUiCommandParser.Kind.OBSERVE -> {
                val observation = actionController.observe()
                if (!observation.accessibilityEnabled) {
                    return "ফোনের Accessibility অনুমতি চালু নেই। Settings থেকে মুনতাসীর Accessibility চালু করুন।"
                }
                val changes = observation.changes?.let { diff ->
                    buildString {
                        append("\n\nস্ক্রিনে পরিবর্তন: ")
                        if (!diff.hasChanged) append("আগের পর্যবেক্ষণের তুলনায় দৃশ্যমান পরিবর্তন নেই।")
                        else {
                            append("নতুন ${diff.added.size}, সরানো ${diff.removed.size}, পরিবর্তিত ${diff.changed.size}টি উপাদান।")
                            if (diff.packageChanged) append(" অ্যাপ/প্যাকেজ পরিবর্তিত হয়েছে।")
                        }
                        if (diff.errorMessages.isNotEmpty()) append("\nসম্ভাব্য ত্রুটি: ${diff.errorMessages.joinToString(" | ")}")
                    }
                }.orEmpty()
                "বর্তমান স্ক্রিনের পাঠযোগ্য লেখা:\n" +
                    observation.screenText.ifBlank { "স্ক্রিনে পাঠযোগ্য লেখা পাওয়া যায়নি।" }.take(6000) +
                    "\n\nদৃশ্যমান কন্ট্রোল:\n" +
                    observation.visibleControls.take(40).joinToString("\n").ifBlank { "কোনো কন্ট্রোল শনাক্ত হয়নি।" } +
                    "\n\nশনাক্ত বাটন:\n" +
                    observation.snapshot?.buttons.orEmpty().take(40).joinToString("\n") { button ->
                        "${button.label} [${button.role}${if (button.enabled) "" else ", নিষ্ক্রিয়"}] @ ${button.bounds}"
                    }.ifBlank { "কোনো দৃশ্যমান বাটন শনাক্ত হয়নি।" } +
                    changes
            }
            FloatingUiCommandParser.Kind.CLICK_TEXT ->
                actionController.clickVisibleText(command.argument).message
            FloatingUiCommandParser.Kind.TYPE_TEXT ->
                actionController.typeText(command.argument).message
            FloatingUiCommandParser.Kind.SCROLL_DOWN -> actionController.scroll(true).message
            FloatingUiCommandParser.Kind.SCROLL_UP -> actionController.scroll(false).message
            FloatingUiCommandParser.Kind.BACK -> actionController.back().message
            FloatingUiCommandParser.Kind.HOME -> actionController.goHome().message
            FloatingUiCommandParser.Kind.RECENTS -> actionController.openRecents().message
            FloatingUiCommandParser.Kind.VERIFY ->
                actionController.verifyExpectedText(command.argument).message
        }
    }



    private var activeTaskGoal: String = ""
    private var activeTaskState: TaskExecutionState? = null
    private var pendingScreenDecision: ScreenVisionDecisionParser.Decision? = null
    private var pendingScreenDecisionSnapshot: ScreenSnapshot? = null

    /** Advances one reviewable step at a time; navigation actions remain user-directed. */
    private fun handleMultiStepTaskCommand(command: MultiStepTaskCommandParser.Command): String {
        return when (command) {
            is MultiStepTaskCommandParser.Command.Start -> {
                actionController.beginTask()
                val plan = AutonomousTaskPlanner.create(command.goal)
                activeTaskGoal = plan.goal
                activeTaskState = TaskExecutionState(plan)
                if (plan.needsClarification) {
                    "কাজের বিস্তারিত প্রয়োজন। ${plan.steps.first().instruction}"
                } else {
                    "কাজের পরিকল্পনা তৈরি হয়েছে; এখনো কোনো অ্যাকশন করা হয়নি।\n" +
                        plan.steps.mapIndexed { index, step -> "${index + 1}. ${step.instruction}" }.joinToString("\n") +
                        "\nপর্যবেক্ষণ শুরু করতে বলুন: পরের ধাপ"
                }
            }
            is MultiStepTaskCommandParser.Command.Next -> {
                val state = activeTaskState ?: return "আগে কাজ শুরু করুন: কাজ শুরু করো: কাজের বিবরণ"
                val step = state.startNext(userConfirmed = command.userConfirmed)
                    ?: return if (state.snapshot().any { it.status == TaskExecutionState.Status.RUNNING }) {
                        "বর্তমান ধাপ এখনো যাচাই হয়নি। এগোনোর আগে ধাপ যাচাই: প্রত্যাশিত লেখা দিন।"
                    } else if (state.snapshot().any { it.status == TaskExecutionState.Status.PENDING && it.step.requiresConfirmation }) {
                        "এই ধাপ সংবেদনশীল। স্পষ্ট অনুমোদন দিতে বলুন: পরের ধাপ: নিশ্চিত করছি"
                    } else if (state.isComplete()) {
                        "কাজের সব ধাপ প্রমাণসহ যাচাই হয়েছে।"
                    } else {
                        "পরের ধাপ শুরু করা যাচ্ছে না। কাজের অবস্থা দেখুন বা নতুন কাজ শুরু করুন।"
                    }
                when (step.step.kind) {
                    AutonomousTaskPlanner.StepKind.OBSERVE -> {
                        val observation = actionController.observe()
                        if (!observation.accessibilityEnabled) {
                            state.markFailed(step.index, "Accessibility বন্ধ")
                            actionController.recoverSafely("Accessibility চালু নেই।")
                            "স্ক্রিন পর্যবেক্ষণ করা যায়নি; কাজ নিরাপদে থামানো হয়েছে।"
                        } else {
                            val evidence = "অ্যাপ: ${observation.snapshot?.packageName.orEmpty()}, UI: ${observation.snapshot?.elements?.size ?: 0}টি"
                            state.markVerified(step.index, evidence)
                            "ধাপ ${step.index + 1} যাচাইসহ সম্পন্ন: $evidence। পরের ধাপের জন্য বলুন: পরের ধাপ"
                        }
                    }
                    AutonomousTaskPlanner.StepKind.NAVIGATE ->
                        "ধাপ ${step.index + 1} শুরু হয়েছে। স্ক্রিন বুঝতে স্ক্রিন বুঝে বলো বলুন; এরপর লক্ষ্য বাটন নির্দেশ দিন, যেমন বাটন চাপো: Settings। ফল যাচাই করতে ধাপ যাচাই: প্রত্যাশিত লেখা দিন।"
                    AutonomousTaskPlanner.StepKind.ENTER_TEXT ->
                        "ধাপ ${step.index + 1} শুরু হয়েছে। সঠিক লেখাটি নির্ধারণ করে টাইপ করো: লেখাটি দিন; তারপর স্ক্রিনের ফল যাচাই করুন।"
                    AutonomousTaskPlanner.StepKind.VERIFY ->
                        "ধাপ ${step.index + 1} শুরু হয়েছে। স্ক্রিনে প্রত্যাশিত লেখা দিয়ে ধাপ যাচাই: প্রত্যাশিত লেখা বলুন।"
                    AutonomousTaskPlanner.StepKind.ASK_USER -> {
                        state.markVerified(step.index, "ব্যবহারকারী স্পষ্ট অনুমোদন দিয়েছেন")
                        "ব্যবহারকারীর অনুমোদন নথিভুক্ত হয়েছে। পরের ধাপের জন্য বলুন: পরের ধাপ"
                    }
                    AutonomousTaskPlanner.StepKind.BLOCKED ->
                        "নিরাপত্তা নীতির কারণে এই কাজের কোনো ধাপ চালানো যাবে না।"
                }
            }
            is MultiStepTaskCommandParser.Command.Verify -> {
                val state = activeTaskState ?: return "চলমান কোনো বহু-ধাপের কাজ নেই।"
                val running = state.snapshot().firstOrNull { it.status == TaskExecutionState.Status.RUNNING }
                    ?: return "যাচাই করার মতো কোনো চলমান ধাপ নেই।"
                val result = actionController.verifyExpectedText(command.expectedText)
                if (result.success && state.markVerified(running.index, result.message)) {
                    // The explicit screen check verifies the action and satisfies the plan's final VERIFY step.
                    val finalVerification = state.snapshot().firstOrNull {
                        it.status == TaskExecutionState.Status.PENDING &&
                            it.step.kind == AutonomousTaskPlanner.StepKind.VERIFY
                    }
                    if (finalVerification != null) {
                        val verificationStep = state.startNext()
                        if (verificationStep != null) {
                            state.markVerified(verificationStep.index, result.message)
                        }
                    }
                    if (state.isComplete()) "কাজ সম্পন্ন: সব ধাপের ফলাফল স্ক্রিনে যাচাই হয়েছে।"
                    else "ধাপ ${running.index + 1} যাচাই সফল। পরের ধাপের জন্য বলুন: পরের ধাপ"
                } else {
                    state.markFailed(running.index, result.message)
                    actionController.recoverSafely(result.message)
                    "যাচাই ব্যর্থ; কাজ নিরাপদে থামানো হয়েছে। ${result.message}"
                }
            }
            is MultiStepTaskCommandParser.Command.Fail -> {
                val state = activeTaskState ?: return "চলমান কোনো বহু-ধাপের কাজ নেই।"
                val running = state.snapshot().firstOrNull { it.status == TaskExecutionState.Status.RUNNING }
                    ?: return "ব্যর্থ হিসেবে চিহ্নিত করার মতো কোনো চলমান ধাপ নেই।"
                state.markFailed(running.index, command.reason.ifBlank { "ব্যবহারকারী ধাপটি ব্যর্থ জানিয়েছেন।" })
                actionController.recoverSafely(command.reason)
                "ধাপ ব্যর্থ হিসেবে নথিভুক্ত; বাকি ধাপ বাতিল এবং কাজ নিরাপদে থামানো হয়েছে।"
            }
            MultiStepTaskCommandParser.Command.Status -> {
                val state = activeTaskState ?: return "চলমান কোনো বহু-ধাপের কাজ নেই।"
                val rows = state.snapshot().joinToString("\n") { item ->
                    val status = when (item.status) {
                        TaskExecutionState.Status.PENDING -> "অপেক্ষমাণ"
                        TaskExecutionState.Status.RUNNING -> "চলছে"
                        TaskExecutionState.Status.VERIFIED -> "যাচাই হয়েছে"
                        TaskExecutionState.Status.FAILED -> "ব্যর্থ"
                        TaskExecutionState.Status.BLOCKED -> "ব্লক"
                        TaskExecutionState.Status.CANCELLED -> "বাতিল"
                    }
                    "${item.index + 1}. [$status] ${item.step.instruction}"
                }
                "কাজ: ${activeTaskGoal}\n$rows"
            }
            MultiStepTaskCommandParser.Command.Cancel -> {
                actionController.stop()
                activeTaskState = null
                activeTaskGoal = ""
                "বহু-ধাপের কাজ বাতিল হয়েছে।"
            }
        }
    }


    /** Executes only a high-confidence allowlisted suggestion after explicit user approval. */
    private fun executePendingScreenDecision(): String {
        val decision = pendingScreenDecision
            ?: return "অনুমোদনের জন্য কোনো বর্তমান AI প্রস্তাব নেই। আগে স্ক্রিন বুঝে বলুন।"
        val sourceSnapshot = pendingScreenDecisionSnapshot
        pendingScreenDecision = null
        pendingScreenDecisionSnapshot = null
        if (!AgentAccessibilityService.isEnabled()) {
            return "Accessibility বন্ধ; প্রস্তাবিত অ্যাকশন চালানো হয়নি।"
        }
        val snapshot = AgentAccessibilityService.captureStructuredSnapshot()
        if (sourceSnapshot == null || sourceSnapshot.packageName != snapshot.packageName) {
            return "বিশ্লেষণের পর অ্যাপ/স্ক্রিন বদলেছে; পুরোনো প্রস্তাব চালানো হয়নি। নতুন করে স্ক্রিন বিশ্লেষণ করুন।"
        }
        return when (decision.action) {
            ScreenVisionDecisionParser.Action.CLICK_TEXT -> {
                val sourceMatches = sourceSnapshot.buttons.filter {
                    it.enabled && it.label.equals(decision.target, ignoreCase = true)
                }
                val currentMatches = snapshot.buttons.filter {
                    it.enabled && it.label.equals(decision.target, ignoreCase = true)
                }
                val sameButton = sourceMatches.size == 1 && currentMatches.size == 1 &&
                    sourceMatches.single().id == currentMatches.single().id &&
                    sourceMatches.single().bounds == currentMatches.single().bounds
                if (!sameButton) {
                    "প্রস্তাবিত বাটনটি আগের অবস্থানে নেই বা অনন্য নয়; নিরাপত্তার জন্য চাপ দেওয়া হয়নি। নতুন করে স্ক্রিন বিশ্লেষণ করুন।"
                } else {
                    actionController.clickVisibleText(decision.target).message
                }
            }
            ScreenVisionDecisionParser.Action.SCROLL_DOWN -> {
                val oldScrollables = sourceSnapshot.elements.filter { it.scrollable }
                val stillVisible = oldScrollables.any { old ->
                    snapshot.elements.any { it.scrollable && it.id == old.id && it.bounds == old.bounds }
                }
                if (!stillVisible) {
                    "আগের স্ক্রলযোগ্য উপাদানটি আর দৃশ্যমান নেই; অ্যাকশন করা হয়নি।"
                } else actionController.scroll(true).message
            }
            ScreenVisionDecisionParser.Action.SCROLL_UP -> {
                val oldScrollables = sourceSnapshot.elements.filter { it.scrollable }
                val stillVisible = oldScrollables.any { old ->
                    snapshot.elements.any { it.scrollable && it.id == old.id && it.bounds == old.bounds }
                }
                if (!stillVisible) {
                    "আগের স্ক্রলযোগ্য উপাদানটি আর দৃশ্যমান নেই; অ্যাকশন করা হয়নি।"
                } else actionController.scroll(false).message
            }
            ScreenVisionDecisionParser.Action.NONE ->
                "AI কোনো অ্যাকশন প্রস্তাব করেনি; কিছু করা হয়নি।"
        }
    }

    /** Captures and sends a screenshot only after an explicit user vision command. */
    private fun startScreenVisionAnalysis(request: ScreenVisionCommandParser.Request) {
        if (!AgentAccessibilityService.isEnabled()) {
            statusView?.text = "স্ক্রিন বুঝতে আগে Android Accessibility চালু করুন।"
            return
        }
        pendingScreenDecision = null
        pendingScreenDecisionSnapshot = null
        statusView?.text = "স্ক্রিন ক্যাপচার হচ্ছে…"
        val started = AgentAccessibilityService.captureScreen { bitmap, error ->
            if (bitmap == null) {
                android.os.Handler(mainLooper).post {
                    statusView?.text = error ?: "স্ক্রিন ক্যাপচার করা যায়নি।"
                }
                return@captureScreen
            }
            val snapshotAtCapture = AgentAccessibilityService.captureStructuredSnapshot()
            try {
                val scale = minOf(1f, 1280f / maxOf(bitmap.width, bitmap.height).toFloat())
                val resized = if (scale < 1f) {
                    android.graphics.Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt().coerceAtLeast(1),
                        (bitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else bitmap
                val imageBytes = java.io.ByteArrayOutputStream().use { output ->
                    resized.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, output)
                    output.toByteArray()
                }
                if (resized !== bitmap) resized.recycle()
                require(imageBytes.size <= 7 * 1024 * 1024) { "স্ক্রিনশট ৭ MB সীমা ছাড়িয়েছে; পাঠানো হয়নি।" }
                val files = JSONArray().put(
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put("data", android.util.Base64.encodeToString(imageBytes, android.util.Base64.NO_WRAP))
                )
                thread(name = "MuntasirScreenVision") {
                    val result = runCatching {
                        val prefs = getSharedPreferences("agent", MODE_PRIVATE)
                        val endpoint = (prefs.getString("endpoint", "https://my-ai-agent-api.asifkhanmubin70.workers.dev") ?: "")
                            .trim().trimEnd('/')
                        require(endpoint.startsWith("https://")) { "Backend HTTPS URL সঠিক নয়।" }
                        val provider = prefs.getString("ai_provider", "gemini") ?: "gemini"
                        require(provider != "local") { "Offline Local AI-তে এখনো Vision মডেল যুক্ত হয়নি। Gemini বা অন্য Cloud AI নির্বাচন করুন।" }
                        val connection = (URL("$endpoint/chat").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 20000
                            readTimeout = 90000
                            doOutput = true
                            setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        }
                        try {
                            val body = JSONObject()
                                .put("message", ScreenVisionCommandParser.buildPrompt(request))
                                .put("history", JSONArray())
                                .put("provider", provider)
                                .put("attachment", JSONObject().put("files", files).put("name", "বর্তমান স্ক্রিন.jpg"))
                            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                            val code = connection.responseCode
                            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                            val response = stream.bufferedReader().use { it.readText() }
                            val json = JSONObject(response)
                            if (code !in 200..299) throw IllegalStateException(json.optString("error", "AI সার্ভার সমস্যা ($code)"))
                            json.optString("reply").ifBlank { "AI স্ক্রিন বিশ্লেষণের উত্তর দেয়নি।" }
                        } finally {
                            connection.disconnect()
                        }
                    }
                    val reply = result.getOrNull()
                    val decision = reply?.let { ScreenVisionDecisionParser.parse(it) }
                    val message = result.fold(
                        onSuccess = { "স্ক্রিন বিশ্লেষণ:\n$it" },
                        onFailure = { "স্ক্রিন বিশ্লেষণ করা যায়নি: ${it.message ?: "অজানা সমস্যা"}" }
                    )
                    val suggestion = decision?.takeIf { it.action != ScreenVisionDecisionParser.Action.NONE }?.let {
                        val actionLabel = when (it.action) {
                            ScreenVisionDecisionParser.Action.CLICK_TEXT -> "বাটন চাপা: ${it.target}"
                            ScreenVisionDecisionParser.Action.SCROLL_DOWN -> "নিচে স্ক্রল"
                            ScreenVisionDecisionParser.Action.SCROLL_UP -> "উপরে স্ক্রল"
                            ScreenVisionDecisionParser.Action.NONE -> "কোনো অ্যাকশন নয়"
                        }
                        "\n\nAI-এর প্রস্তাব: $actionLabel (confidence ${it.confidence}). " +
                            "${it.reason}\nঅনুমোদন করতে বলুন: প্রস্তাবিত অ্যাকশন অনুমোদন করো। বাতিল করতে বলুন: প্রস্তাবিত অ্যাকশন বাতিল করো।"
                    }.orEmpty()
                    android.os.Handler(mainLooper).post {
                        pendingScreenDecision = decision?.takeIf { it.action != ScreenVisionDecisionParser.Action.NONE }
                        pendingScreenDecisionSnapshot = if (pendingScreenDecision != null) snapshotAtCapture else null
                        statusView?.text = message + suggestion
                    }
                }
            } catch (failure: Exception) {
                statusView?.text = "স্ক্রিন বিশ্লেষণ প্রস্তুত করা যায়নি: ${failure.message ?: "অজানা সমস্যা"}"
            } finally {
                bitmap.recycle()
            }
        }
        if (!started && statusView?.text == "স্ক্রিন ক্যাপচার হচ্ছে…") {
            statusView?.text = "স্ক্রিন ক্যাপচার শুরু করা যায়নি। Accessibility ও Android সংস্করণ পরীক্ষা করুন।"
        }
    }

    private fun launchRequestedApp(request: AppLaunchCommandParser.Request): String {
        return try {
            if (request.packageName == "android.settings") {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return "ফোনের Settings খোলার নির্দেশ পাঠানো হয়েছে।"
            }
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val matches = if (request.packageName != null) {
                listOf(request.packageName)
            } else {
                packageManager.queryIntentActivities(launcherIntent, 0)
                    .mapNotNull { it.activityInfo?.packageName?.let { pkg ->
                        val label = packageManager.getApplicationLabel(it.activityInfo.applicationInfo).toString()
                        if (label.contains(request.appName, ignoreCase = true) ||
                            request.appName.contains(label, ignoreCase = true)) pkg to label else null
                    } }
                    .distinctBy { it.first }
                    .map { it.first }
            }
            if (matches.isEmpty()) return "“${request.appName}” নামে কোনো ইনস্টল করা অ্যাপ পাওয়া যায়নি।"
            if (matches.size > 1) {
                val labels = matches.take(6).mapNotNull { pkg ->
                    runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
                }
                return "একাধিক অ্যাপ মিলে গেছে: ${labels.joinToString("、")}। কোনটি খুলব বলুন।"
            }
            val launchIntent = packageManager.getLaunchIntentForPackage(matches.single())
                ?: return "অ্যাপটি খোলার Launch Activity পাওয়া যায়নি।"
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launchIntent)
            "ঠিক আছে, ${request.appName} অ্যাপ খোলার নির্দেশ পাঠানো হয়েছে।"
        } catch (error: Exception) {
            "অ্যাপ খোলা যায়নি: ${error.message ?: "ফোনের অনুমতি বা অ্যাপ সমস্যা"}"
        }
    }

    private fun startVoiceRecognition() {
        try {
            val resultIntent = Intent(this, FloatingSpeechResultReceiver::class.java)
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val resultPendingIntent = PendingIntent.getBroadcast(this, 7412, resultIntent, pendingFlags)
            val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "মুনতাসীরকে নির্দেশ বলুন")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_RESULTS_PENDINGINTENT, resultPendingIntent)
                putExtra(RecognizerIntent.EXTRA_RESULTS_PENDINGINTENT_BUNDLE, android.os.Bundle())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(speechIntent)
            statusView?.text = "ভয়েস ইনপুট খুলেছে। কথা বলুন…"
        } catch (error: Exception) {
            statusView?.text = "ভয়েস ইনপুট চালু করা যায়নি: ${error.message ?: "Speech service পাওয়া যায়নি"}"
        }
    }

    private fun acceptVoiceCommand(command: String) {
        android.os.Handler(mainLooper).post {
            if (panel == null) togglePanel()
            statusView?.text = "শোনা হয়েছে: $command"
            sendCommand(command)
        }
    }

    private fun sendCommand(command: String) {
        val localReply = handleLocalCommand(command)
        if (localReply != null) {
            statusView?.text = localReply
            inputView?.setText("")
            return
        }
        statusView?.text = "AI-তে নির্দেশ পাঠানো হচ্ছে…"
        inputView?.isEnabled = false
        thread(name = "MuntasirFloatingChat") {
            val result = runCatching {
                val prefs = getSharedPreferences("agent", MODE_PRIVATE)
                val endpoint = (prefs.getString("endpoint", "https://my-ai-agent-api.asifkhanmubin70.workers.dev") ?: "").trim().trimEnd('/')
                require(endpoint.startsWith("https://")) { "Backend HTTPS URL সঠিক নয়।" }
                val connection = (URL("$endpoint/chat").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 15000
                    readTimeout = 60000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                try {
                    val body = JSONObject()
                        .put("message", command)
                        .put("history", JSONArray())
                        .put("provider", prefs.getString("ai_provider", "gemini") ?: "gemini")
                    connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    val code = connection.responseCode
                    val response = (if (code in 200..299) connection.inputStream else connection.errorStream)
                        .bufferedReader().use { it.readText() }
                    val json = JSONObject(response)
                    if (code !in 200..299) throw IllegalStateException(json.optString("error", "Backend error ($code)"))
                    json.optString("reply").ifBlank { "AI কোনো উত্তর দেয়নি।" }
                } finally { connection.disconnect() }
            }
            val message = result.fold(
                onSuccess = { "আসসালামু আলাইকুম।\n$it" },
                onFailure = { "Backend-এ পাঠানো যায়নি: ${it.message ?: "অজানা সমস্যা"}" }
            )
            android.os.Handler(mainLooper).post {
                statusView?.text = message
                inputView?.isEnabled = true
                inputView?.setText("")
            }
        }
    }

    private fun removePanel() {
        panel?.let { runCatching { windowManager.removeView(it) } }
        panel = null
        statusView = null
        inputView = null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_VOICE_RESULT) {
            val spoken = intent.getStringExtra(EXTRA_VOICE_TEXT).orEmpty().trim()
            if (spoken.isNotBlank()) acceptVoiceCommand(spoken)
            else statusView?.text = "কোনো ভয়েস নির্দেশ পাওয়া যায়নি। আবার চেষ্টা করুন।"
        }
        return START_STICKY
    }

    override fun onDestroy() {
        removePanel()
        bubble?.let { runCatching { windowManager.removeView(it) } }
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_VOICE_RESULT = "com.myagent.assistant.FLOATING_VOICE_RESULT"
        const val EXTRA_VOICE_TEXT = "recognized_text"
    }
}
