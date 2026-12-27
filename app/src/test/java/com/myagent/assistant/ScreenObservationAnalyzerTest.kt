package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenObservationAnalyzerTest {
    private fun element(id: String, label: String) = ScreenElement(
        id, label, "TextView", "0,0,100,40", false, false, false
    )

    @Test
    fun detectsAddedRemovedAndChangedUiElements() {
        val before = ScreenSnapshot("app.one", listOf(element("title", "Home"), element("old", "Old")), 1)
        val after = ScreenSnapshot("app.one", listOf(element("title", "Dashboard"), element("new", "Continue")), 2)
        val diff = ScreenObservationAnalyzer.compare(before, after)
        assertEquals(listOf("new"), diff.added.map { it.id })
        assertEquals(listOf("old"), diff.removed.map { it.id })
        assertEquals("Home", diff.changed.single().first.label)
        assertEquals("Dashboard", diff.changed.single().second.label)
        assertTrue(diff.hasChanged)
    }

    @Test
    fun detectsPackageChangeAndVisibleErrorMessages() {
        val before = ScreenSnapshot("app.one", emptyList(), 1)
        val after = ScreenSnapshot("app.two", listOf(element("error", "কাজটি ব্যর্থ হয়েছে")), 2)
        val diff = ScreenObservationAnalyzer.compare(before, after)
        assertTrue(diff.packageChanged)
        assertTrue(diff.errorMessages.isNotEmpty())
    }

    @Test
    fun verifiesExpectedTextAndNeverExposesPasswordLabels() {
        val snapshot = ScreenSnapshot("app", listOf(element("ok", "Saved"), ScreenElement(
            "password", "secret-value", "EditText", "0,0,1,1", false, true, false, true
        )), 1)
        assertTrue(ScreenObservationAnalyzer.verifyExpectedText(snapshot, "saved"))
        assertFalse(ScreenObservationAnalyzer.verifyExpectedText(snapshot, "secret-value"))
        assertFalse(snapshot.readableText.contains("secret-value"))
    }
}
