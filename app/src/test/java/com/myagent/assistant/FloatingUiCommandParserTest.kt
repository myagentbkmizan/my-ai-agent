package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FloatingUiCommandParserTest {
    @Test fun parsesScreenObservationInBengaliAndEnglish() {
        assertEquals(FloatingUiCommandParser.Kind.OBSERVE, FloatingUiCommandParser.parse("স্ক্রিনে কী আছে")?.kind)
        assertEquals(FloatingUiCommandParser.Kind.OBSERVE, FloatingUiCommandParser.parse("read screen")?.kind)
    }

    @Test fun parsesNaturalBengaliButtonCommands() {
        val command = FloatingUiCommandParser.parse("স্ক্রিনে Settings বাটনে চাপ দাও")
        assertEquals(FloatingUiCommandParser.Kind.CLICK_TEXT, command?.kind)
        assertEquals("Settings", command?.argument)
    }

    @Test fun parsesNaturalBengaliTypingCommands() {
        val command = FloatingUiCommandParser.parse("এখানে আমার নাম লিখে দাও")
        assertEquals(FloatingUiCommandParser.Kind.TYPE_TEXT, command?.kind)
        assertEquals("আমার নাম", command?.argument)
    }

    @Test fun parsesScrollAndNavigationCommands() {
        assertEquals(FloatingUiCommandParser.Kind.SCROLL_DOWN, FloatingUiCommandParser.parse("নিচে নামাও")?.kind)
        assertEquals(FloatingUiCommandParser.Kind.SCROLL_UP, FloatingUiCommandParser.parse("scroll up")?.kind)
        assertEquals(FloatingUiCommandParser.Kind.BACK, FloatingUiCommandParser.parse("আগের পেজে যাও")?.kind)
        assertEquals(FloatingUiCommandParser.Kind.HOME, FloatingUiCommandParser.parse("হোমে ফিরে যাও")?.kind)
    }

    @Test fun parsesVerificationAndStopCommands() {
        assertEquals("Welcome", FloatingUiCommandParser.parse("যাচাই করো: Welcome")?.argument)
        assertEquals(FloatingUiCommandParser.Kind.STOP, FloatingUiCommandParser.parse("কাজ বন্ধ করো")?.kind)
    }

    @Test fun leavesUnrecognizedConversationForTheAiBackend() {
        assertNull(FloatingUiCommandParser.parse("আমাকে বাংলাদেশের ইতিহাস বুঝিয়ে বলো"))
        assertNull(FloatingUiCommandParser.parse(" "))
    }

    @Test fun rejectsEmptyOrOversizedArguments() {
        assertNull(FloatingUiCommandParser.parse("বাটন চাপো: "))
        assertNull(FloatingUiCommandParser.parse("লিখো: " + "x".repeat(2100)))
    }
}
