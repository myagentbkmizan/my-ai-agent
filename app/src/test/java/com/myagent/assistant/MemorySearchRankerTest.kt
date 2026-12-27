package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class MemorySearchRankerTest {
    @Test
    fun ranksExactRelevanceBeforeRecency() {
        val entries = listOf(
            MemorySearchEntry("আমার প্রিয় খাবার ভাত", 100),
            MemorySearchEntry("প্রকল্পের Android অ্যাপ", 300),
            MemorySearchEntry("Android প্রকল্পে কাজ চলছে", 200)
        )
        assertEquals(
            listOf("প্রকল্পের Android অ্যাপ", "Android প্রকল্পে কাজ চলছে"),
            MemorySearchRanker.rank("Android প্রকল্প", entries, 2).map { it.text }
        )
    }

    @Test
    fun returnsRecentMemoriesWhenQueryIsEmpty() {
        val entries = listOf(MemorySearchEntry("old", 1), MemorySearchEntry("new", 2))
        assertEquals("new", MemorySearchRanker.rank("", entries, 1).single().text)
    }

    @Test
    fun ignoresUnrelatedMemories() {
        val entries = listOf(MemorySearchEntry("weather today", 1))
        assertEquals(emptyList<MemorySearchEntry>(), MemorySearchRanker.rank("bank", entries, 5))
    }

    @Test fun nonPositiveLimitAlwaysReturnsNoMemories() {
        val entries = listOf(MemorySearchEntry("Android project", 10))
        assertEquals(emptyList<MemorySearchEntry>(), MemorySearchRanker.rank("Android", entries, 0))
        assertEquals(emptyList<MemorySearchEntry>(), MemorySearchRanker.rank("", entries, -1))
    }

}
