package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandRouterTest {
    @Test fun normalizesNavigationAliases() {
        assertEquals("হোম", VoiceCommandRouter.normalize("  Go Home  "))
        assertEquals("ব্যাক", VoiceCommandRouter.normalize("পেছনে যাও"))
        assertEquals("রিসেন্টস", VoiceCommandRouter.normalize("recent apps"))
    }
    @Test fun preservesFreeFormTextAndCollapsesWhitespace() {
        assertEquals("এই লেখাটি লিখে দাও", VoiceCommandRouter.normalize(" এই   লেখাটি   লিখে দাও "))
    }
    @Test fun preservesExplicitMemoryAndReminderCommands() {
        assertEquals("মনে রাখো আমি কাল আসব", VoiceCommandRouter.normalize("মনে রাখো আমি কাল আসব"))
        assertEquals("রিমাইন্ডার কাল সকাল", VoiceCommandRouter.normalize("রিমাইন্ডার কাল সকাল"))
    }
}
