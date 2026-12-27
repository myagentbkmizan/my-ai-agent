package com.myagent.assistant

data class OverlayPosition(val x: Int, val y: Int)

/** Keeps the floating control within the usable display bounds. */
internal object OverlayPositionPolicy {
    fun clamp(x: Int, y: Int, screenWidth: Int, screenHeight: Int, viewWidth: Int, viewHeight: Int): OverlayPosition {
        if (screenWidth <= 0 || screenHeight <= 0 || viewWidth <= 0 || viewHeight <= 0) {
            return OverlayPosition(0, 0)
        }
        val maxX = (screenWidth - viewWidth).coerceAtLeast(0)
        val maxY = (screenHeight - viewHeight).coerceAtLeast(0)
        return OverlayPosition(x.coerceIn(0, maxX), y.coerceIn(0, maxY))
    }
}
