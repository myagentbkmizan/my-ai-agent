package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskExecutionStateTest {
    @Test
    fun requiresVerificationBeforeStartingNextStep() {
        val state = TaskExecutionState(AutonomousTaskPlanner.create("Open settings"))
        val first = state.startNext()
        assertNotNull(first)
        assertNull(state.startNext())
        assertTrue(state.markVerified(first!!.index, "Settings screen observed"))
        assertNotNull(state.startNext())
    }

    @Test
    fun requiresExplicitConfirmationForSensitiveStep() {
        val state = TaskExecutionState(AutonomousTaskPlanner.create("send money"))
        val observe = state.startNext()
        assertNotNull(observe)
        assertTrue(state.markVerified(observe!!.index, "No changes made"))
        assertNull(state.startNext())
        val confirmed = state.startNext(userConfirmed = true)
        assertNotNull(confirmed)
    }

    @Test
    fun failureCancelsRemainingStepsAndCannotBeReportedComplete() {
        val state = TaskExecutionState(AutonomousTaskPlanner.create("Open settings"))
        val first = state.startNext()!!
        assertTrue(state.markFailed(first.index, "Screen unavailable"))
        assertEquals(TaskExecutionState.Status.FAILED, state.snapshot()[first.index].status)
        assertTrue(state.snapshot().any { it.status == TaskExecutionState.Status.CANCELLED })
        assertFalse(state.isComplete())
        assertNull(state.startNext())
    }

    @Test
    fun requiresEvidenceToMarkStepVerified() {
        val state = TaskExecutionState(AutonomousTaskPlanner.create("Open settings"))
        val first = state.startNext()!!
        assertFalse(state.markVerified(first.index, " "))
    }

    @Test
    fun rejectsVerificationForUnknownOrNonRunningStep() {
        val state = TaskExecutionState(AutonomousTaskPlanner.create("Open settings"))
        assertFalse(state.markVerified(-1, "evidence"))
        assertFalse(state.markVerified(0, "evidence"))
        assertFalse(state.markFailed(0, "failure"))
    }

}
