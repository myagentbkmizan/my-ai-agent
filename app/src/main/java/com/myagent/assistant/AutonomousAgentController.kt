package com.myagent.assistant

/**
 * Local action bridge for user-authorized Android UI automation.
 *
 * This is a bounded primitive layer, not a self-directed vision model:
 * a planner must inspect the current screen, request one action at a time,
 * then explicitly verify the resulting screen before continuing.
 */
class AutonomousAgentController {
    data class Observation(
        val screenText: String,
        val visibleControls: List<String>,
        val accessibilityEnabled: Boolean,
        val snapshot: ScreenSnapshot? = null,
        val changes: ScreenDiff? = null
    )

    data class ActionResult(
        val success: Boolean,
        val action: String,
        val message: String
    )

    @Volatile private var stopped = false
    private val actionBudget = TaskActionBudget()
    @Volatile private var previousSnapshot: ScreenSnapshot? = null

    fun beginTask() {
        stopped = false
        previousSnapshot = null
        actionBudget.reset()
    }

    fun stop() {
        stopped = true
    }

    fun observe(): Observation {
        if (stopped) return Observation("", emptyList(), AgentAccessibilityService.isEnabled())
        val enabled = AgentAccessibilityService.isEnabled()
        if (!enabled) return Observation("", emptyList(), false)
        val snapshot = AgentAccessibilityService.captureStructuredSnapshot()
        val changes = previousSnapshot?.let { ScreenObservationAnalyzer.compare(it, snapshot) }
        previousSnapshot = snapshot
        return Observation(
            AgentAccessibilityService.activeScreenText(8000),
            AgentAccessibilityService.visibleControls(80),
            true,
            snapshot,
            changes
        )
    }

    /**
     * Call after the UI has had time to update. A dispatched gesture alone is
     * not proof that the requested operation succeeded.
     */
    fun verifyExpectedText(expectedText: String): ActionResult {
        if (stopped) return ActionResult(false, "verify", "কাজটি বন্ধ করা হয়েছে; যাচাই করা হয়নি।")
        if (!AgentAccessibilityService.isEnabled()) {
            return ActionResult(false, "verify", "Accessibility অনুমতি চালু নেই; ফলাফল যাচাই করা যায়নি।")
        }
        val expected = expectedText.trim()
        if (expected.isBlank()) return ActionResult(false, "verify", "যাচাইয়ের জন্য প্রত্যাশিত লেখা দিতে হবে।")
        val current = AgentAccessibilityService.activeScreenText(8000)
        val matched = current.contains(expected, ignoreCase = true)
        return ActionResult(
            matched,
            "verify",
            if (matched) "যাচাই সফল: প্রত্যাশিত লেখা বর্তমান স্ক্রিনে পাওয়া গেছে।"
            else "যাচাই সফল হয়নি: প্রত্যাশিত লেখা বর্তমান স্ক্রিনে পাওয়া যায়নি। অ্যাকশন সফল হয়েছে ধরে নেওয়া যাবে না।"
        )
    }

    /**
     * Conservative recovery: stop the current task instead of blindly
     * repeating a possibly non-idempotent tap or navigating away from user data.
     */
    fun recoverSafely(reason: String): ActionResult {
        stopped = true
        val detail = reason.trim().take(180).ifBlank { "অ্যাকশনের ফলাফল নিশ্চিত নয়।" }
        return ActionResult(false, "safe_recovery", "নিরাপত্তার জন্য কাজ থামানো হয়েছে। $detail স্ক্রিন পরীক্ষা করে নতুন নির্দেশ দিন।")
    }

