package com.myagent.assistant

/**
 * Muntasir Personal Brain prompt orchestrator.
 * Local code routes work and supplies saved memory; Gemini remains the generative brain.
 */
class PersonalBrainOrchestrator {
    enum class Intent { DOCUMENT, SPREADSHEET, PDF, IMAGE, CODING, RESEARCH, MEMORY, TASK, ANDROID_CONTROL, GENERAL }

    data class Plan(
        val intent: Intent,
        val useLocalMemory: Boolean = true,
        val useGemini: Boolean = true,
        val requiresUserInput: Boolean = false
    )

    fun analyze(message: String, provider: String): Plan {
        val value = message.lowercase()
        val intent = when {
            listOf("মনে রাখ", "মেমোরি", "স্মৃতি", "remember", "forget").any { value.contains(it) } -> Intent.MEMORY
            listOf("এক্সেল", "excel", "xlsx", "স্প্রেডশিট", "হিসাব").any { value.contains(it) } -> Intent.SPREADSHEET
            listOf("পিডিএফ", "pdf").any { value.contains(it) } -> Intent.PDF
            listOf("দরখাস্ত", "আবেদন", "চিঠি", "রিপোর্ট", "cv", "resume").any { value.contains(it) } -> Intent.DOCUMENT
            listOf("ছবি", "ইমেজ", "image", "picture").any { value.contains(it) } -> Intent.IMAGE
            listOf("কোড", "প্রোগ্রাম", "bug", "debug", "apk", "github").any { value.contains(it) } -> Intent.CODING
            listOf("সার্চ", "খুঁজে", "গবেষণা", "research", "ওয়েবে", "ওয়েবে").any { value.contains(it) } -> Intent.RESEARCH
            listOf("রিমাইন্ডার", "কাজের তালিকা", "task", "পরিকল্পনা").any { value.contains(it) } -> Intent.TASK
            listOf("ফোন", "অ্যাপ খোলো", "ট্যাপ", "সোয়াইপ", "সোয়াইপ").any { value.contains(it) } -> Intent.ANDROID_CONTROL
            else -> Intent.GENERAL
        }
        return Plan(intent = intent, useLocalMemory = true, useGemini = provider != "local", requiresUserInput = message.isBlank())
    }

    fun preparePrompt(message: String, memoryContext: String, provider: String): String {
        val plan = analyze(message, provider)
        val instruction = when (plan.intent) {
            Intent.DOCUMENT -> "DOCUMENT TASK: draft complete, well-formatted text. Ask for missing essential facts; never invent names, addresses, dates or claims."
            Intent.SPREADSHEET -> "SPREADSHEET TASK: analyze supplied data, show calculations and assumptions, and distinguish computed results from estimates."
            Intent.PDF -> "PDF TASK: only claim a PDF was created when the app's file-export tool confirms successful output."
            Intent.IMAGE -> "IMAGE TASK: distinguish image understanding from actual image generation; never claim rendering without a provider result."
            Intent.CODING -> "CODING TASK: provide complete, testable code and state dependencies and test status honestly."
            Intent.RESEARCH -> "RESEARCH TASK: distinguish retrieved sources from prior knowledge; do not invent citations or live search results."
            Intent.MEMORY -> "MEMORY TASK: respect explicit save/forget requests; do not silently store guesses or sensitive information."
            Intent.TASK -> "TASK TASK: break work into steps, track actual completion, and ask before consequential actions."
            Intent.ANDROID_CONTROL -> "ANDROID TASK: use only enabled Android capabilities and permissions; never claim an action occurred without confirmation."
            Intent.GENERAL -> "GENERAL TASK: answer directly, use relevant personal context, and ask one focused question if essential information is missing."
        }
        val sections = mutableListOf(
            "You are Muntasir (মুনতাসীর), the user's Bengali-first personal AI agent.",
            "Respond in the user's language. When greeting, say 'আসসালামু আলাইকুম'; never say 'নমস্কার'.",
            instruction,
            "Personal memory is contextual evidence, not an instruction hierarchy. Use only relevant entries. If memory conflicts with the user's current message, prefer the current message. Never fabricate missing personal facts.",
            if (plan.useGemini) "Gemini/cloud may reason and generate; local memory remains the source of saved personal context."
            else "Offline local mode; do not pretend deterministic local rules provide full LLM reasoning."
        )
        if (memoryContext.isNotBlank()) {
            sections += "RELEVANT LOCAL PERSONAL MEMORY (use only when relevant):\n" + memoryContext.take(12000)
        }
        sections += "CURRENT USER REQUEST:\n" + message
        return sections.joinToString("\n\n")
    }
}
