package com.myagent.assistant

/**
 * Converts explicit Bengali/English UI-control phrases into bounded local commands.
 * Unknown free-form requests are deliberately left for the assistant backend.
 */
internal object FloatingUiCommandParser {
    enum class Kind {
        OBSERVE, CLICK_TEXT, TYPE_TEXT, SCROLL_DOWN, SCROLL_UP,
        BACK, HOME, RECENTS, VERIFY, BEGIN_TASK, STOP
    }

    data class Command(val kind: Kind, val argument: String = "")

    fun parse(raw: String): Command? {
        val value = raw.trim().take(MAX_COMMAND_LENGTH)
        if (value.isBlank()) return null
        val normalized = value.lowercase(java.util.Locale.ROOT)

        when (normalized) {
            "স্ক্রিন বিশ্লেষণ করো", "বর্তমান স্ক্রিন বিশ্লেষণ করো",
            "স্ক্রিন দেখাও", "স্ক্রিন পড়ো", "স্ক্রিনে কী আছে",
            "দেখো এখন স্ক্রিনে কী আছে", "read screen", "observe screen" ->
                return Command(Kind.OBSERVE)
            "নতুন কাজ শুরু করো", "নতুন টাস্ক শুরু করো", "begin task", "start new task" ->
                return Command(Kind.BEGIN_TASK)
            "কাজ বন্ধ করো", "বন্ধ হও", "stop agent", "stop automation" ->
                return Command(Kind.STOP)
            "নিচে স্ক্রল করো", "স্ক্রল করো", "নিচে নামাও", "scroll down" ->
                return Command(Kind.SCROLL_DOWN)
            "উপরে স্ক্রল করো", "উপরে ওঠাও", "scroll up" ->
                return Command(Kind.SCROLL_UP)
            "পেছনে যাও", "ব্যাক করো", "আগের পেজে যাও", "go back", "back" ->
                return Command(Kind.BACK)
            "হোমে যাও", "হোম স্ক্রিনে যাও", "হোমে ফিরে যাও", "go home", "home" ->
                return Command(Kind.HOME)
            "সাম্প্রতিক অ্যাপ দেখাও", "রিসেন্ট অ্যাপ খোলো", "recent apps", "open recents" ->
                return Command(Kind.RECENTS)
        }

        val clickPrefix = Regex(
            "^(?:বাটন চাপো|লেখায় চাপো|ক্লিক করো|click text)(?:\\s*[:：]\\s*|\\s+)(\\S[\\s\\S]*)$",
            RegexOption.IGNORE_CASE
        ).matchEntire(value)
        if (clickPrefix != null) return commandWithText(Kind.CLICK_TEXT, clickPrefix.groupValues[1])

        val naturalClick = Regex(
            "^(?:স্ক্রিনে\\s+)?[“\"']?(.+?)[”\"']?\\s+(?:বাটনে|লেখায়)\\s+(?:চাপ\\s*দাও|চাপো|ক্লিক\\s*করো)$",
            RegexOption.IGNORE_CASE
        ).matchEntire(value)
        if (naturalClick != null) return commandWithText(Kind.CLICK_TEXT, naturalClick.groupValues[1])

        val typePrefix = Regex(
            "^(?:লিখো|টাইপ করো|ফিল্ডে লেখো|type)(?:\\s*[:：]\\s*|\\s+)(\\S[\\s\\S]*)$",
            RegexOption.IGNORE_CASE
        ).matchEntire(value)
        if (typePrefix != null) return commandWithText(Kind.TYPE_TEXT, typePrefix.groupValues[1])

        val naturalType = Regex(
            "^(?:এখানে\\s+)?[“\"']?(.+?)[”\"']?\\s+(?:লিখে\\s*দাও|টাইপ\\s*করো)$",
            RegexOption.IGNORE_CASE
        ).matchEntire(value)
        if (naturalType != null) return commandWithText(Kind.TYPE_TEXT, naturalType.groupValues[1])

        val verify = Regex(
            "^(?:যাচাই করো|লেখা যাচাই করো|verify)(?:\\s*[:：]\\s*|\\s+)(\\S[\\s\\S]*)$",
            RegexOption.IGNORE_CASE
        ).matchEntire(value)
        if (verify != null) return commandWithText(Kind.VERIFY, verify.groupValues[1])

        return null
    }

    private fun commandWithText(kind: Kind, rawText: String): Command? {
        val text = rawText.trim().trim('"', '\'', '“', '”', '‘', '’')
        if (text.isBlank() || text.length > MAX_ARGUMENT_LENGTH) return null
        return Command(kind, text)
    }

    private const val MAX_COMMAND_LENGTH = 2200
    private const val MAX_ARGUMENT_LENGTH = 2000
}
