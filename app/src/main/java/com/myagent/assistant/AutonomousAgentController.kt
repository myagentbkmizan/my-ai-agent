package com.myagent.assistant

/**
 * Local action bridge for user-authorized Android UI automation.
 *
 * This is a bounded primitive layer, not a self-directed vision model:
 * a planner must inspect the current screen and request one action at a time.
 */
class AutonomousAgentController {
    data class Observation(
        val screenText: String,
        val visibleControls: List<String>,
        val accessibilityEnabled: Boolean
    )

    data class ActionResult(
        val success: Boolean,
        val action: String,
        val message: String
    )

    @Volatile private var stopped = false
    private var actionsInCurrentTask = 0

    fun beginTask() {
        stopped = false
        actionsInCurrentTask = 0
    }

    fun stop() {
        stopped = true
    }

    fun observe(): Observation {
        if (stopped) return Observation("", emptyList(), AgentAccessibilityService.isEnabled())
        return Observation(
            AgentAccessibilityService.activeScreenText(8000),
            AgentAccessibilityService.visibleControls(80),
            AgentAccessibilityService.isEnabled()
        )
    }

    fun clickVisibleText(label: String): ActionResult {
        val normalized = label.lowercase(java.util.Locale.ROOT)
        val moneyAction = listOf(
            "spin", "bet", "wager", "deposit", "withdraw", "buy", "purchase", "cashier",
            "স্পিন", "বাজি", "বেট", "ডিপোজিট", "উত্তোলন", "কিনুন", "টাকা জমা"
        ).any { normalized.contains(it) }
        if (moneyAction) {
            return ActionResult(false, "click_text", "নিরাপত্তার জন্য বাজি/স্পিন/ডিপোজিট/টাকা লেনদেনের বোতাম স্বয়ংক্রিয়ভাবে চাপা হবে না।")
        }
        return perform("click_text") { AgentAccessibilityService.clickVisibleText(label) }
    }

    fun tap(x: Float, y: Float): ActionResult = perform("tap") {
        AgentAccessibilityService.tap(x, y)
    }

    fun typeText(text: String): ActionResult = perform("type_text") {
        text.isNotBlank() && AgentAccessibilityService.typeIntoFocusedField(text)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float): ActionResult = perform("swipe") {
        AgentAccessibilityService.swipe(x1, y1, x2, y2)
    }

    fun scroll(forward: Boolean = true): ActionResult = perform("scroll") {
        AgentAccessibilityService.scrollActiveWindow(forward)
    }

    fun back(): ActionResult = perform("back") {
        AgentAccessibilityService.goBack()
    }

    fun goHome(): ActionResult = perform("home") {
        AgentAccessibilityService.goHome()
    }

    fun openRecents(): ActionResult = perform("recents") {
        AgentAccessibilityService.openRecents()
    }

    private inline fun perform(name: String, action: () -> Boolean): ActionResult {
        if (stopped) return ActionResult(false, name, "কাজটি বন্ধ করা হয়েছে।")
        if (!AgentAccessibilityService.isEnabled()) {
            return ActionResult(false, name, "ফোনের Accessibility অনুমতি চালু নেই।")
        }
        if (actionsInCurrentTask >= MAX_ACTIONS_PER_TASK) {
            stopped = true
            return ActionResult(false, name, "নিরাপত্তার জন্য এই কাজের অ্যাকশন সীমা শেষ হয়েছে।")
        }
        actionsInCurrentTask += 1
        val success = runCatching(action).getOrDefault(false)
        return ActionResult(
            success,
            name,
            if (success) "অ্যাকশনটি Android-এ পাঠানো হয়েছে।" else "অ্যাকশনটি সম্পন্ন হয়নি; স্ক্রিন বা অনুমতি যাচাই করুন।"
        )
    }

    companion object {
        const val MAX_ACTIONS_PER_TASK = 20
    }
}
