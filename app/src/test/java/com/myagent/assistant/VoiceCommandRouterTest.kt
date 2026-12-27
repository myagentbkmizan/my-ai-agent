package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceCommandRouterTest {
    @Test fun normalizesNavigationAliases() {
        assertEquals("হোম", VoiceCommandRouter.normalize("  Go Home  "))
        assertEquals("ব্যাক", VoiceCommandRouter.normalize("পেছনে যাও"))
        assertEquals("রিসেন্টস", VoiceCommandRouter.normalize("recent apps"))
    }
    @Test fun normalizesNaturalSpokenAliasesAndPunctuation() {
        assertEquals("হোম", VoiceCommandRouter.normalize("হোম স্ক্রিনে যাও।"))
        assertEquals("ব্যাক", VoiceCommandRouter.normalize("Back!"))
        assertEquals("রিসেন্টস", VoiceCommandRouter.normalize("Show recent apps"))
        assertEquals("স্ক্রিন পড়ো", VoiceCommandRouter.normalize("স্ক্রিনের লেখা পড়ে শোনাও"))
    }
    @Test fun handlesBlankTranscriptSafely() {
        assertEquals("", VoiceCommandRouter.normalize("   "))
    }
    @Test fun preservesFreeFormTextAndCollapsesWhitespace() {
        assertEquals("এই লেখাটি লিখে দাও", VoiceCommandRouter.normalize(" এই   লেখাটি   লিখে দাও "))
    }
    @Test fun preservesExplicitMemoryAndReminderCommands() {
        assertEquals("মনে রাখো আমি কাল আসব", VoiceCommandRouter.normalize("মনে রাখো আমি কাল আসব"))
        assertEquals("রিমাইন্ডার কাল সকাল", VoiceCommandRouter.normalize("রিমাইন্ডার কাল সকাল"))
    }

    @Test fun preservesUserContentAfterNavigationAliasMatching() {
        val spoken = "এই   ওয়েবসাইটটি   খুলে দাও।"
        assertEquals("এই ওয়েবসাইটটি খুলে দাও।", VoiceCommandRouter.normalize(spoken))
    }

}
