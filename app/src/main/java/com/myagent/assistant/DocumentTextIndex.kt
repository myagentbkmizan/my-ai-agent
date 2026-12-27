package com.myagent.assistant

import java.util.Locale

data class DocumentChunk(val index: Int, val text: String, val score: Int = 0)

/** Bounded chunking and keyword retrieval for long extracted documents. */
object DocumentTextIndex {
    fun chunk(text: String, maxChars: Int = 3000, overlap: Int = 250): List<DocumentChunk> {
        require(DocumentTextPolicy.acceptsDocumentLength(text.length)) {
            "ডকুমেন্ট সর্বোচ্চ ২০,০০,০০০ অক্ষরের হতে পারবে।"
        }
        require(DocumentTextPolicy.acceptsChunkSize(maxChars)) {
            "chunk size ২০০ থেকে ১০,০০০ অক্ষরের মধ্যে হতে হবে।"
        }
        require(DocumentTextPolicy.acceptsOverlap(overlap, maxChars)) {
            "overlap chunk size-এর চেয়ে ছোট হতে হবে।"
        }
        val clean = text.replace("\r\n", "\n").trim()
        if (clean.isBlank()) return emptyList()
        val chunks = mutableListOf<DocumentChunk>()
        var start = 0
        while (start < clean.length) {
            var end = minOf(start + maxChars, clean.length)
            if (end < clean.length) {
                val boundary = clean.lastIndexOf('\n', end).takeIf { it >= start + maxChars / 2 }
                    ?: clean.lastIndexOf(' ', end).takeIf { it >= start + maxChars / 2 }
                if (boundary != null) end = boundary
            }
            if (end <= start) end = minOf(start + maxChars, clean.length)
            if (end < clean.length && end > 0 && Character.isHighSurrogate(clean[end - 1]) &&
                Character.isLowSurrogate(clean[end])) end--
            val part = clean.substring(start, end).trim()
            if (part.isNotBlank()) {
                require(DocumentTextPolicy.acceptsChunkCount(chunks.size + 1)) {
                    "ডকুমেন্ট থেকে সর্বোচ্চ ১,০০০টি chunk তৈরি করা যাবে।"
                }
                chunks += DocumentChunk(chunks.size, part)
            }
            if (end >= clean.length) break
            start = (end - overlap).coerceAtLeast(start + 1)
        }
        return chunks
    }

    fun search(text: String, query: String, maxResults: Int = 4, maxChars: Int = 3000): List<DocumentChunk> {
        require(DocumentTextPolicy.acceptsQueryLength(query.length)) {
            "সার্চের query সর্বোচ্চ ৫০০ অক্ষরের হতে পারবে।"
        }
        if (maxResults <= 0) return emptyList()
        require(DocumentTextPolicy.acceptsResultLimit(maxResults)) {
            "সর্বোচ্চ ২০টি search result চাওয়া যাবে।"
        }
        val terms = tokens(query)
        if (terms.isEmpty()) return emptyList()
        return chunk(text, maxChars).map { chunk ->
            val contentTerms = tokens(chunk.text)
            chunk.copy(score = terms.count { term -> contentTerms.any { it == term || it.startsWith(term) } })
        }.filter { it.score > 0 }
            .sortedWith(compareByDescending<DocumentChunk> { it.score }.thenBy { it.index })
            .take(maxResults)
    }

    private fun tokens(value: String): Set<String> =
        value.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 2 }.toSet()
}
