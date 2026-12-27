package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTextIndexTest {
    @Test
    fun chunksLongTextWithinConfiguredBound() {
        val text = (1..30).joinToString("\n") { "Paragraph $it contains document information." }
        val chunks = DocumentTextIndex.chunk(text, maxChars = 220, overlap = 30)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.text.length <= 220 })
        assertEquals(chunks.indices.toList(), chunks.map { it.index })
    }

    @Test
    fun retrievesRelevantChunksByBengaliAndEnglishTerms() {
        val text = "প্রথম অংশে আবহাওয়া ও বৃষ্টির তথ্য আছে।\n\nদ্বিতীয় অংশে ব্যাংক হিসাব ও লেনদেনের বিবরণ আছে।\n\nতৃতীয় অংশে Android অ্যাপের পরীক্ষা আছে।"
        val result = DocumentTextIndex.search(text, "ব্যাংক লেনদেন")
        assertTrue(result.isNotEmpty())
        assertTrue(result.first().text.contains("ব্যাংক"))
    }

    @Test
    fun emptyQueryReturnsNoResults() {
        assertTrue(DocumentTextIndex.search("some text", "  ").isEmpty())
    }

    @Test
    fun preservesUnicodeSurrogatePairsAcrossChunkBoundaries() {
        val text = "a".repeat(199) + "😀" + "b".repeat(220)
        val chunks = DocumentTextIndex.chunk(text, maxChars = 200, overlap = 10)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.all { chunk ->
            chunk.text.isEmpty() ||
                !(Character.isHighSurrogate(chunk.text.last()) ||
                    Character.isLowSurrogate(chunk.text.first()))
        })
        assertTrue(chunks.joinToString("").contains("😀"))
    }


    @Test
    fun rejectsOversizedDocumentsAndChunkConfiguration() {
        assertThrows(IllegalArgumentException::class.java) {
            DocumentTextIndex.chunk("x".repeat(DocumentTextPolicy.MAX_DOCUMENT_CHARS + 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            DocumentTextIndex.chunk("x".repeat(300), maxChars = DocumentTextPolicy.MAX_CHUNK_CHARS + 1)
        }
        assertThrows(IllegalArgumentException::class.java) {
            DocumentTextIndex.chunk("x".repeat(300), maxChars = 200, overlap = 200)
        }
    }

    @Test
    fun rejectsExcessiveSearchParameters() {
        assertThrows(IllegalArgumentException::class.java) {
            DocumentTextIndex.search("document", "x".repeat(DocumentTextPolicy.MAX_QUERY_CHARS + 1))
        }
        assertThrows(IllegalArgumentException::class.java) {
            DocumentTextIndex.search("document", "document", maxResults = DocumentTextPolicy.MAX_RESULTS + 1)
        }
    }
}
