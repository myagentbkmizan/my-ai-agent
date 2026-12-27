package com.myagent.assistant

import org.junit.Assert.*
import org.junit.Test

class AutonomousTaskPlannerTest {
    @Test fun blankGoalRequestsClarification() {
        val plan = AutonomousTaskPlanner.create("  ")
        assertTrue(plan.needsClarification)
        assertEquals(AutonomousTaskPlanner.StepKind.ASK_USER, plan.steps.first().kind)
    }

    @Test fun ordinaryGoalIncludesObservationAndVerification() {
        val plan = AutonomousTaskPlanner.create("Chrome খুলে একটি ওয়েবসাইট দেখাও")
        assertFalse(plan.needsClarification)
        assertEquals(AutonomousTaskPlanner.StepKind.OBSERVE, plan.steps.first().kind)
        assertTrue(plan.steps.any { it.kind == AutonomousTaskPlanner.StepKind.VERIFY })
    }

    @Test fun financialGoalRequiresExplicitConfirmation() {
        val plan = AutonomousTaskPlanner.create("এই অ্যাকাউন্টে payment করো")
        assertTrue(plan.steps.any { it.kind == AutonomousTaskPlanner.StepKind.ASK_USER && it.requiresConfirmation })
    }
}
