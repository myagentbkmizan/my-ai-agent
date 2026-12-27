package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class TaskActionBudgetTest {
    @Test
    fun allowsExactlyTheConfiguredNumberOfActions() {
        val budget = TaskActionBudget(limit = 3)

        assertTrue(budget.tryConsume())
        assertTrue(budget.tryConsume())
        assertTrue(budget.tryConsume())
        assertFalse(budget.tryConsume())
        assertEquals(0, budget.remaining())
    }

    @Test
    fun resetStartsANewTaskBudget() {
        val budget = TaskActionBudget(limit = 2)
        assertTrue(budget.tryConsume())
        assertTrue(budget.tryConsume())
        assertFalse(budget.tryConsume())

        budget.reset()

        assertEquals(2, budget.remaining())
        assertTrue(budget.tryConsume())
    }

    @Test
    fun concurrentCommandsCannotExceedTheLimit() {
        val limit = 20
        val workerCount = 8
        val submittedCommands = 40
        val budget = TaskActionBudget(limit)
        val accepted = AtomicInteger(0)
        val ready = CountDownLatch(workerCount)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(workerCount)

        repeat(submittedCommands) {
            pool.execute {
                ready.countDown()
                start.await()
                if (budget.tryConsume()) accepted.incrementAndGet()
            }
        }

        // Only the fixed pool's active workers can reach the start gate at once.
        assertTrue("Worker threads did not become ready in time", ready.await(5, TimeUnit.SECONDS))
        start.countDown()
        pool.shutdown()
        val terminated = pool.awaitTermination(10, TimeUnit.SECONDS)
        if (!terminated) pool.shutdownNow()
        assertTrue("Worker threads did not finish in time", terminated)

        assertEquals(limit, accepted.get())
        assertEquals(0, budget.remaining())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveLimit() {
        TaskActionBudget(limit = 0)
    }

    @Test
    fun reportsFullBudgetBeforeAnyAction() {
        val budget = TaskActionBudget(limit = 7)
        assertEquals(7, budget.remaining())
    }

}
