package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExcelInputPolicyTest {
    @Test fun acceptsOnlyBoundedCompressedInput() {
        assertFalse(ExcelInputPolicy.acceptsInputSize(0))
        assertFalse(ExcelInputPolicy.acceptsInputSize(-1))
        assertTrue(ExcelInputPolicy.acceptsInputSize(1))
        assertTrue(ExcelInputPolicy.acceptsInputSize(ExcelInputPolicy.MAX_INPUT_BYTES))
        assertFalse(ExcelInputPolicy.acceptsInputSize(ExcelInputPolicy.MAX_INPUT_BYTES + 1))
    }

    @Test fun boundsExpandedArchiveAndEntryCount() {
        assertFalse(ExcelInputPolicy.acceptsExpandedSize(0))
        assertTrue(ExcelInputPolicy.acceptsExpandedSize(1))
        assertTrue(ExcelInputPolicy.acceptsExpandedSize(ExcelInputPolicy.MAX_EXPANDED_XML_BYTES.toLong()))
        assertFalse(ExcelInputPolicy.acceptsExpandedSize(ExcelInputPolicy.MAX_EXPANDED_XML_BYTES.toLong() + 1))
        assertFalse(ExcelInputPolicy.acceptsEntryCount(0))
        assertTrue(ExcelInputPolicy.acceptsEntryCount(ExcelInputPolicy.MAX_ARCHIVE_ENTRIES))
        assertFalse(ExcelInputPolicy.acceptsEntryCount(ExcelInputPolicy.MAX_ARCHIVE_ENTRIES + 1))
    }

    @Test fun boundsWorksheetDimensionsWithoutIntegerOverflow() {
        assertTrue(ExcelInputPolicy.acceptsDimensions(1, 1))
        assertTrue(ExcelInputPolicy.acceptsDimensions(10_000, 10))
        assertFalse(ExcelInputPolicy.acceptsDimensions(10_000, 11))
        assertFalse(ExcelInputPolicy.acceptsDimensions(10_001, 1))
        assertFalse(ExcelInputPolicy.acceptsDimensions(1, 257))
        assertFalse(ExcelInputPolicy.acceptsDimensions(Int.MAX_VALUE, Int.MAX_VALUE))
    }

    @Test fun boundsCellTextLength() {
        assertTrue(ExcelInputPolicy.acceptsCellText("ordinary cell"))
        assertTrue(ExcelInputPolicy.acceptsCellText("x".repeat(ExcelInputPolicy.MAX_CELL_CHARS)))
        assertFalse(ExcelInputPolicy.acceptsCellText("x".repeat(ExcelInputPolicy.MAX_CELL_CHARS + 1)))
    }
}
