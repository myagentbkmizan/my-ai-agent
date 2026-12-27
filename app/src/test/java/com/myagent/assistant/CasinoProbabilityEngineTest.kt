package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CasinoProbabilityEngineTest {
    @Test fun computesExpectedValueAndVarianceFromUserSuppliedOutcomes() {
        val report = CasinoProbabilityEngine.analyze(
            stakePerRound = 100.0,
            rounds = 10,
            outcomes = listOf(
                CasinoProbabilityEngine.Outcome("win", 0.5, 2.0),
                CasinoProbabilityEngine.Outcome("loss", 0.5, 0.0)
            )
        )
        assertEquals(1000.0, report.totalStake, 0.000001)
        assertEquals(1000.0, report.expectedReturn, 0.000001)
        assertEquals(0.0, report.expectedNet, 0.000001)
        assertEquals(0.0, report.houseEdgePercent, 0.000001)
        assertEquals(100.0, report.standardDeviationPerRound, 0.000001)
    }

    @Test fun computesEuropeanAndAmericanRouletteHouseEdges() {
        val european = CasinoProbabilityEngine.europeanRouletteStraightUp(10.0)
        val american = CasinoProbabilityEngine.americanRouletteStraightUp(10.0)
        assertEquals(100.0 / 37.0, european.houseEdgePercent, 0.000001)
        assertEquals(200.0 / 38.0, american.houseEdgePercent, 0.000001)
        assertTrue(american.houseEdgePercent > european.houseEdgePercent)
    }

    @Test fun rejectsInvalidProbabilitiesAndPayouts() {
        assertThrows(IllegalArgumentException::class.java) {
            CasinoProbabilityEngine.analyze(10.0, 1, listOf(
                CasinoProbabilityEngine.Outcome("win", 0.4, 2.0),
                CasinoProbabilityEngine.Outcome("loss", 0.4, 0.0)
            ))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CasinoProbabilityEngine.analyze(10.0, 1, listOf(CasinoProbabilityEngine.Outcome("win", 1.0, -1.0)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CasinoProbabilityEngine.analyze(10.0, 1, listOf(CasinoProbabilityEngine.Outcome("win", Double.NaN, 2.0)))
        }
    }

    @Test fun rejectsInvalidStakeRoundCountAndOutcomeCount() {
        val valid = listOf(CasinoProbabilityEngine.Outcome("win", 1.0, 2.0))
        listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY).forEach { stake ->
            assertThrows(IllegalArgumentException::class.java) {
                CasinoProbabilityEngine.analyze(stake, 1, valid)
            }
        }
        assertThrows(IllegalArgumentException::class.java) { CasinoProbabilityEngine.analyze(1.0, 0, valid) }
        assertThrows(IllegalArgumentException::class.java) { CasinoProbabilityEngine.analyze(1.0, 100_001, valid) }
        assertThrows(IllegalArgumentException::class.java) { CasinoProbabilityEngine.analyze(1.0, 1, emptyList()) }
    }

    @Test fun reportDisclaimsRngPrediction() {
        val report = CasinoProbabilityEngine.europeanRouletteStraightUp(1.0)
        assertTrue(CasinoProbabilityEngine.format(report).contains("পূর্বাভাস"))
    }
}
