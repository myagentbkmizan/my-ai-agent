package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenVisionDecisionGuardTest {
    private fun snapshot(
        packageName: String = "app",
        buttons: List<VisibleButton> = emptyList(),
        elements: List<ScreenElement> = emptyList()
    ) = ScreenSnapshot(packageName, elements, 1L, buttons)

    private fun decision(action: ScreenVisionDecisionParser.Action, target: String = "Settings") =
        ScreenVisionDecisionParser.Decision(action, target, 0.95, "visible")

    private fun button(id: String = "button|0", bounds: String = "0,0,100,50") =
        VisibleButton(id, "Settings", "Button", bounds, true, true)

    @Test fun permitsOnlySameUniqueButtonOnSameAppAndBounds() {
        val original = snapshot(buttons = listOf(button()))
        assertTrue(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.CLICK_TEXT), original, original))
        assertFalse(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.CLICK_TEXT), original, snapshot(buttons = listOf(button(bounds = "0,50,100,100")))))
        assertFalse(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.CLICK_TEXT), original, snapshot(buttons = listOf(button(), button("button|1")))))
    }

    @Test fun rejectsAppChangesAndMissingControls() {
        val original = snapshot(buttons = listOf(button()))
        assertFalse(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.CLICK_TEXT), original, snapshot("other.app", listOf(button()))))
        assertFalse(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.CLICK_TEXT), original, snapshot()))
    }

    @Test fun permitsScrollOnlyWhenSameScrollableElementRemains() {
        val element = ScreenElement("list|0", "Items", "RecyclerView", "0,0,300,700", false, false, true)
        val original = snapshot(elements = listOf(element))
        assertTrue(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.SCROLL_DOWN), original, original))
        assertFalse(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.SCROLL_DOWN), original, snapshot(elements = emptyList())))
    }

    @Test fun rejectsBlankPackageAndNoneAction() {
        val original = snapshot(packageName = "", buttons = listOf(button()))
        assertFalse(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.CLICK_TEXT), original, original))
        val valid = snapshot(buttons = listOf(button()))
        assertFalse(ScreenVisionDecisionGuard.isCurrent(decision(ScreenVisionDecisionParser.Action.NONE), valid, valid))
    }
}
