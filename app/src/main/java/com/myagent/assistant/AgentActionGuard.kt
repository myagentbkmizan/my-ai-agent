package com.myagent.assistant

/** Applies the central safety classifier to context around coordinate and text-entry actions. */
internal object AgentActionGuard {
    fun mayPerformWithoutConfirmation(screenAndInputContext: String): Boolean =
        AgentSafetyPolicy.classify(screenAndInputContext) == AgentSafetyPolicy.Risk.LOW
}
