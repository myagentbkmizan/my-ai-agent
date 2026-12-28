package com.myagent.assistant

/** A privacy-conscious, bounded representation of visible Android UI elements. */
data class ScreenElement(
    val id: String,
    val label: String,
    val role: String,
    val bounds: String,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val password: Boolean = false
)

data class ScreenSnapshot(
    val packageName: String,
    val elements: List<ScreenElement>,
    val capturedAtMillis: Long,
    val buttons: List<VisibleButton> = emptyList()
) {
    val readableText: String
        get() = elements.asSequence()
            .filterNot { it.password }
            .map { it.label }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString("\n")
            .take(8000)
}

data class ScreenDiff(
    val added: List<ScreenElement>,
    val removed: List<ScreenElement>,
    val changed: List<Pair<ScreenElement, ScreenElement>>,
    val packageChanged: Boolean,
    val errorMessages: List<String>
) {
    val hasChanged: Boolean
        get() = packageChanged || added.isNotEmpty() || removed.isNotEmpty() || changed.isNotEmpty()
}

object ScreenObservationAnalyzer {
    private val errorPatterns = listOf(
        Regex("(?i)\\b(error|failed|failure|try again|not responding|permission denied)\\b"),
        Regex("(ত্রুটি|ব্যর্থ|আবার চেষ্টা|অনুমতি নেই|সাড়া দিচ্ছে না)")
    )

    fun compare(before: ScreenSnapshot, after: ScreenSnapshot): ScreenDiff {
        val oldById = before.elements.associateBy { it.id }
        val newById = after.elements.associateBy { it.id }
        val added = after.elements.filter { it.id !in oldById }
        val removed = before.elements.filter { it.id !in newById }
        val changed = after.elements.mapNotNull { current ->
            val previous = oldById[current.id] ?: return@mapNotNull null
            if (previous != current) previous to current else null
        }
        val errors = after.elements.asSequence()
            .filterNot { it.password }
            .map { it.label.trim() }
            .filter { label -> label.isNotBlank() && errorPatterns.any { it.containsMatchIn(label) } }
            .distinct()
            .take(10)
            .toList()
        return ScreenDiff(added, removed, changed, before.packageName != after.packageName, errors)
    }

    fun verifyExpectedText(snapshot: ScreenSnapshot, expected: String): Boolean {
        val needle = expected.trim()
        return needle.isNotBlank() && snapshot.readableText.contains(needle, ignoreCase = true)
    }
}
