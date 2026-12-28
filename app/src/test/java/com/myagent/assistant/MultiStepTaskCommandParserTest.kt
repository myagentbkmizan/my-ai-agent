package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MultiStepTaskCommandParserTest {
    @Test fun parsesBengaliAndEnglishTaskStart() {
        assertEquals(MultiStepTaskCommandParser.Command.Start("Chrome খুলে খোঁজ করো"), MultiStepTaskCommandParser.parse("কাজ শুরু করো: Chrome খুলে খোঁজ করো"))
        assertEquals(MultiStepTaskCommandParser.Command.Start("Open Settings"), MultiStepTaskCommandParser.parse("start task: Open Settings"))
    }

    @Test fun parsesNextStepAndExplicitConfirmation() {
        assertEquals(MultiStepTaskCommandParser.Command.Next(false), MultiStepTaskCommandParser.parse("পরের ধাপ"))
        assertEquals(MultiStepTaskCommandParser.Command.Next(true), MultiStepTaskCommandParser.parse("পরের ধাপ: নিশ্চিত করছি"))
    }

    @Test fun parsesVerificationAndFailure() {
        assertEquals(MultiStepTaskCommandParser.Command.Verify("Saved"), MultiStepTaskCommandParser.parse("ধাপ যাচাই: Saved"))
        assertEquals(MultiStepTaskCommandParser.Command.Fail("wrong page"), MultiStepTaskCommandParser.parse("step failed: wrong page"))
    }

    @Test fun parsesStatusAndCancel() {
        assertEquals(MultiStepTaskCommandParser.Command.Status, MultiStepTaskCommandParser.parse("কাজের অবস্থা"))
        assertEquals(MultiStepTaskCommandParser.Command.Cancel, MultiStepTaskCommandParser.parse("cancel task"))
    }

    @Test fun rejectsBlankAndOversizedCommands() {
        assertNull(MultiStepTaskCommandParser.parse("কাজ শুরু করো: "))
        assertNull(MultiStepTaskCommandParser.parse("কাজ শুরু করো: " + "x".repeat(600)))
        assertNull(MultiStepTaskCommandParser.parse("ordinary chat"))
    }
}
