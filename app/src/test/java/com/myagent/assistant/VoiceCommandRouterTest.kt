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


    @Test fun normalizesBengaliTapAndSwipeCoordinates() {
        assertEquals("ট্যাপ: 300,700", VoiceCommandRouter.normalize("ট্যাপ করো 300,700"))
        assertEquals("ট্যাপ: 300.5,700", VoiceCommandRouter.normalize("tap 300.5,700"))
        assertEquals("সোয়াইপ: 300,900,300,300", VoiceCommandRouter.normalize("সোয়াইপ করো 300,900,300,300"))
    }

    @Test fun normalizesScrollAndScreenObservationAliases() {
        assertEquals("নিচে স্ক্রল করো", VoiceCommandRouter.normalize("Scroll down"))
        assertEquals("উপরে স্ক্রল করো", VoiceCommandRouter.normalize("উপরে স্ক্রল"))
        assertEquals("স্ক্রিন পড়ো", VoiceCommandRouter.normalize("স্ক্রিনে কী আছে"))
    }
}
