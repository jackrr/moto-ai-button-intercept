package com.jackratner.aikey

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GesturesTest {
    private class FakeScheduler : Scheduler {
        var now = 0L
        private val tasks = mutableListOf<Pair<Long, Runnable>>()

        override fun schedule(delayMs: Long, task: Runnable) {
            tasks += (now + delayMs) to task
        }

        override fun cancel(task: Runnable) {
            tasks.removeAll { it.second === task }
        }

        fun advance(ms: Long) {
            now += ms
            val due = tasks.filter { it.first <= now }
            tasks.removeAll(due)
            due.forEach { it.second.run() }
        }
    }

    private val scheduler = FakeScheduler()
    private val resolved = mutableListOf<Int>()
    private val counter = TapCounter(scheduler) { resolved += it }

    @Test
    fun singleTapResolvesAfterWindow() {
        counter.tap(400)
        scheduler.advance(399)
        assertEquals(emptyList<Int>(), resolved)
        scheduler.advance(1)
        assertEquals(listOf(1), resolved)
    }

    @Test
    fun tapsWithinWindowAreCounted() {
        counter.tap(400)
        scheduler.advance(300)
        counter.tap(400)
        scheduler.advance(300)
        counter.tap(400)
        scheduler.advance(400)
        assertEquals(listOf(3), resolved)
    }

    @Test
    fun tapsAfterWindowStartNewGesture() {
        counter.tap(400)
        scheduler.advance(400)
        counter.tap(400)
        counter.tap(400)
        scheduler.advance(400)
        assertEquals(listOf(1, 2), resolved)
    }

    @Test
    fun cancelDropsPendingGesture() {
        counter.tap(400)
        counter.cancel()
        scheduler.advance(1000)
        counter.tap(400)
        scheduler.advance(400)
        assertEquals(listOf(1), resolved)
    }

    @Test
    fun foldStateFromHingeAngle() {
        assertEquals(FoldState.OPEN, foldStateFor(null))
        assertEquals(FoldState.CLOSED, foldStateFor(0f))
        assertEquals(FoldState.CLOSED, foldStateFor(29.9f))
        assertEquals(FoldState.OPEN, foldStateFor(30f))
        assertEquals(FoldState.OPEN, foldStateFor(180f))
    }

    @Test
    fun closedFallsBackToOpenMapping() {
        val mappings = mapOf(
            (FoldState.OPEN to 1) to "open-1",
            (FoldState.OPEN to 2) to "open-2",
            (FoldState.CLOSED to 2) to "closed-2",
        )
        val lookup = { s: FoldState, t: Int -> mappings[s to t] }
        assertEquals("open-1", resolveGestureAction(FoldState.CLOSED, 1, lookup))
        assertEquals("closed-2", resolveGestureAction(FoldState.CLOSED, 2, lookup))
        assertEquals("open-2", resolveGestureAction(FoldState.OPEN, 2, lookup))
        assertNull(resolveGestureAction(FoldState.CLOSED, 3, lookup))
    }
}
