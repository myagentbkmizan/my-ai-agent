package com.myagent.assistant

/**
 * Counts user-authorized UI actions within one task.
 *
 * The budget is deliberately small and reset only when a new task is explicitly
 * started. Synchronization keeps concurrent command submissions from exceeding
 * the configured limit.
 */
internal class TaskActionBudget(private val limit: Int = DEFAULT_LIMIT) {
    init {
        require(limit > 0) { "Action limit must be positive." }
    }

    private var used = 0

    @Synchronized
    fun reset() {
        used = 0
    }

    @Synchronized
    fun tryConsume(): Boolean {
        if (used >= limit) return false
        used += 1
        return true
    }

    @Synchronized
    fun remaining(): Int = (limit - used).coerceAtLeast(0)

    companion object {
        const val DEFAULT_LIMIT = 20
    }
}
