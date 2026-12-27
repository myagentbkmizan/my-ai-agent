package com.myagent.assistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Optional user-enabled Android UI bridge. Screen content is read only on explicit request.
 * No accessibility event stream is uploaded or stored.
 */
class AgentAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile private var active: AgentAccessibilityService? = null

        fun isEnabled(): Boolean = active != null
        fun goHome(): Boolean = active?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) ?: false
        fun goBack(): Boolean = active?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) ?: false
        fun openRecents(): Boolean = active?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS) ?: false

        fun tap(x: Float, y: Float): Boolean {
            val service = active ?: return false
            val path = Path().apply { moveTo(x, y) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 80))
                .build()
            return service.dispatchGesture(gesture, null, null)
        }

        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long = 350): Boolean {
            val service = active ?: return false
            val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, duration.coerceIn(80, 1500)))
                .build()
            return service.dispatchGesture(gesture, null, null)
        }

        fun activeScreenText(maxChars: Int = 5000): String {
            val service = active ?: return ""
            val root = service.rootInActiveWindow ?: return ""
            val output = StringBuilder()
            fun visit(node: AccessibilityNodeInfo?, depth: Int) {
                if (node == null || depth > 12 || output.length >= maxChars) return
                val label = listOf(node.text, node.contentDescription).filterNotNull().joinToString(" ").trim()
                if (label.isNotBlank()) output.append(label).append("\n")
                for (i in 0 until node.childCount) visit(node.getChild(i), depth + 1)
            }
            visit(root, 0)
            return output.toString().take(maxChars)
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
