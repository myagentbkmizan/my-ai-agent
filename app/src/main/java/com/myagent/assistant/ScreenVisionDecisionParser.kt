package com.myagent.assistant

/** Parses only a small allowlist of screen actions proposed by the vision model. */
internal object ScreenVisionDecisionParser {
    enum class Action { CLICK_TEXT, SCROLL_DOWN, SCROLL_UP, NONE }

    data class Decision(
        val action: Action,
        val target: String,
        val confidence: Double,
        val reason: String
    )

    fun parse(reply: String, minimumConfidence: Double = 0.80): Decision? {
        if (reply.isBlank() || !minimumConfidence.isFinite() || minimumConfidence !in 0.0..1.0) return null
        val actionText = Regex("(?im)^ACTION[ \\t]*:[ \\t]*(CLICK_TEXT|SCROLL_DOWN|SCROLL_UP|NONE)[ \\t]*$")
            .find(reply)?.groupValues?.getOrNull(1)?.uppercase(java.util.Locale.ROOT) ?: return null
        val confidenceText = Regex("(?im)^CONFIDENCE[ \\t]*:[ \\t]*(0(?:\\.\\d+)?|1(?:\\.0+)?)[ \\t]*$")
            .find(reply)?.groupValues?.getOrNull(1) ?: return null
        val confidence = confidenceText.toDoubleOrNull() ?: return null
        if (!confidence.isFinite() || confidence < minimumConfidence || confidence > 1.0) return null
        val target = Regex("(?im)^TARGET[ \\t]*:[ \\t]*(.*)$").find(reply)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val reason = Regex("(?im)^REASON[ \\t]*:[ \\t]*(.*)$").find(reply)?.groupValues?.getOrNull(1)?.trim().orEmpty().take(240)
        val action = Action.valueOf(actionText)
        if (action == Action.CLICK_TEXT && (target.isBlank() || target.length > 240)) return null
        return Decision(action, target, confidence, reason)
    }
}
