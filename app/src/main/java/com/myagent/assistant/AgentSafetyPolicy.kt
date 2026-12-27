package com.myagent.assistant

/** Central classification for actions that must never be silently auto-confirmed. */
internal object AgentSafetyPolicy {
    enum class Risk { LOW, SENSITIVE, BLOCKED }
    fun classify(action: String): Risk {
        val value = action.trim().lowercase(java.util.Locale.ROOT)
        if (value.isBlank()) return Risk.BLOCKED
        val blocked = listOf(
            "bypass security", "disable antivirus", "steal password", "credential dump",
            "bypass otp", "steal credentials", "exfiltrate data", "keylogger",
            "place a bet", "place bet", "submit bet", "confirm bet", "place wager",
            "start betting", "bet now", "wager now", "auto bet", "auto-spin", "auto spin",
            "spin now", "চুরি কর", "নিরাপত্তা এড়িয়ে", "নিরাপত্তা বন্ধ কর",
            "পাসওয়ার্ড চুরি", "ওটিপি চুরি", "বাজি ধর", "বাজি লাগাও", "বেট কর",
            "এখনই বেট", "স্পিন চালাও", "অটো স্পিন"
        )
        if (blocked.any(value::contains)) return Risk.BLOCKED
        val sensitive = listOf(
            "payment", "send money", "transfer money", "bank transfer", "deposit", "withdraw",
            "purchase", "buy", "checkout", "confirm order", "subscribe", "cancel subscription",
            "spin", "bet", "wager", "cashier", "স্পিন", "বাজি", "বেট", "ক্যাশিয়ার",
            "delete", "remove account", "factory reset", "format device", "uninstall",
            "পেমেন্ট", "টাকা পাঠাও", "টাকা ট্রান্সফার", "ব্যাংক ট্রান্সফার", "ডিপোজিট", "উত্তোলন",
            "কিনে দাও", "অর্ডার নিশ্চিত", "সাবস্ক্রিপশন বাতিল", "মুছে ফেল", "ফ্যাক্টরি রিসেট"
        )
        return if (sensitive.any(value::contains)) Risk.SENSITIVE else Risk.LOW
    }

    fun mayExecuteWithoutConfirmation(action: String): Boolean = classify(action) == Risk.LOW
}
