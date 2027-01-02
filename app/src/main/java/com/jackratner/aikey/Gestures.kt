package com.jackratner.aikey

const val CLOSED_MAX_HINGE_ANGLE = 30f

fun foldStateFor(hingeAngle: Float?): FoldState {
    val angle = hingeAngle ?: return FoldState.OPEN
    return if (angle < CLOSED_MAX_HINGE_ANGLE) FoldState.CLOSED else FoldState.OPEN
}

fun resolveGestureAction(state: FoldState, taps: Int, lookup: (FoldState, Int) -> String?): String? =
    lookup(state, taps) ?: lookup(FoldState.OPEN, taps)

interface Scheduler {
    fun schedule(delayMs: Long, task: Runnable)
    fun cancel(task: Runnable)
}

class TapCounter(private val scheduler: Scheduler, private val onResolved: (taps: Int) -> Unit) {
    private var count = 0
    private val resolve = Runnable {
        val taps = count
        count = 0
        onResolved(taps)
    }

    fun tap(windowMs: Long) {
        count++
        scheduler.cancel(resolve)
        scheduler.schedule(windowMs, resolve)
    }

    fun cancel() {
        scheduler.cancel(resolve)
        count = 0
    }
}
