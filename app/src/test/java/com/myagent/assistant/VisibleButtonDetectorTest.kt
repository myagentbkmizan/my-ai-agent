package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisibleButtonDetectorTest {
    private fun candidate(
        id: String,
        label: String,
        role: String = "Button",
        visible: Boolean = true,
        enabled: Boolean = true,
        clickable: Boolean = true,
        password: Boolean = false,
        top: Int = 0,
        left: Int = 0,
        resourceId: String = ""
    ) = VisibleButtonDetector.Candidate(
        id, label, role, resourceId, "0,0,100,48", top, left,
        visible, enabled, clickable, password
    )

    @Test fun detectsNativeButtonsAndToggleControls() {
        val found = VisibleButtonDetector.detect(listOf(
            candidate("a", "Continue", role = "AppCompatButton"),
            candidate("b", "Accept", role = "MaterialButton", top = 50),
            candidate("c", "Remember me", role = "CheckBox", top = 100),
            candidate("d", "Text only", role = "TextView", clickable = false, top = 150)
        ))
        assertEquals(listOf("Continue", "Accept", "Remember me"), found.map { it.label })
    }

    @Test fun excludesInvisiblePasswordAndOrdinaryClickableText() {
        val found = VisibleButtonDetector.detect(listOf(
            candidate("hidden", "Hidden", visible = false),
            candidate("secret", "Password", password = true),
            candidate("text", "Open details", role = "TextView", resourceId = "id/open_details")
        ))
        assertTrue(found.isEmpty())
    }

    @Test fun retainsDisabledStateAndProvidesFallbackForIconButtons() {
        val found = VisibleButtonDetector.detect(listOf(
            candidate("icon", "", role = "ImageButton", enabled = false, resourceId = "app:id/close_button")
        ))
        assertEquals(1, found.size)
        assertEquals("close_button", found.single().label)
        assertFalse(found.single().enabled)
    }

    @Test fun sortsAndDeduplicatesAndHonorsLimit() {
        val items = listOf(
            candidate("b", "Second", top = 20),
            candidate("a", "First", top = 10),
            candidate("a", "First", top = 10),
            candidate("c", "Third", top = 30)
        )
        assertEquals(listOf("First", "Second"), VisibleButtonDetector.detect(items, 2).map { it.label })
    }

    @Test fun clampsRequestedCount() {
        assertTrue(VisibleButtonDetector.detect(listOf(candidate("a", "One")), 0).isEmpty())
    }
}
