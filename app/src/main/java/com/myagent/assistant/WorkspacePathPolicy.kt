package com.myagent.assistant

/**
 * Validates paths supplied by agent commands before resolving them inside a
 * user-selected Storage Access Framework tree.
 */
internal object WorkspacePathPolicy {
    private const val MAX_PATH_LENGTH = 1024
    private const val MAX_SEGMENT_LENGTH = 255

    fun isValidRelativePath(path: String): Boolean {
        if (path.isBlank() || path.length > MAX_PATH_LENGTH) return false
        if (path.startsWith("/") || path.startsWith("\\") || '\\' in path) return false
        if (path.any { it.isISOControl() }) return false
        val segments = path.split("/")
        return segments.all { segment ->
            segment.isNotBlank() &&
                segment != "." &&
                segment != ".." &&
                segment.length <= MAX_SEGMENT_LENGTH
        }
    }

    fun isValidReadLimit(maxChars: Int): Boolean = maxChars in 1..500_000
}
