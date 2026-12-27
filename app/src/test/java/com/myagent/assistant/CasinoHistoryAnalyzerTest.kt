package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CasinoHistoryAnalyzerTest {
    @Test fun summarizesWinsLossesPushesAndNetResult() {
        val report = CasinoHistoryAnalyzer.analyze(listOf(
            CasinoHistoryAnalyzer.RoundRecord(100.0, 200.0),
            CasinoHistoryAnalyzer.RoundRecord(100.0, 0.0),
            CasinoHistoryAnalyzer.RoundRecord(100.0, 100.0)
        ))
        assertEquals(3, report.rounds)
        assertEquals(1, report.wins)
        assertEquals(1, report.losses)
        assertEquals(1, report.pushes)
        assertEquals(300.0, report.totalStake, 0.000001)
        assertEquals(300.0, report.totalReturned, 0.000001)
        assertEquals(0.0, report.netResult, 0.000001)
        assertEquals(100.0 / 3.0, report.winRatePercent, 0.000001)
    }

    @Test fun emptyHistoryProducesZeroedReport() {
        val report = CasinoHistoryAnalyzer.analyze(emptyList())
        assertEquals(0, report.rounds)
        assertEquals(0.0, report.winRatePercent, 0.000001)
        assertEquals(0.0, report.netReturnPercent, 0.000001)
    }

    @Test fun rejectsInvalidHistoryValues() {
        assertThrows(IllegalArgumentException::class.java) {
            CasinoHistoryAnalyzer.analyze(listOf(CasinoHistoryAnalyzer.RoundRecord(0.0, 1.0)))
        }
        assertThrows(IllegalArgumentException::class.java) {
            CasinoHistoryAnalyzer.analyze(listOf(CasinoHistoryAnalyzer.RoundRecord(10.0, Double.NaN)))
        }
    }

    @Test fun formatDisclaimsFuturePrediction() {
        val report = CasinoHistoryAnalyzer.analyze(emptyList())
        assertTrue(CasinoHistoryAnalyzer.format(report).contains("পূর্বাভাস"))
    }
}
