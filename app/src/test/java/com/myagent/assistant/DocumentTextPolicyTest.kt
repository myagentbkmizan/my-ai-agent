package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DocumentTextPolicyTest {
    @Test fun boundsDocumentAndChunkSizes() {
        assertTrue(DocumentTextPolicy.acceptsDocumentLength(0))
        assertTrue(DocumentTextPolicy.acceptsDocumentLength(DocumentTextPolicy.MAX_DOCUMENT_CHARS))
        assertFalse(DocumentTextPolicy.acceptsDocumentLength(DocumentTextPolicy.MAX_DOCUMENT_CHARS + 1))
        assertFalse(DocumentTextPolicy.acceptsChunkSize(DocumentTextPolicy.MIN_CHUNK_CHARS - 1))
        assertTrue(DocumentTextPolicy.acceptsChunkSize(DocumentTextPolicy.MIN_CHUNK_CHARS))
        assertTrue(DocumentTextPolicy.acceptsChunkSize(DocumentTextPolicy.MAX_CHUNK_CHARS))
        assertFalse(DocumentTextPolicy.acceptsChunkSize(DocumentTextPolicy.MAX_CHUNK_CHARS + 1))
    }

    @Test fun boundsOverlapQueriesResultsAndChunkCount() {
        assertFalse(DocumentTextPolicy.acceptsOverlap(-1, 3000))
        assertTrue(DocumentTextPolicy.acceptsOverlap(0, 3000))
        assertTrue(DocumentTextPolicy.acceptsOverlap(2999, 3000))
        assertFalse(DocumentTextPolicy.acceptsOverlap(3000, 3000))
        assertTrue(DocumentTextPolicy.acceptsQueryLength(DocumentTextPolicy.MAX_QUERY_CHARS))
        assertFalse(DocumentTextPolicy.acceptsQueryLength(DocumentTextPolicy.MAX_QUERY_CHARS + 1))
        assertFalse(DocumentTextPolicy.acceptsResultLimit(0))
        assertTrue(DocumentTextPolicy.acceptsResultLimit(DocumentTextPolicy.MAX_RESULTS))
        assertFalse(DocumentTextPolicy.acceptsResultLimit(DocumentTextPolicy.MAX_RESULTS + 1))
        assertTrue(DocumentTextPolicy.acceptsChunkCount(DocumentTextPolicy.MAX_CHUNKS))
        assertFalse(DocumentTextPolicy.acceptsChunkCount(DocumentTextPolicy.MAX_CHUNKS + 1))
    }
}
