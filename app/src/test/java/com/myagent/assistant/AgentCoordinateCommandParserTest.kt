package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AgentCoordinateCommandParserTest {
    @Test
    fun parsesBanglaAndEnglishTapCommands() {
        assertEquals(
            AgentCoordinateCommandParser.TapCoordinates(120f, 450.5f),
            AgentCoordinateCommandParser.parseTap("ট্যাপ: 120,450.5")
        )
        assertEquals(
            AgentCoordinateCommandParser.TapCoordinates(10f, 20f),
            AgentCoordinateCommandParser.parseTap("tap 10 20")
        )
    }

    @Test
    fun parsesSwipeCoordinates() {
        assertEquals(
            AgentCoordinateCommandParser.SwipeCoordinates(10f, 20f, 300f, 700f),
            AgentCoordinateCommandParser.parseSwipe("সোয়াইপ: 10,20,300,700")
        )
        assertEquals(
            AgentCoordinateCommandParser.SwipeCoordinates(1f, 2f, 3f, 4f),
            AgentCoordinateCommandParser.parseSwipe("swipe 1 2 3 4")
        )
    }

    @Test
    fun rejectsMalformedAndNonFiniteCommands() {
        assertNull(AgentCoordinateCommandParser.parseTap("tap 10"))
        assertNull(AgentCoordinateCommandParser.parseTap("tap NaN,2"))
        assertNull(AgentCoordinateCommandParser.parseSwipe("swipe 1,2,3"))
        assertNull(AgentCoordinateCommandParser.parseSwipe("swipe 1,2,Infinity,4"))
    }

    @Test
    fun parsesNegativeAndDecimalCoordinatesWithoutAuthorizingThem() {
        assertEquals(
            AgentCoordinateCommandParser.TapCoordinates(-1f, 2.25f),
            AgentCoordinateCommandParser.parseTap("tap -1,2.25")
        )
    }

}
