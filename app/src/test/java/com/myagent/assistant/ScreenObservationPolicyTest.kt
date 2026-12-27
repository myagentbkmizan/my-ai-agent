package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenObservationPolicyTest {
    @Test fun clampsRequestedTextAndElementCounts() {
        assertEquals(0, ScreenObservationPolicy.textLimit(-1))
        assertEquals(ScreenObservationPolicy.MAX_TEXT_CHARS, ScreenObservationPolicy.textLimit(Int.MAX_VALUE))
        assertEquals(0, ScreenObservationPolicy.snapshotLimit(-1))
        assertEquals(ScreenObservationPolicy.MAX_SNAPSHOT_ITEMS, ScreenObservationPolicy.snapshotLimit(Int.MAX_VALUE))
        assertEquals(ScreenObservationPolicy.MAX_VISIBLE_CONTROLS, ScreenObservationPolicy.controlLimit(Int.MAX_VALUE))
    }

    @Test fun boundsAccessibilityTargetLabels() {
        assertFalse(ScreenObservationPolicy.acceptsTargetLength(0))
        assertTrue(ScreenObservationPolicy.acceptsTargetLength(1))
        assertTrue(ScreenObservationPolicy.acceptsTargetLength(ScreenObservationPolicy.MAX_TARGET_LABEL_CHARS))
        assertFalse(ScreenObservationPolicy.acceptsTargetLength(ScreenObservationPolicy.MAX_TARGET_LABEL_CHARS + 1))
    }
}
