package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentActionGuardTest {
    @Test
    fun allowsOrdinaryNavigationContext() {
        assertTrue(AgentActionGuard.mayPerformWithoutConfirmation("Settings home screen open menu"))
    }

    @Test
    fun blocksSensitiveScreenAndInputContext() {
        assertFalse(AgentActionGuard.mayPerformWithoutConfirmation("Bank transfer send money"))
        assertFalse(AgentActionGuard.mayPerformWithoutConfirmation("স্ক্রিনে পেমেন্ট নিশ্চিত করুন"))
    }

    @Test
    fun blocksCasinoWagerContext() {
        assertFalse(AgentActionGuard.mayPerformWithoutConfirmation("Place bet and spin"))
    }

    @Test
    fun blocksBlankAndCredentialAbuseContexts() {
        assertFalse(AgentActionGuard.mayPerformWithoutConfirmation(" "))
        assertFalse(AgentActionGuard.mayPerformWithoutConfirmation("steal password"))
    }

}
