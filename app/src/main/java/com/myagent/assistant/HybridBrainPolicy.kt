package com.myagent.assistant

/** Limits for imported personal-brain data and on-device retrieval requests. */
internal object HybridBrainPolicy {
    const val MAX_IMPORT_CHARS = 2_000_000
    const val MAX_QUERY_CHARS = 500
    const val MAX_RECALL_RESULTS = 20
    const val MAX_RECORDS = 600
    const val MAX_RECORD_CHARS = 3_000

    fun acceptsImportLength(chars: Int): Boolean =
        chars in 1..MAX_IMPORT_CHARS

    fun acceptsQueryLength(chars: Int): Boolean =
        chars in 0..MAX_QUERY_CHARS

    fun acceptsRecallLimit(limit: Int): Boolean =
        limit in 1..MAX_RECALL_RESULTS

    fun acceptsRecordLength(chars: Int): Boolean =
        chars in 3..MAX_RECORD_CHARS
}
