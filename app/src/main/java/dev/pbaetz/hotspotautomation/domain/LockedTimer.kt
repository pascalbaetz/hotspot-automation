package dev.pbaetz.hotspotautomation.domain

import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs an action once a delay is over, holding [mutex] like every other event, so that it sees the
 * state the previous one left. Waiting does not hold up other events. Starting it again replaces the
 * pending action. Call [start] and [cancel] while holding [mutex].
 */
internal class LockedTimer(private val scope: CoroutineScope, private val mutex: Mutex) {
    private val mutableRunning = MutableStateFlow(false)

    /** True from [start] until the action has finished or the timer is cancelled. */
    val running: StateFlow<Boolean> = mutableRunning.asStateFlow()

    private var job: Job? = null

    /** Returns the job that waits and runs [action]. It completes when the action does, or is cancelled. */
    fun start(delay: Duration, action: suspend () -> Unit): Job {
        cancel()
        mutableRunning.value = true
        val started = scope.launch {
            delay(delay)
            mutex.withLock {
                // So that the action may cancel or start the timer without cancelling this very coroutine.
                job = null
                action()
                // Unless the action has started it again.
                if (job == null) mutableRunning.value = false
            }
        }
        job = started
        return started
    }

    fun cancel() {
        job?.cancel()
        job = null
        mutableRunning.value = false
    }
}
