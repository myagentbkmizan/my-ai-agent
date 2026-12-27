package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DesignDocumentPolicyTest {
    @Test fun acceptsBuiltInTemplates() {
        assertTrue(DesignStudioEngine.templates().all(DesignDocumentPolicy::isValid))
    }

    @Test fun rejectsInvalidCanvasAndBackground() {
        val base = DesignStudioEngine.templates().first()
        assertFalse(DesignDocumentPolicy.isValid(base.copy(width = 0)))
        assertFalse(DesignDocumentPolicy.isValid(base.copy(height = DesignDocumentPolicy.MAX_CANVAS_DIMENSION + 1)))
        assertFalse(DesignDocumentPolicy.isValid(base.copy(background = "red")))
    }

    @Test fun rejectsUnknownOrOutOfBoundsLayers() {
        val base = DesignStudioEngine.templates().first()
        assertFalse(DesignDocumentPolicy.isValid(base.copy(layers = listOf(base.layers.first().copy(type = "script")))))
        assertFalse(DesignDocumentPolicy.isValid(base.copy(layers = listOf(base.layers.first().copy(x = Float.NaN)))))
        assertFalse(DesignDocumentPolicy.isValid(base.copy(layers = listOf(base.layers.first().copy(x = 1070f)))))
    }

    @Test fun rejectsOversizedLayerCollectionsAndText() {
        val base = DesignStudioEngine.templates().first()
        assertFalse(DesignDocumentPolicy.isValid(base.copy(layers = List(DesignDocumentPolicy.MAX_LAYERS + 1) { base.layers.first() })))
        assertFalse(DesignDocumentPolicy.isValid(base.copy(layers = listOf(base.layers.first().copy(text = "x".repeat(DesignDocumentPolicy.MAX_TEXT_CHARS + 1))))))
    }
}
