package com.myagent.assistant

/** Bounds document chunking and retrieval work on the device. */
internal object DocumentTextPolicy {
    const val MAX_DOCUMENT_CHARS = 2_000_000
    const val MIN_CHUNK_CHARS = 200
    const val MAX_CHUNK_CHARS = 10_000
    const val MAX_CHUNKS = 1_000
    const val MAX_QUERY_CHARS = 500
    const val MAX_RESULTS = 20

    fun acceptsDocumentLength(chars: Int): Boolean =
        chars in 0..MAX_DOCUMENT_CHARS

    fun acceptsChunkSize(chars: Int): Boolean =
        chars in MIN_CHUNK_CHARS..MAX_CHUNK_CHARS

    fun acceptsOverlap(overlap: Int, chunkSize: Int): Boolean =
        overlap in 0 until chunkSize

    fun acceptsQueryLength(chars: Int): Boolean =
        chars in 0..MAX_QUERY_CHARS

    fun acceptsResultLimit(limit: Int): Boolean =
        limit in 1..MAX_RESULTS

    fun acceptsChunkCount(count: Int): Boolean =
        count in 0..MAX_CHUNKS
}
