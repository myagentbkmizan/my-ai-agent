package com.myagent.assistant

/**
 * Conservative local planner. It structures a goal into reviewable steps;
 * it does not execute actions or pretend that an unverified step succeeded.
 */
internal object AutonomousTaskPlanner {
    enum class StepKind { OBSERVE, NAVIGATE, ENTER_TEXT, VERIFY, ASK_USER }
    data class Step(val kind: StepKind, val instruction: String, val requiresConfirmation: Boolean = false)
    data class Plan(val goal: String, val steps: List<Step>, val needsClarification: Boolean)

    fun create(goal: String): Plan {
        val clean = goal.trim().take(500)
        if (clean.isBlank()) {
            return Plan("", listOf(Step(StepKind.ASK_USER, "কী কাজ করতে হবে তা স্পষ্ট করে বলুন।")), true)
        }
        val lower = clean.lowercase()
        val sensitive = listOf("পেমেন্ট", "payment", "টাকা পাঠাও", "send money", "ডিপোজিট", "deposit",
            "withdraw", "উত্তোলন", "delete account", "অ্যাকাউন্ট মুছ").any(lower::contains)
        if (sensitive) {
            return Plan(clean, listOf(
                Step(StepKind.OBSERVE, "প্রথমে বর্তমান স্ক্রিন ও প্রাসঙ্গিক তথ্য পর্যবেক্ষণ করুন।"),
                Step(StepKind.ASK_USER, "আর্থিক বা স্থায়ী পরিবর্তনের আগে স্পষ্ট ব্যবহারকারী অনুমোদন প্রয়োজন।", true)
            ), false)
        }
        val steps = listOf(
            Step(StepKind.OBSERVE, "বর্তমান স্ক্রিন ও উপলব্ধ কন্ট্রোল পর্যবেক্ষণ করুন।"),
            Step(StepKind.NAVIGATE, "লক্ষ্যের সঙ্গে মেলে এমন অ্যাপ/স্ক্রিনে যান; অস্পষ্ট হলে থামুন।"),
            Step(StepKind.VERIFY, "প্রতিটি অ্যাকশনের পরে দৃশ্যমান ফলাফল যাচাই করুন।")
        )
        return Plan(clean, steps, false)
    }
}
