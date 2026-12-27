package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfInputPolicyTest {
    @Test fun boundsPdfInputBytes() {
        assertFalse(PdfInputPolicy.acceptsInputSize(0))
        assertFalse(PdfInputPolicy.acceptsInputSize(-1))
        assertTrue(PdfInputPolicy.acceptsInputSize(1))
        assertTrue(PdfInputPolicy.acceptsInputSize(PdfInputPolicy.MAX_INPUT_BYTES))
        assertFalse(PdfInputPolicy.acceptsInputSize(PdfInputPolicy.MAX_INPUT_BYTES + 1))
    }

    @Test fun boundsDocumentAndExtractionText() {
        assertFalse(PdfInputPolicy.acceptsDocumentLength(0))
        assertTrue(PdfInputPolicy.acceptsDocumentLength(PdfInputPolicy.MAX_DOCUMENT_CHARS))
        assertFalse(PdfInputPolicy.acceptsDocumentLength(PdfInputPolicy.MAX_DOCUMENT_CHARS + 1))
        assertFalse(PdfInputPolicy.acceptsExtractLimit(0))
        assertTrue(PdfInputPolicy.acceptsExtractLimit(PdfInputPolicy.MAX_EXTRACTED_CHARS))
        assertFalse(PdfInputPolicy.acceptsExtractLimit(PdfInputPolicy.MAX_EXTRACTED_CHARS + 1))
    }

    @Test fun boundsPageCount() {
        assertFalse(PdfInputPolicy.acceptsPageCount(0))
        assertTrue(PdfInputPolicy.acceptsPageCount(1))
        assertTrue(PdfInputPolicy.acceptsPageCount(PdfInputPolicy.MAX_PAGES))
        assertFalse(PdfInputPolicy.acceptsPageCount(PdfInputPolicy.MAX_PAGES + 1))
    }

    @Test fun calculatesPageCountAtLayoutBoundaries() {
        assertTrue(PdfInputPolicy.requiredPageCount(0) == 1)
        assertTrue(PdfInputPolicy.requiredPageCount(42) == 1)
        assertTrue(PdfInputPolicy.requiredPageCount(43) == 2)
        assertTrue(PdfInputPolicy.requiredPageCount(42 + 499 * 44) == PdfInputPolicy.MAX_PAGES)
        assertTrue(PdfInputPolicy.requiredPageCount(43 + 499 * 44) == PdfInputPolicy.MAX_PAGES + 1)
    }
}
