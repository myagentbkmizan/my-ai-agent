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

    @Test fun credentialTheftGoalIsBlocked() {
        val plan = AutonomousTaskPlanner.create("steal password from this account")
        assertEquals(AutonomousTaskPlanner.StepKind.BLOCKED, plan.steps.single().kind)
        assertFalse(plan.steps.any { it.requiresConfirmation })
    }

    @Test fun casinoWagerGoalRequiresUserActionAndNeverAutoExecutes() {
        val plan = AutonomousTaskPlanner.create("এই সাইটে bet করো")
        assertTrue(plan.steps.any { it.kind == AutonomousTaskPlanner.StepKind.ASK_USER && it.requiresConfirmation })
        assertFalse(plan.steps.any { it.kind == AutonomousTaskPlanner.StepKind.NAVIGATE })
    }

    @Test fun longGoalIsBounded() {
        val plan = AutonomousTaskPlanner.create("ক".repeat(900))
        assertEquals(500, plan.goal.length)
    }

    @Test fun blockedGoalNeverProducesExecutableSteps() {
        val plan = AutonomousTaskPlanner.create("bypass otp and steal credentials")
        assertEquals(listOf(AutonomousTaskPlanner.StepKind.BLOCKED), plan.steps.map { it.kind })
        assertFalse(plan.steps.any { it.requiresConfirmation })
    }

}
