package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonalBrainOrchestratorTest {
    private val orchestrator = PersonalBrainOrchestrator()

    @Test
    fun routesCommonWorkToTheExpectedIntent() {
        assertEquals(PersonalBrainOrchestrator.Intent.PDF, orchestrator.analyze("একটি PDF তৈরি করো", "gemini").intent)
        assertEquals(PersonalBrainOrchestrator.Intent.SPREADSHEET, orchestrator.analyze("Excel হিসাব দেখাও", "gemini").intent)
        assertEquals(PersonalBrainOrchestrator.Intent.MEMORY, orchestrator.analyze("এটা মনে রাখো", "gemini").intent)
        assertEquals(PersonalBrainOrchestrator.Intent.ANDROID_CONTROL, orchestrator.analyze("ফোনে ট্যাপ করো", "gemini").intent)
    }

    @Test
    fun localProviderDisablesCloudReasoningButKeepsLocalMemory() {
        val plan = orchestrator.analyze("সাধারণ প্রশ্ন", "local")
        assertFalse(plan.useGemini)
        assertTrue(plan.useLocalMemory)
    }

    @Test
    fun blankMessageRequestsUserInput() {
        assertTrue(orchestrator.analyze("  ", "gemini").requiresUserInput)
    }

    @Test
    fun preparedPromptIncludesCurrentRequestAndRelevantMemoryOnlyWhenProvided() {
        val prompt = orchestrator.preparePrompt("আমার কাজটি বুঝিয়ে দাও", "প্রাসঙ্গিক স্মৃতি", "local")
        assertTrue(prompt.contains("আমার কাজটি বুঝিয়ে দাও"))
        assertTrue(prompt.contains("প্রাসঙ্গিক স্মৃতি"))
        assertTrue(prompt.contains("Offline local mode"))
    }
}
