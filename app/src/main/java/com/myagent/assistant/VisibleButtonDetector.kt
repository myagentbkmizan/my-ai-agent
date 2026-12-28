package com.myagent.assistant

/** A visible, actionable button-like control found in an Accessibility tree. */
data class VisibleButton(
    val id: String,
    val label: String,
    val role: String,
    val bounds: String,
    val enabled: Boolean,
    val clickable: Boolean,
    val resourceId: String = ""
)

/** Pure classifier so button recognition can be tested without an Android device. */
internal object VisibleButtonDetector {
    data class Candidate(
        val id: String,
        val label: String,
        val role: String,
        val resourceId: String,
        val bounds: String,
        val top: Int,
        val left: Int,
        val visible: Boolean,
        val enabled: Boolean,
        val clickable: Boolean,
        val password: Boolean = false
    )

    fun detect(candidates: List<Candidate>, maxItems: Int = 80): List<VisibleButton> {
        val limit = ScreenObservationPolicy.controlLimit(maxItems)
        if (limit == 0) return emptyList()
        return candidates.asSequence()
            .filter { it.visible && !it.password && isButtonLike(it) }
            .distinctBy { if (it.id.isNotBlank()) "${it.id}|${it.bounds}" else "${it.resourceId}|${it.bounds}|${it.label}" }
            .sortedWith(compareBy<Candidate> { it.top }.thenBy { it.left })
            .take(limit)
            .map { candidate ->
                val resourceLabel = candidate.resourceId.substringAfterLast('/').takeIf { it.isNotBlank() }
                VisibleButton(
                    id = candidate.id,
                    label = candidate.label.ifBlank { resourceLabel ?: "নামহীন বাটন" },
                    role = candidate.role,
                    bounds = candidate.bounds,
                    enabled = candidate.enabled,
                    clickable = candidate.clickable,
                    resourceId = candidate.resourceId
                )
            }
            .toList()
    }

    private fun isButtonLike(candidate: Candidate): Boolean {
        val role = candidate.role.lowercase(java.util.Locale.ROOT)
        val resource = candidate.resourceId.lowercase(java.util.Locale.ROOT)
        return role.contains("button") ||
            role.contains("checkbox") ||
            role.contains("radiobutton") ||
            role == "switch" ||
            role.contains("togglebutton") ||
            role.endsWith("chip") ||
            resource.contains("button") ||
            (candidate.clickable && role.contains("textview") && resource.contains("action"))
    }
}
