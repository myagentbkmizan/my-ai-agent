package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenVisionDecisionParserTest {
    @Test fun acceptsHighConfidenceVisibleTextClickSuggestion() {
        val decision = ScreenVisionDecisionParser.parse(
            "ACTION: CLICK_TEXT\nTARGET: Settings\nCONFIDENCE: 0.94\nREASON: The Settings button is visible."
        )
        assertEquals(ScreenVisionDecisionParser.Action.CLICK_TEXT, decision?.action)
        assertEquals("Settings", decision?.target)
        assertEquals(0.94, decision?.confidence ?: 0.0, 0.0001)
    }

    @Test fun acceptsSafeScrollSuggestions() {
        assertEquals(
            ScreenVisionDecisionParser.Action.SCROLL_DOWN,
            ScreenVisionDecisionParser.parse("ACTION: SCROLL_DOWN\nTARGET:\nCONFIDENCE: 0.90")?.action
        )
        assertEquals(
            ScreenVisionDecisionParser.Action.SCROLL_UP,
            ScreenVisionDecisionParser.parse("ACTION: SCROLL_UP\nCONFIDENCE: 0.90")?.action
        )
    }

    @Test fun rejectsLowConfidenceAndMalformedSuggestions() {
        assertNull(ScreenVisionDecisionParser.parse("ACTION: CLICK_TEXT\nTARGET: Settings\nCONFIDENCE: 0.4"))
        assertNull(ScreenVisionDecisionParser.parse("ACTION: CLICK_TEXT\nTARGET: Settings"))
        assertNull(ScreenVisionDecisionParser.parse("ACTION: CLICK_TEXT\nTARGET: \nCONFIDENCE: 0.99"))
    }

    @Test fun rejectsActionsOutsideAllowlist() {
        assertNull(ScreenVisionDecisionParser.parse("ACTION: TYPE_TEXT\nTARGET: password\nCONFIDENCE: 0.99"))
        assertNull(ScreenVisionDecisionParser.parse("ACTION: PAYMENT\nTARGET: confirm\nCONFIDENCE: 1.0"))
    }

    @Test fun rejectsInvalidConfidenceAndOversizedTarget() {
        assertNull(ScreenVisionDecisionParser.parse("ACTION: SCROLL_DOWN\nCONFIDENCE: 1.5"))
        assertNull(ScreenVisionDecisionParser.parse("ACTION: CLICK_TEXT\nTARGET: " + "x".repeat(241) + "\nCONFIDENCE: 0.99"))
    }

    @Test fun noneSuggestionNeverNeedsATarget() {
        assertEquals(
            ScreenVisionDecisionParser.Action.NONE,
            ScreenVisionDecisionParser.parse("ACTION: NONE\nTARGET:\nCONFIDENCE: 0.99")?.action
        )
    }
}
