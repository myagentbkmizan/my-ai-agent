package com.myagent.assistant

/** Keeps the compact command panel within narrow display widths. */
internal object OverlayPanelPolicy {
    fun width(screenWidth: Int, preferredWidth: Int, horizontalMargin: Int): Int {
        if (screenWidth <= 0 || preferredWidth <= 0) return 0
        val margin = horizontalMargin.coerceAtLeast(0)
        val available = (screenWidth - margin * 2).coerceAtLeast(1)
        return minOf(preferredWidth, available)
    }
}
