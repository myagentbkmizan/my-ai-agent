package com.myagent.assistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.content.Intent
import android.os.Bundle

/**
 * Optional user-enabled Android UI bridge.
 * It exposes only explicit commands from this app; Android shows the system Accessibility consent.
 */
class AgentAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile private var active: AgentAccessibilityService? = null
        fun isEnabled(): Boolean = active != null
        fun goHome(): Boolean = active?.performGlobalAction(GLOBAL_ACTION_HOME) ?: false
        fun goBack(): Boolean = active?.performGlobalAction(GLOBAL_ACTION_BACK) ?: false
        fun openRecents(): Boolean = active?.performGlobalAction(GLOBAL_ACTION_RECENTS) ?: false
        fun tap(x: Float, y: Float): Boolean {
            val service = active ?: return false
            val path = Path().apply { moveTo(x, y) }
            val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 80)).build()
            return service.dispatchGesture(gesture, null, null)
        }
        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, duration: Long = 350): Boolean {
            val service = active ?: return false
            val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
            val gesture = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, duration.coerceIn(80, 1500))).build()
            return service.dispatchGesture(gesture, null, null)
        }
        fun typeIntoFocusedField(text: String): Boolean {
            val service = active ?: return false
            val node = service.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
            val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text.take(2000)) }
            return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }
    }

    override fun onServiceConnected() { super.onServiceConnected(); active = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* Screen text is not collected or uploaded. */ }
    override fun onInterrupt() { }
    override fun onUnbind(intent: Intent?): Boolean { active = null; return super.onUnbind(intent) }
    override fun onDestroy() { active = null; super.onDestroy() }
}
