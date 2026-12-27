package com.myagent.assistant

/**
 * Parses explicit coordinate gestures from a user command.
 * Display-bound validation is deliberately handled separately by ScreenCoordinateValidator.
 */
internal object AgentCoordinateCommandParser {
    data class TapCoordinates(val x: Float, val y: Float)
    data class SwipeCoordinates(val startX: Float, val startY: Float, val endX: Float, val endY: Float)

    private val tapPattern = Regex(
        "^(?:ট্যাপ|tap)\\s*[:：]?\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,， ]\\s*(-?\\d+(?:\\.\\d+)?)$",
        RegexOption.IGNORE_CASE
    )
    private val swipePattern = Regex(
        "^(?:সোয়াইপ|swipe)\\s*[:：]?\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,， ]\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,， ]\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,， ]\\s*(-?\\d+(?:\\.\\d+)?)$",
        RegexOption.IGNORE_CASE
    )

    fun parseTap(command: String): TapCoordinates? {
        val match = tapPattern.matchEntire(command.trim()) ?: return null
        val x = match.groupValues[1].toFloatOrNull() ?: return null
        val y = match.groupValues[2].toFloatOrNull() ?: return null
        if (!x.isFinite() || !y.isFinite()) return null
        return TapCoordinates(x, y)
    }

    fun parseSwipe(command: String): SwipeCoordinates? {
        val match = swipePattern.matchEntire(command.trim()) ?: return null
        val values = (1..4).map { match.groupValues[it].toFloatOrNull() ?: return null }
        if (values.any { !it.isFinite() }) return null
        return SwipeCoordinates(values[0], values[1], values[2], values[3])
    }
}
