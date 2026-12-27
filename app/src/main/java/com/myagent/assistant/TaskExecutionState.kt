package com.myagent.assistant

/** Tracks explicit task execution; a later step cannot start before verification. */
internal class TaskExecutionState(private val plan: AutonomousTaskPlanner.Plan) {
    enum class Status { PENDING, RUNNING, VERIFIED, FAILED, BLOCKED, CANCELLED }
    data class StepState(
        val index: Int,
        val step: AutonomousTaskPlanner.Step,
        val status: Status,
        val detail: String = ""
    )

    private val states = plan.steps.mapIndexed { index, step ->
        StepState(index, step, if (step.kind == AutonomousTaskPlanner.StepKind.BLOCKED) Status.BLOCKED else Status.PENDING)
    }.toMutableList()

    @Synchronized
    fun snapshot(): List<StepState> = states.toList()

    @Synchronized
    fun startNext(userConfirmed: Boolean = false): StepState? {
        if (states.any { it.status == Status.RUNNING || it.status == Status.FAILED || it.status == Status.BLOCKED || it.status == Status.CANCELLED }) return null
        val next = states.firstOrNull { it.status == Status.PENDING } ?: return null
        if (next.step.requiresConfirmation && !userConfirmed) return null
        if (states.take(next.index).any { it.status != Status.VERIFIED }) return null
        val running = next.copy(status = Status.RUNNING)
        states[next.index] = running
        return running
    }

    @Synchronized
    fun markVerified(index: Int, evidence: String): Boolean {
        val current = states.getOrNull(index) ?: return false
        if (current.status != Status.RUNNING || evidence.isBlank()) return false
        states[index] = current.copy(status = Status.VERIFIED, detail = evidence.trim().take(240))
        return true
    }

    @Synchronized
    fun markFailed(index: Int, reason: String): Boolean {
        val current = states.getOrNull(index) ?: return false
        if (current.status != Status.RUNNING) return false
        states[index] = current.copy(status = Status.FAILED, detail = reason.trim().take(240))
        for (i in states.indices) {
            if (states[i].status == Status.PENDING) states[i] = states[i].copy(status = Status.CANCELLED)
        }
        return true
    }

    fun isComplete(): Boolean = synchronized(this) {
        states.isNotEmpty() && states.all { it.status == Status.VERIFIED }
    }
}
