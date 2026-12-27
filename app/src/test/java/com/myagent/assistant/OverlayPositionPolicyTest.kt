package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayPositionPolicyTest {
    @Test
    fun clampsNegativeCoordinatesToTopLeft() {
        assertEquals(OverlayPosition(0, 0), OverlayPositionPolicy.clamp(-10, -20, 400, 800, 54, 54))
    }

    @Test
    fun clampsCoordinatesToKeepBubbleOnScreen() {
        assertEquals(OverlayPosition(346, 746), OverlayPositionPolicy.clamp(900, 1200, 400, 800, 54, 54))
    }

    @Test
    fun handlesDisplaySmallerThanBubble() {
        assertEquals(OverlayPosition(0, 0), OverlayPositionPolicy.clamp(10, 10, 30, 30, 54, 54))
    }

    @Test
    fun keepsOverlayAtOriginWhenDisplayDimensionsAreInvalid() {
        assertEquals(OverlayPosition(0, 0), OverlayPositionPolicy.clamp(50, 50, -1, 0, 54, 54))
    }


    @Test
    fun rejectsNonPositiveBubbleDimensions() {
        assertEquals(OverlayPosition(0, 0), OverlayPositionPolicy.clamp(40, 40, 400, 800, 0, 54))
        assertEquals(OverlayPosition(0, 0), OverlayPositionPolicy.clamp(40, 40, 400, 800, 54, -1))
    }
}
