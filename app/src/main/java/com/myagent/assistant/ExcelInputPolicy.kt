package com.myagent.assistant

/**
 * Resource limits for untrusted spreadsheet input and generated workbooks.
 *
 * XLSX is a ZIP container: both compressed input size and expanded XML size
 * must be bounded independently to prevent memory exhaustion.
 */
internal object ExcelInputPolicy {
    const val MAX_INPUT_BYTES = 10 * 1024 * 1024
    const val MAX_EXPANDED_XML_BYTES = 20 * 1024 * 1024
    const val MAX_ARCHIVE_ENTRIES = 256
    const val MAX_ROWS = 10_000
    const val MAX_COLUMNS = 256
    const val MAX_CELLS = 100_000
    const val MAX_CELL_CHARS = 32_767

    fun acceptsInputSize(bytes: Int): Boolean =
        bytes in 1..MAX_INPUT_BYTES

    fun acceptsExpandedSize(bytes: Long): Boolean =
        bytes in 1L..MAX_EXPANDED_XML_BYTES.toLong()

    fun acceptsEntryCount(count: Int): Boolean =
        count in 1..MAX_ARCHIVE_ENTRIES

    fun acceptsDimensions(rows: Int, columns: Int): Boolean {
        if (rows !in 1..MAX_ROWS || columns !in 1..MAX_COLUMNS) return false
        return rows.toLong() * columns.toLong() <= MAX_CELLS
    }

    fun acceptsCellText(value: String): Boolean =
        value.length <= MAX_CELL_CHARS
}
