package com.myagent.assistant

/** Prevents applying a vision suggestion to a screen or control that has changed. */
internal object ScreenVisionDecisionGuard {
    fun isCurrent(
        decision: ScreenVisionDecisionParser.Decision,
        source: ScreenSnapshot,
        current: ScreenSnapshot
    ): Boolean {
        if (source.packageName.isBlank() || source.packageName != current.packageName) return false
        return when (decision.action) {
            ScreenVisionDecisionParser.Action.CLICK_TEXT -> {
                val before = source.buttons.filter {
                    it.enabled && it.label.equals(decision.target, ignoreCase = true)
                }
                val now = current.buttons.filter {
                    it.enabled && it.label.equals(decision.target, ignoreCase = true)
                }
                before.size == 1 && now.size == 1 &&
                    before.single().id == now.single().id &&
                    before.single().bounds == now.single().bounds
            }
            ScreenVisionDecisionParser.Action.SCROLL_DOWN,
            ScreenVisionDecisionParser.Action.SCROLL_UP -> {
                source.elements.filter { it.scrollable }.any { old ->
                    current.elements.any { it.scrollable && it.id == old.id && it.bounds == old.bounds }
                }
            }
            ScreenVisionDecisionParser.Action.NONE -> false
        }
    }
}