    fun clickVisibleText(label: String): ActionResult {
        val risk = AgentSafetyPolicy.classify(
            AgentAccessibilityService.activeScreenText(2000) + " " + label
        )
        if (risk != AgentSafetyPolicy.Risk.LOW) {
            return ActionResult(
                false,
                "click_text",
                if (risk == AgentSafetyPolicy.Risk.BLOCKED)
                    "নিরাপত্তা নীতির কারণে এই অ্যাকশনটি ব্লক করা হয়েছে।"
                else
                    "এই সংবেদনশীল অ্যাকশন স্বয়ংক্রিয়ভাবে করা হবে না; ব্যবহারকারীকে নিজে যাচাই ও নিশ্চিত করতে হবে।"
            )
        }
        if (stopped) return ActionResult(false, "click_text", "কাজটি বন্ধ করা হয়েছে।")
        if (!AgentAccessibilityService.isEnabled()) {
            return ActionResult(false, "click_text", "ফোনের Accessibility অনুমতি চালু নেই।")
        }
        if (!actionBudget.tryConsume()) {
            stopped = true
            return ActionResult(false, "click_text", "নিরাপত্তার জন্য এই কাজের অ্যাকশন সীমা শেষ হয়েছে।")
        }
        return when (AgentAccessibilityService.clickVisibleText(label)) {
            AgentAccessibilityService.ClickResult.CLICKED ->
                ActionResult(true, "click_text", "মিল পাওয়া বাটনে চাপ দেওয়া হয়েছে; পরের স্ক্রিন যাচাই করুন।")
            AgentAccessibilityService.ClickResult.NOT_FOUND ->
                ActionResult(false, "click_text", "এই লেখার সঙ্গে মেলে এমন দৃশ্যমান বাটন পাওয়া যায়নি।")
            AgentAccessibilityService.ClickResult.AMBIGUOUS ->
                ActionResult(false, "click_text", "একাধিক বাটনে এই লেখার মিল আছে; ভুল বাটন এড়াতে কিছু চাপা হয়নি।")
            AgentAccessibilityService.ClickResult.UNAVAILABLE ->
                ActionResult(false, "click_text", "সক্রিয় স্ক্রিন পড়া যাচ্ছে না; অ্যাপ/Accessibility অবস্থা পরীক্ষা করুন।")
            AgentAccessibilityService.ClickResult.FAILED ->
                ActionResult(false, "click_text", "মিল পাওয়া বাটনে Android চাপ দিতে পারেনি।")
        }
    }

    fun tap(x: Float, y: Float): ActionResult = perform("tap", AgentAccessibilityService.activeScreenText(2000)) {
        AgentAccessibilityService.tap(x, y)
    }

    fun typeText(text: String): ActionResult = perform(
        "type_text",
        AgentAccessibilityService.activeScreenText(2000) + " " + text.take(500)
    ) {
        text.isNotBlank() && text.length <= 2000 && AgentAccessibilityService.typeIntoFocusedField(text)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float): ActionResult = perform("swipe", AgentAccessibilityService.activeScreenText(2000)) {
        AgentAccessibilityService.swipe(x1, y1, x2, y2)
    }

    fun scroll(forward: Boolean = true): ActionResult = perform("scroll") {
        AgentAccessibilityService.scrollActiveWindow(forward)
    }

    fun back(): ActionResult = perform("back", AgentAccessibilityService.activeScreenText(2000)) {
        AgentAccessibilityService.goBack()
    }

    fun goHome(): ActionResult = perform("home", AgentAccessibilityService.activeScreenText(2000)) {
        AgentAccessibilityService.goHome()
    }

    fun openRecents(): ActionResult = perform("recents", AgentAccessibilityService.activeScreenText(2000)) {
        AgentAccessibilityService.openRecents()
    }

    private inline fun perform(name: String, riskContext: String? = null, action: () -> Boolean): ActionResult {
        if (stopped) return ActionResult(false, name, "কাজটি বন্ধ করা হয়েছে।")
        if (riskContext != null && !AgentActionGuard.mayPerformWithoutConfirmation(riskContext)) {
            return ActionResult(false, name, "স্ক্রিন বা ইনপুটে সংবেদনশীল কাজের ইঙ্গিত পাওয়া গেছে; নিরাপত্তার জন্য স্বয়ংক্রিয় অ্যাকশন করা হয়নি।")
        }
        if (!AgentAccessibilityService.isEnabled()) {
            return ActionResult(false, name, "ফোনের Accessibility অনুমতি চালু নেই।")
        }
        if (!actionBudget.tryConsume()) {
            stopped = true
            return ActionResult(false, name, "নিরাপত্তার জন্য এই কাজের অ্যাকশন সীমা শেষ হয়েছে।")
        }
        val success = runCatching(action).getOrDefault(false)
        return ActionResult(
            success,
            name,
            if (success) "অ্যাকশন Android-এ পাঠানো হয়েছে; ফলাফল আলাদাভাবে যাচাই করতে হবে."
            else "অ্যাকশনটি সম্পন্ন হয়নি; স্ক্রিন বা অনুমতি যাচাই করুন।"
        )
    }

    companion object {
        const val MAX_ACTIONS_PER_TASK = 20
    }
}
