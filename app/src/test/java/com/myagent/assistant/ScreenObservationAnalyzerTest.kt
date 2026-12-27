package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenObservationAnalyzerTest {
    @Test
    fun detectsMovedElementAsChangedRatherThanAddedAndRemoved() {
        val before = ScreenSnapshot("app", listOf(
            ScreenElement("button|Button|0.1", "Continue", "Button", "0,0,100,50", true, false, false)
        ), 100)
        val after = ScreenSnapshot("app", listOf(
            ScreenElement("button|Button|0.1", "Continue", "Button", "0,80,100,130", true, false, false)
        ), 200)

        val diff = ScreenObservationAnalyzer.compare(before, after)
        assertTrue(diff.hasChanged)
        assertEquals(1, diff.changed.size)
        assertTrue(diff.added.isEmpty())
        assertTrue(diff.removed.isEmpty())
    }

    @Test
    fun detectsPackageChangeAndVisibleErrors() {
        val before = ScreenSnapshot("app.one", emptyList(), 100)
        val after = ScreenSnapshot("app.two", listOf(
            ScreenElement("text|TextView|0.0", "Permission denied", "TextView", "0,0,10,10", false, false, false)
        ), 200)
        val diff = ScreenObservationAnalyzer.compare(before, after)
        assertTrue(diff.packageChanged)
        assertEquals(listOf("Permission denied"), diff.errorMessages)
    }

    @Test
    fun doesNotTreatPasswordLabelsAsReadableOrErrorText() {
        val snapshot = ScreenSnapshot("app", listOf(
            ScreenElement("password|EditText|0.0", "authentication failed", "EditText", "0,0,10,10", false, true, false, true)
        ), 100)
        assertFalse(snapshot.readableText.contains("authentication"))
        assertTrue(ScreenObservationAnalyzer.compare(
            ScreenSnapshot("app", emptyList(), 1), snapshot
        ).errorMessages.isEmpty())
    }

    @Test
    fun verifiesExpectedVisibleTextCaseInsensitively() {
        val snapshot = ScreenSnapshot("app", listOf(
            ScreenElement("label|TextView|0", "Saved successfully", "TextView", "0,0,10,10", false, false, false)
        ), 100)
        assertTrue(ScreenObservationAnalyzer.verifyExpectedText(snapshot, "saved"))
        assertFalse(ScreenObservationAnalyzer.verifyExpectedText(snapshot, "failed"))
    }

    @Test
    fun boundsReadableTextAndDeduplicatesRepeatedLabels() {
        val snapshot = ScreenSnapshot("app", listOf(
            ScreenElement("a", "Repeat", "TextView", "0,0,1,1", false, false, false),
            ScreenElement("b", "Repeat", "TextView", "0,1,1,2", false, false, false),
            ScreenElement("c", "Tail", "TextView", "0,2,1,3", false, false, false)
        ), 300)
        assertEquals("Repeat\nTail", snapshot.readableText)
        val oversized = ScreenSnapshot("app", listOf(
            ScreenElement("long", "x".repeat(9000), "TextView", "", false, false, false)
        ), 301)
        assertEquals(8000, oversized.readableText.length)
    }
}
