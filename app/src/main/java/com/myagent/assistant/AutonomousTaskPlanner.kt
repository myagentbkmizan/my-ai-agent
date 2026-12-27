package com.myagent.assistant

/**
 * Conservative local planner. It structures a goal into reviewable steps;
 * it never executes actions or treats an unverified step as successful.
 */
internal object AutonomousTaskPlanner {
    enum class StepKind { OBSERVE, NAVIGATE, ENTER_TEXT, VERIFY, ASK_USER, BLOCKED }
    data class Step(val kind: StepKind, val instruction: String, val requiresConfirmation: Boolean = false)
    data class Plan(val goal: String, val steps: List<Step>, val needsClarification: Boolean)

    fun create(goal: String): Plan {
        val clean = goal.trim().take(MAX_GOAL_LENGTH)
        if (clean.isBlank()) {
            return Plan("", listOf(Step(StepKind.ASK_USER, "কী কাজ করতে হবে তা স্পষ্ট করে বলুন।")), true)
        }

        return when (AgentSafetyPolicy.classify(clean)) {
            AgentSafetyPolicy.Risk.BLOCKED -> Plan(
                clean,
                listOf(Step(StepKind.BLOCKED, "নিরাপত্তা নীতির কারণে এই অনুরোধের পরিকল্পনা বা স্বয়ংক্রিয় কার্যক্রম বন্ধ রাখা হয়েছে।")),
                false
            )
            AgentSafetyPolicy.Risk.SENSITIVE -> Plan(
                clean,
                listOf(
                    Step(StepKind.OBSERVE, "প্রথমে বর্তমান স্ক্রিন ও প্রাসঙ্গিক তথ্য পর্যবেক্ষণ করুন; কোনো পরিবর্তন করবেন না।"),
                    Step(StepKind.ASK_USER, "সংবেদনশীল, আর্থিক বা স্থায়ী পরিবর্তনের আগে স্পষ্ট ব্যবহারকারী অনুমোদন প্রয়োজন।", true)
                ),
                false
            )
            AgentSafetyPolicy.Risk.LOW -> Plan(
                clean,
                listOf(
                    Step(StepKind.OBSERVE, "বর্তমান স্ক্রিন ও উপলব্ধ কন্ট্রোল পর্যবেক্ষণ করুন।"),
                    Step(StepKind.NAVIGATE, "লক্ষ্যের সঙ্গে মেলে এমন অ্যাপ/স্ক্রিনে যান; অস্পষ্ট হলে থামুন ও প্রশ্ন করুন।"),
                    Step(StepKind.VERIFY, "প্রতিটি অ্যাকশনের পরে দৃশ্যমান ফলাফল যাচাই করুন; যাচাই ছাড়া সফল বলবেন না।")
                ),
                false
            )
        }
    }

    private const val MAX_GOAL_LENGTH = 500
}
