package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlayPanelPolicyTest {
    @Test fun usesPreferredWidthWhenDisplayHasRoom() {
        assertEquals(300, OverlayPanelPolicy.width(400, 300, 12))
    }

    @Test fun shrinksPanelToFitNarrowDisplays() {
        assertEquals(276, OverlayPanelPolicy.width(300, 320, 12))
        assertEquals(1, OverlayPanelPolicy.width(10, 320, 12))
    }

    @Test fun handlesInvalidDimensions() {
        assertEquals(0, OverlayPanelPolicy.width(0, 300, 12))
        assertEquals(0, OverlayPanelPolicy.width(300, 0, 12))
    }
}
