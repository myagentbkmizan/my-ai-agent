package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CasinoBankrollPolicyTest {
    @Test fun evaluatesExposureAgainstUserConfiguredLimit() {
        val within = CasinoBankrollPolicy.assess(10_000.0, 50.0, 5, 5.0)
        assertEquals(250.0, within.totalExposure, 0.000001)
        assertEquals(2.5, within.exposurePercent, 0.000001)
        assertTrue(within.withinLimit)
        assertEquals(100.0, within.maximumStakePerRoundAtLimit, 0.000001)

        val over = CasinoBankrollPolicy.assess(10_000.0, 150.0, 5, 5.0)
        assertEquals(7.5, over.exposurePercent, 0.000001)
        assertFalse(over.withinLimit)
    }

    @Test fun rejectsInvalidBankrollStakeAndLimit() {
        assertThrows(IllegalArgumentException::class.java) {
            CasinoBankrollPolicy.assess(0.0, 1.0, 1, 5.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CasinoBankrollPolicy.assess(100.0, Double.NaN, 1, 5.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CasinoBankrollPolicy.assess(100.0, 1.0, 0, 5.0)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CasinoBankrollPolicy.assess(100.0, 1.0, 1, 101.0)
        }
    }
}
