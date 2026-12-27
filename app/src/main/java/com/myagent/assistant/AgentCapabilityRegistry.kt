package com.myagent.assistant

data class AgentCapability(val id: String, val title: String, val mode: String, val requiresPermission: Boolean, val note: String)

object AgentCapabilityRegistry {
    val all = listOf(
        AgentCapability("personal_brain", "নিজস্ব Personal Brain", "offline", false, "ফোনে লোকাল তথ্য সংরক্ষণ ও অনুসন্ধান"),
        AgentCapability("android_control", "Android UI Control", "local-accessibility", true, "Accessibility অনুমতি ও ব্যবহারকারীর স্পষ্ট নির্দেশ প্রয়োজন"),
        AgentCapability("coding_workspace", "Coding Workspace", "local-files", true, "ব্যবহারকারী নিজে ফোল্ডার নির্বাচন করবেন"),
        AgentCapability("design_studio", "Design Studio", "offline-templates", false, "সম্পাদনাযোগ্য স্থানীয় ডিজাইন ডকুমেন্ট; পূর্ণ Canva বিকল্প নয়"),
        AgentCapability("voice", "Voice Assistant", "android-tts-speech", true, "ডিভাইসের Speech Recognition ও Text-to-Speech ইঞ্জিনের ওপর নির্ভরশীল"),
        AgentCapability("reminders", "Reminders", "local-alarms", true, "নোটিফিকেশন অনুমতি প্রয়োজন হতে পারে"),
        AgentCapability("dashboard", "Agent Dashboard", "local-ui", false, "এজেন্ট ও টুলের অবস্থা দেখানোর ভিত্তি"),
        AgentCapability("automation", "Task Automation", "permission-gated", true, "প্রতিটি সংবেদনশীল কাজের আগে অনুমতি")
    )
}
