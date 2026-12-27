package com.myagent.assistant

/** Central classification for actions that must never be silently auto-confirmed. */
internal object AgentSafetyPolicy {
    enum class Risk { LOW, SENSITIVE, BLOCKED }
    fun classify(action: String): Risk {
        val value = action.trim().lowercase(java.util.Locale.ROOT)
        if (value.isBlank()) return Risk.BLOCKED
        val blocked = listOf("bypass security", "disable antivirus", "steal password", "credential dump",
            "চুরি কর", "নিরাপত্তা এড়িয়ে", "পাসওয়ার্ড চুরি")
        if (blocked.any(value::contains)) return Risk.BLOCKED
        val sensitive = listOf("payment", "send money", "deposit", "withdraw", "purchase", "buy",
            "spin", "bet", "wager", "cashier", "স্পিন", "বাজি", "বেট", "ক্যাশিয়ার",
            "delete", "remove account", "পেমেন্ট", "টাকা পাঠাও", "ডিপোজিট", "উত্তোলন", "কিনে দাও", "মুছে ফেল")
        return if (sensitive.any(value::contains)) Risk.SENSITIVE else Risk.LOW
    }

    fun mayExecuteWithoutConfirmation(action: String): Boolean = classify(action) == Risk.LOW
}
