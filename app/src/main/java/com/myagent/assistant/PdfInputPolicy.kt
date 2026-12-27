package com.myagent.assistant

/** Resource limits for user-supplied and generated PDF documents. */
internal object PdfInputPolicy {
    const val MAX_INPUT_BYTES = 25 * 1024 * 1024
    const val MAX_DOCUMENT_CHARS = 200_000
    const val MAX_EXTRACTED_CHARS = 200_000
    const val MAX_PAGES = 500

    fun acceptsInputSize(bytes: Int): Boolean =
        bytes in 1..MAX_INPUT_BYTES

    fun acceptsDocumentLength(chars: Int): Boolean =
        chars in 1..MAX_DOCUMENT_CHARS

    fun acceptsExtractLimit(chars: Int): Boolean =
        chars in 1..MAX_EXTRACTED_CHARS

    fun acceptsPageCount(pages: Int): Boolean =
        pages in 1..MAX_PAGES

    /** PDF layout uses 42 text lines on page one and 44 on each later page. */
    fun requiredPageCount(lineCount: Int): Int {
        if (lineCount <= 42) return 1
        return 1 + (lineCount - 42 + 43) / 44
    }
}
