package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HybridBrainPolicyTest {
    @Test fun boundsImportedBrainPayloadsAndRecords() {
        assertFalse(HybridBrainPolicy.acceptsImportLength(0))
        assertTrue(HybridBrainPolicy.acceptsImportLength(1))
        assertTrue(HybridBrainPolicy.acceptsImportLength(HybridBrainPolicy.MAX_IMPORT_CHARS))
        assertFalse(HybridBrainPolicy.acceptsImportLength(HybridBrainPolicy.MAX_IMPORT_CHARS + 1))
        assertFalse(HybridBrainPolicy.acceptsRecordLength(2))
        assertTrue(HybridBrainPolicy.acceptsRecordLength(HybridBrainPolicy.MAX_RECORD_CHARS))
        assertFalse(HybridBrainPolicy.acceptsRecordLength(HybridBrainPolicy.MAX_RECORD_CHARS + 1))
    }

    @Test fun boundsQueriesAndRecallResults() {
        assertTrue(HybridBrainPolicy.acceptsQueryLength(0))
        assertTrue(HybridBrainPolicy.acceptsQueryLength(HybridBrainPolicy.MAX_QUERY_CHARS))
        assertFalse(HybridBrainPolicy.acceptsQueryLength(HybridBrainPolicy.MAX_QUERY_CHARS + 1))
        assertFalse(HybridBrainPolicy.acceptsRecallLimit(0))
        assertTrue(HybridBrainPolicy.acceptsRecallLimit(HybridBrainPolicy.MAX_RECALL_RESULTS))
        assertFalse(HybridBrainPolicy.acceptsRecallLimit(HybridBrainPolicy.MAX_RECALL_RESULTS + 1))
    }
}
