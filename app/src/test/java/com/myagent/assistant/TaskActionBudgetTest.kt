package com.myagent.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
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
        val budget = TaskActionBudget(limit)
        val accepted = AtomicInteger(0)
        val ready = CountDownLatch(40)
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(8)

        repeat(40) {
            pool.execute {
                ready.countDown()
                start.await()
                if (budget.tryConsume()) accepted.incrementAndGet()
            }
        }

        ready.await()
        start.countDown()
        pool.shutdown()
        while (!pool.isTerminated) Thread.yield()

        assertEquals(limit, accepted.get())
        assertEquals(0, budget.remaining())
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNonPositiveLimit() {
        TaskActionBudget(limit = 0)
    }
}
