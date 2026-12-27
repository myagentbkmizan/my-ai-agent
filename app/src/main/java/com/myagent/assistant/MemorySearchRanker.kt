package com.myagent.assistant

import java.util.Locale

data class MemorySearchEntry(val text: String, val updatedAt: Long)

/** Deterministic relevance ranking for on-device personal memories. */
internal object MemorySearchRanker {
    fun rank(query: String, entries: List<MemorySearchEntry>, limit: Int): List<MemorySearchEntry> {
        if (limit <= 0 || entries.isEmpty()) return emptyList()
        val terms = tokens(query)
        if (terms.isEmpty()) return entries.sortedByDescending { it.updatedAt }.take(limit)
        return entries.mapNotNull { entry ->
            val content = tokens(entry.text)
            val score = terms.count { term -> content.any { it == term || (term.length >= 4 && it.startsWith(term)) } }
            if (score == 0) null else entry to score
        }.sortedWith(
            compareByDescending<Pair<MemorySearchEntry, Int>> { it.second }
                .thenByDescending { it.first.updatedAt }
        ).take(limit).map { it.first }
    }

    private fun tokens(value: String): Set<String> =
        value.lowercase(Locale.ROOT).split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.length >= 2 }.toSet()
}
