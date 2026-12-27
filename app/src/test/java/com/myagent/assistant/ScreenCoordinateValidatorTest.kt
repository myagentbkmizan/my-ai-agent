package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenCoordinateValidatorTest {
    @Test
    fun acceptsPointsInsideDisplay() {
        assertTrue(ScreenCoordinateValidator.isPointWithin(0f, 0f, 360, 800))
        assertTrue(ScreenCoordinateValidator.isPointWithin(359.9f, 799.9f, 360, 800))
    }

    @Test
    fun rejectsNegativeAndOutsidePoints() {
        assertFalse(ScreenCoordinateValidator.isPointWithin(-1f, 10f, 360, 800))
        assertFalse(ScreenCoordinateValidator.isPointWithin(10f, -1f, 360, 800))
        assertFalse(ScreenCoordinateValidator.isPointWithin(360f, 10f, 360, 800))
        assertFalse(ScreenCoordinateValidator.isPointWithin(10f, 800f, 360, 800))
    }

    @Test
    fun rejectsNonFiniteCoordinatesAndInvalidDisplaySize() {
        assertFalse(ScreenCoordinateValidator.isPointWithin(Float.NaN, 10f, 360, 800))
        assertFalse(ScreenCoordinateValidator.isPointWithin(10f, Float.POSITIVE_INFINITY, 360, 800))
        assertFalse(ScreenCoordinateValidator.isPointWithin(10f, 10f, 0, 800))
    }

    @Test
    fun swipeRequiresBothEndpointsInsideDisplay() {
        assertTrue(ScreenCoordinateValidator.isSwipeWithin(10f, 20f, 300f, 700f, 360, 800))
        assertFalse(ScreenCoordinateValidator.isSwipeWithin(10f, 20f, 360f, 700f, 360, 800))
    }

    @Test
    fun acceptsTopLeftButRejectsExclusiveRightAndBottomEdges() {
        assertTrue(ScreenCoordinateValidator.isPointWithin(0f, 0f, 1, 1))
        assertFalse(ScreenCoordinateValidator.isPointWithin(1f, 0f, 1, 1))
        assertFalse(ScreenCoordinateValidator.isPointWithin(0f, 1f, 1, 1))
    }

}
