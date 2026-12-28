package com.myagent.assistant

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutonomousAgentControllerTest {
    @Test fun safeRecoveryStopsFurtherUiActions() {
        val controller = AutonomousAgentController()
        val recovery = controller.recoverSafely("স্ক্রিনে অগ্রগতি দেখা যায়নি")
        assertFalse(recovery.success)
        assertTrue(recovery.message.contains("থামানো হয়েছে"))

        val click = controller.clickVisibleText("Continue")
        assertFalse(click.success)
        assertTrue(click.message.contains("বন্ধ করা হয়েছে"))
    }

    @Test fun stoppedTaskCannotClaimVerification() {
        val controller = AutonomousAgentController()
        controller.stop()
        val result = controller.verifyExpectedText("Saved")
        assertFalse(result.success)
        assertTrue(result.message.contains("যাচাই করা হয়নি"))
    }

    @Test fun aNewExplicitTaskResetsTheStopFlagButStillRequiresAccessibility() {
        val controller = AutonomousAgentController()
        controller.recoverSafely("previous task failed")
        controller.beginTask()
        val result = controller.verifyExpectedText("Saved")
        assertFalse(result.success)
        assertTrue(result.message.contains("Accessibility"))
    }
}
