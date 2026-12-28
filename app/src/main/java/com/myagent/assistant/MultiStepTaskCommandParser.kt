package com.myagent.assistant

/** Bounded commands for user-guided, verified multi-step tasks. */
internal object MultiStepTaskCommandParser {
    sealed class Command {
        data class Start(val goal: String) : Command()
        data class Next(val userConfirmed: Boolean) : Command()
        data class Verify(val expectedText: String) : Command()
        data class Fail(val reason: String) : Command()
        object Status : Command()
        object Cancel : Command()
    }

    fun parse(raw: String): Command? {
        val value = raw.trim()
        if (value.isBlank() || value.length > 1200) return null
        val start = Regex("^(?:কাজ শুরু করো|টাস্ক শুরু করো|start task)\\s*[:：]\\s*(.+)$", RegexOption.IGNORE_CASE)
            .matchEntire(value)
        if (start != null) return bounded(start.groupValues[1])?.let { Command.Start(it) }
        if (value.equals("পরের ধাপ", true) || value.equals("next step", true)) return Command.Next(false)
        if (value.equals("পরের ধাপ: নিশ্চিত করছি", true) || value.equals("next step: confirmed", true)) return Command.Next(true)
        val verify = Regex("^(?:ধাপ যাচাই|verify step)\\s*[:：]\\s*(.+)$", RegexOption.IGNORE_CASE).matchEntire(value)
        if (verify != null) return bounded(verify.groupValues[1])?.let { Command.Verify(it) }
        val fail = Regex("^(?:ধাপ ব্যর্থ|step failed)\\s*[:：]?\\s*(.*)$", RegexOption.IGNORE_CASE).matchEntire(value)
        if (fail != null) return Command.Fail(fail.groupValues[1].trim().take(240))
        if (value.equals("কাজের অবস্থা", true) || value.equals("task status", true)) return Command.Status
        if (value.equals("কাজ বাতিল", true) || value.equals("cancel task", true)) return Command.Cancel
        return null
    }

    private fun bounded(value: String): String? = value.trim().takeIf { it.isNotBlank() && it.length <= 500 }
}
