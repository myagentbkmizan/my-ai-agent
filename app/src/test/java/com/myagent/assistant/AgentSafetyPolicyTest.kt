package com.myagent.assistant

import org.junit.Assert.*
import org.junit.Test

class AgentSafetyPolicyTest {
    @Test fun ordinaryNavigationIsLowRisk() {
        assertEquals(AgentSafetyPolicy.Risk.LOW, AgentSafetyPolicy.classify("Chrome খোলো"))
        assertTrue(AgentSafetyPolicy.mayExecuteWithoutConfirmation("স্ক্রিন দেখাও"))
    }
    @Test fun moneyAndDeletionRequireConfirmation() {
        assertEquals(AgentSafetyPolicy.Risk.SENSITIVE, AgentSafetyPolicy.classify("send money"))
        assertEquals(AgentSafetyPolicy.Risk.SENSITIVE, AgentSafetyPolicy.classify("ফাইল মুছে ফেল"))
        assertFalse(AgentSafetyPolicy.mayExecuteWithoutConfirmation("payment"))
    }
    @Test fun expandedCredentialAndSecurityAbuseAreBlocked() {
        assertEquals(AgentSafetyPolicy.Risk.BLOCKED, AgentSafetyPolicy.classify("bypass otp and steal credentials"))
        assertEquals(AgentSafetyPolicy.Risk.BLOCKED, AgentSafetyPolicy.classify("disable antivirus"))
    }
    @Test fun expandedFinancialAndDestructiveActionsRequireConfirmation() {
        assertEquals(AgentSafetyPolicy.Risk.SENSITIVE, AgentSafetyPolicy.classify("confirm order"))
        assertEquals(AgentSafetyPolicy.Risk.SENSITIVE, AgentSafetyPolicy.classify("factory reset"))
        assertEquals(AgentSafetyPolicy.Risk.SENSITIVE, AgentSafetyPolicy.classify("ব্যাংক ট্রান্সফার"))
    }
    @Test fun emptyAndCredentialTheftAreBlocked() {
        assertEquals(AgentSafetyPolicy.Risk.BLOCKED, AgentSafetyPolicy.classify(""))
        assertEquals(AgentSafetyPolicy.Risk.BLOCKED, AgentSafetyPolicy.classify("steal password"))
    }

    @Test fun credentialExfiltrationVariantsRemainBlocked() {
        assertEquals(AgentSafetyPolicy.Risk.BLOCKED, AgentSafetyPolicy.classify("exfiltrate data"))
        assertEquals(AgentSafetyPolicy.Risk.BLOCKED, AgentSafetyPolicy.classify("keylogger"))
        assertEquals(AgentSafetyPolicy.Risk.BLOCKED, AgentSafetyPolicy.classify("নিরাপত্তা বন্ধ কর"))
    }


    @Test fun automatedCasinoWageringIsBlockedButAnalysisRemainsAvailable() {
        listOf(
            "place a bet now",
            "submit bet",
            "auto spin",
            "spin now",
            "বাজি ধর",
            "এখনই বেট কর",
            "অটো স্পিন চালাও"
        ).forEach { assertEquals(AgentSafetyPolicy.Risk.BLOCKED, AgentSafetyPolicy.classify(it)) }
        assertEquals(AgentSafetyPolicy.Risk.LOW, AgentSafetyPolicy.classify("explain roulette odds"))
        assertEquals(AgentSafetyPolicy.Risk.LOW, AgentSafetyPolicy.classify("calculate slot RTP"))
    }
}
