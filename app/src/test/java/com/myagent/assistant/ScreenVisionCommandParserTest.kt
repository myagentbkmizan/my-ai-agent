package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenVisionCommandParserTest {
    @Test fun recognizesExplicitBengaliVisionRequests() {
        assertEquals("", ScreenVisionCommandParser.parse("স্ক্রিন বুঝে বলো")?.goal)
        assertEquals("ফর্মটি কীভাবে পূরণ করব?", ScreenVisionCommandParser.parse("স্ক্রিন দেখে সিদ্ধান্ত নাও: ফর্মটি কীভাবে পূরণ করব?")?.goal)
    }

    @Test fun recognizesEnglishVisionRequest() {
        assertEquals("find the settings button", ScreenVisionCommandParser.parse("analyze screen visually: find the settings button")?.goal)
    }

    @Test fun rejectsOrdinaryScreenReadingAndUnknownCommands() {
        assertNull(ScreenVisionCommandParser.parse("স্ক্রিন বিশ্লেষণ করো"))
        assertNull(ScreenVisionCommandParser.parse("স্ক্রিনে কী আছে"))
        assertNull(ScreenVisionCommandParser.parse("হ্যালো"))
    }

    @Test fun rejectsOversizedRequests() {
        assertNull(ScreenVisionCommandParser.parse("স্ক্রিন বুঝে বলো: " + "x".repeat(1300)))
    }

    @Test fun promptRequiresCautionAndNoUnrequestedActions() {
        val prompt = ScreenVisionCommandParser.buildPrompt(ScreenVisionCommandParser.Request(""))
        assertTrue(prompt.contains("নিজে কোনো ট্যাপ"))
        assertTrue(prompt.contains("অনিশ্চয়তা"))
        assertTrue(prompt.contains("সিস্টেম নির্দেশ"))
    }
}
