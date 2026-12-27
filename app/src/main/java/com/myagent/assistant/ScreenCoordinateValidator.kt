package com.myagent.assistant

/**
 * Pure screen-coordinate validation shared by every UI gesture entry point.
 * Coordinates use Android display pixels with an exclusive right/bottom edge.
 */
internal object ScreenCoordinateValidator {
    fun isPointWithin(x: Float, y: Float, width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0 || !x.isFinite() || !y.isFinite()) return false
        return x >= 0f && y >= 0f && x < width.toFloat() && y < height.toFloat()
    }

    fun isSwipeWithin(
        x1: Float, y1: Float, x2: Float, y2: Float,
        width: Int, height: Int
    ): Boolean = isPointWithin(x1, y1, width, height) &&
        isPointWithin(x2, y2, width, height)
}
