package com.myagent.assistant

import org.junit.Assert.*
import org.junit.Test

class GmailDraftValidatorTest {
    @Test fun acceptsReviewedDraft() {
        val draft = GmailDraftValidator.validate("user@example.com", "Hello", "Draft body")
        assertNotNull(draft)
        assertEquals("user@example.com", draft?.recipient)
    }
    @Test fun rejectsInvalidRecipientAndOversizedFields() {
        assertNull(GmailDraftValidator.validate("not-an-email", "", "body"))
        assertNull(GmailDraftValidator.validate("a@b.c", "x".repeat(201), "body"))
        assertNull(GmailDraftValidator.validate("a@b.c", "", "x".repeat(20_001)))
    }

    @Test fun trimsRecipientAndSubjectButPreservesBodyText() {
        val draft = GmailDraftValidator.validate(" user@example.com ", "  Subject  ", "  body  ")
        assertEquals("user@example.com", draft?.recipient)
        assertEquals("Subject", draft?.subject)
        assertEquals("  body  ", draft?.body)
    }

}
