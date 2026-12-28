package com.myagent.assistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional user-enabled Android UI bridge. Screen content is read only on explicit request.
 * No accessibility event stream is uploaded or stored.
 */
class AgentAccessibilityService : AccessibilityService() {
    enum class ClickResult { CLICKED, NOT_FOUND, AMBIGUOUS, UNAVAILABLE, FAILED }

    companion object {
        @Volatile private var active: AgentAccessibilityService? = null

        fun isEnabled(): Boolean = active != null
        fun goHome(): Boolean = active?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) ?: false
        fun goBack(): Boolean = active?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) ?: false
        fun openRecents(): Boolean = active?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) ?: false

        fun tap(x: Float, y: Float): Boolean {
            val service = active ?: return false
            val metrics = service.resources.displayMetrics
            if (!ScreenCoordinateValidator.isPointWithin(x, y, metrics.widthPixels, metrics.heightPixels)) return false
            val path = Path().apply { moveTo(x, y) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
                .build()
            return service.dispatchGesture(gesture, null, null)
        }

        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long = 350): Boolean {
            val service = active ?: return false
            val metrics = service.resources.displayMetrics
            if (!ScreenCoordinateValidator.isSwipeWithin(
                    x1, y1, x2, y2, metrics.widthPixels, metrics.heightPixels
                )) return false
            val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, duration.coerceIn(80, 1500)))
                .build()
            return service.dispatchGesture(gesture, null, null)
        }

        /**
         * Captures the current display only after the user explicitly requests it.
         * Android 11+ Accessibility screenshot API; secure windows may be blank/blocked.
         */
        fun captureScreen(callback: (Bitmap?, String?) -> Unit): Boolean {
            val service = active ?: return false
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                callback(null, "এই Android সংস্করণে Accessibility screenshot API নেই।")
                return false
            }
            return try {
                service.takeScreenshot(
                    android.view.Display.DEFAULT_DISPLAY,
                    service.mainExecutor,
                    object : TakeScreenshotCallback {
                        override fun onSuccess(result: ScreenshotResult) {
                            val buffer = result.hardwareBuffer
                            try {
                                val hardwareBitmap = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                                val softwareBitmap = hardwareBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                                hardwareBitmap?.recycle()
                                callback(softwareBitmap, if (softwareBitmap == null) "স্ক্রিনশট তৈরি করা যায়নি।" else null)
                            } catch (error: Exception) {
                                callback(null, "স্ক্রিনশট প্রসেস করা যায়নি: ${error.message ?: "অজানা ত্রুটি"}")
                            } finally {
                                buffer.close()
                            }
                        }

                        override fun onFailure(errorCode: Int) {
                            callback(null, "Android স্ক্রিনশট নিতে দেয়নি (error $errorCode)। Secure screen বা অনুমতি সীমাবদ্ধতা হতে পারে।")
                        }
                    }
                )
                true
            } catch (error: Exception) {
                callback(null, "স্ক্রিনশট শুরু করা যায়নি: ${error.message ?: "অজানা ত্রুটি"}")
                false
            }
        }

        fun activeScreenText(maxChars: Int = 5000): String {
            val limit = ScreenObservationPolicy.textLimit(maxChars)
            if (limit == 0) return ""
            val service = active ?: return ""
            val root = service.rootInActiveWindow ?: return ""
            val output = StringBuilder()
            fun visit(node: AccessibilityNodeInfo?, depth: Int, path: String) {
                if (node == null || depth > 12 || output.length >= limit) return
                val label = when {
                    node.isPassword -> ""
                    node.isEditable -> listOf(node.hintText, node.contentDescription).filterNotNull().joinToString(" ").trim()
                    else -> listOf(node.text, node.contentDescription).filterNotNull().joinToString(" ").trim()
                }
                if (label.isNotBlank()) output.append(label).append("\n")
                for (i in 0 until node.childCount) visit(node.getChild(i), depth + 1, "$path.$i")
            }
            visit(root, 0, "0")
            return output.toString().take(limit)
        }

        /** Captures a bounded, structured view of the active UI on explicit request. */
        fun captureStructuredSnapshot(maxItems: Int = 200): ScreenSnapshot {
            val limit = ScreenObservationPolicy.snapshotLimit(maxItems)
            val service = active ?: return ScreenSnapshot("", emptyList(), System.currentTimeMillis())
            val root = service.rootInActiveWindow ?: return ScreenSnapshot("", emptyList(), System.currentTimeMillis())
            if (limit == 0) return ScreenSnapshot(root.packageName?.toString().orEmpty(), emptyList(), System.currentTimeMillis())
            val elements = mutableListOf<ScreenElement>()
            val buttonCandidates = mutableListOf<VisibleButtonDetector.Candidate>()
            fun visit(node: AccessibilityNodeInfo?, depth: Int, path: String) {
                if (node == null || depth > 16 || elements.size >= limit) return
                if (node.isVisibleToUser) {
                    val label = when {
                        node.isPassword -> ""
                        node.isEditable -> listOf(node.hintText, node.contentDescription).filterNotNull().joinToString(" ").trim()
                        else -> listOf(node.text, node.contentDescription).filterNotNull().joinToString(" ").trim()
                    }
                    val bounds = android.graphics.Rect()
                    node.getBoundsInScreen(bounds)
                    buttonCandidates += VisibleButtonDetector.Candidate(
                        id = "${node.viewIdResourceName.orEmpty()}|${node.className}|$path",
                        label = label.take(240),
                        role = node.className?.toString().orEmpty().substringAfterLast('.'),
                        resourceId = node.viewIdResourceName.orEmpty(),
                        bounds = bounds.flattenToString(),
                        top = bounds.top,
                        left = bounds.left,
                        visible = node.isVisibleToUser && bounds.width() > 0 && bounds.height() > 0,
                        enabled = node.isEnabled,
                        clickable = node.isClickable,
                        password = node.isPassword
                    )
                    if (label.isNotBlank() || node.isClickable || node.isEditable || node.isScrollable) {
                        val identity = "${node.viewIdResourceName.orEmpty()}|${node.className}|$path"
                        elements += ScreenElement(
                            id = identity,
                            label = label.take(240),
                            role = node.className?.toString().orEmpty().substringAfterLast('.'),
                            bounds = bounds.flattenToString(),
                            clickable = node.isClickable,
                            editable = node.isEditable,
                            scrollable = node.isScrollable,
                            password = node.isPassword
                        )
                    }
                }
                for (i in 0 until node.childCount) visit(node.getChild(i), depth + 1, "$path.$i")
            }
            visit(root, 0, "0")
            val buttons = VisibleButtonDetector.detect(buttonCandidates, 80)
            return ScreenSnapshot(root.packageName?.toString().orEmpty(), elements, System.currentTimeMillis(), buttons)
        }

        fun clickVisibleText(target: String): ClickResult {
            val service = active ?: return ClickResult.UNAVAILABLE
            val root = service.rootInActiveWindow ?: return ClickResult.UNAVAILABLE
            val needle = target.trim().lowercase(java.util.Locale.ROOT)
            if (!ScreenObservationPolicy.acceptsTargetLength(needle.length)) return ClickResult.NOT_FOUND

            fun clickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
                var candidate: AccessibilityNodeInfo? = node
                while (candidate != null) {
                    if (candidate.isClickable && candidate.isEnabled && candidate.isVisibleToUser) return candidate
                    candidate = candidate.parent
                }
                return null
            }

            fun collect(node: AccessibilityNodeInfo?, exactOnly: Boolean, output: MutableMap<String, AccessibilityNodeInfo>) {
                // Never use password-field content or descendants as click targets.
                if (node == null || node.isPassword) return
                if (node.isVisibleToUser && node.isEnabled) {
                    val label = (if (node.isEditable) listOf(node.hintText, node.contentDescription)
                        else listOf(node.text, node.contentDescription))
                        .filterNotNull().joinToString(" ").trim().lowercase(java.util.Locale.ROOT)
                    val matches = if (exactOnly) label == needle else label.contains(needle)
                    if (matches) {
                        val clickable = clickableAncestor(node)
                        if (clickable != null) {
                            val bounds = android.graphics.Rect()
                            clickable.getBoundsInScreen(bounds)
                            val key = "${clickable.className}|${clickable.viewIdResourceName}|${bounds.flattenToString()}"
                            output.putIfAbsent(key, clickable)
                        }
                    }
                }
                for (i in 0 until node.childCount) collect(node.getChild(i), exactOnly, output)
            }

            // Prefer a unique exact label. If none exists, allow a unique partial
            // match. Ambiguous matches are refused rather than clicking the first.
            val exactMatches = linkedMapOf<String, AccessibilityNodeInfo>()
            collect(root, true, exactMatches)
            val candidates = if (exactMatches.isNotEmpty()) exactMatches else linkedMapOf<String, AccessibilityNodeInfo>().also {
                collect(root, false, it)
            }
            if (candidates.isEmpty()) return ClickResult.NOT_FOUND
            if (candidates.size > 1) return ClickResult.AMBIGUOUS
            return if (candidates.values.first().performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                ClickResult.CLICKED
            } else ClickResult.FAILED
        }

        fun scrollActiveWindow(forward: Boolean = true): Boolean {
            val root = active?.rootInActiveWindow ?: return false
            fun scroll(node: AccessibilityNodeInfo?): Boolean {
                if (node == null) return false
                if (node.isVisibleToUser && node.isScrollable) {
                    val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                    if (node.performAction(action)) return true
                }
                for (i in 0 until node.childCount) if (scroll(node.getChild(i))) return true
                return false
            }
            return scroll(root)
        }

        fun visibleControls(maxItems: Int = 80): List<String> {
            val limit = ScreenObservationPolicy.controlLimit(maxItems)
            if (limit == 0) return emptyList()
            val root = active?.rootInActiveWindow ?: return emptyList()
            val found = mutableListOf<String>()
            fun visit(node: AccessibilityNodeInfo?, depth: Int) {
                // Password fields are intentionally omitted from visible control summaries.
                if (node == null || node.isPassword || depth > 14 || found.size >= limit) return
                val label = (if (node.isEditable) listOf(node.hintText, node.contentDescription)
                    else listOf(node.text, node.contentDescription))
                    .filterNotNull().joinToString(" ").trim()
                if (node.isVisibleToUser && label.isNotBlank()) {
                    val bounds = android.graphics.Rect()
                    node.getBoundsInScreen(bounds)
                    found.add("${if (node.isClickable) "[ক্লিকযোগ্য] " else ""}${label.take(120)} @ ${bounds.centerX()},${bounds.centerY()}")
                }
                for (i in 0 until node.childCount) visit(node.getChild(i), depth + 1)
            }
            visit(root, 0)
            return found
        }

        fun typeIntoFocusedField(text: String): Boolean {
            val service = active ?: return false
            val node = service.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
            val args = Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text.take(2000))
            }
            return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Deliberately do not collect or transmit continuous screen events.
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        active = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        active = null
        super.onDestroy()
    }
}
