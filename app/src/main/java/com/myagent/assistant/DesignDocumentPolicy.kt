package com.myagent.assistant

/** Validates editable design documents before they are serialized or rendered. */
internal object DesignDocumentPolicy {
    const val MAX_CANVAS_DIMENSION = 4_096
    const val MAX_LAYERS = 100
    const val MAX_TEXT_CHARS = 2_000
    private val allowedLayerTypes = setOf("text", "image", "shape")

    fun isValid(document: DesignDocument): Boolean {
        if (document.id.isBlank() || document.id.length > 80) return false
        if (document.title.isBlank() || document.title.length > 120) return false
        if (document.width !in 1..MAX_CANVAS_DIMENSION ||
            document.height !in 1..MAX_CANVAS_DIMENSION) return false
        if (!document.background.matches(Regex("#[0-9A-Fa-f]{6}"))) return false
        if (document.layers.size > MAX_LAYERS) return false
        return document.layers.all { layer ->
            layer.type in allowedLayerTypes &&
                layer.text.length <= MAX_TEXT_CHARS &&
                layer.x.isFinite() && layer.y.isFinite() &&
                layer.width.isFinite() && layer.height.isFinite() &&
                layer.x >= 0f && layer.y >= 0f &&
                layer.width > 0f && layer.height > 0f &&
                layer.x + layer.width <= document.width.toFloat() &&
                layer.y + layer.height <= document.height.toFloat()
        }
    }
}
