package dev.pbaetz.hotspotautomation.domain

import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex

/**
 * Runs a [HotspotTest]. [HotspotAutomation] decides whether one may start, and shares its [mutex], so
 * that a test and a Session never switch the hotspot at the same time. Call [start] and
 * [cancelWaiting] while holding it.
 */
internal class HotspotTester(private val hotspot: HotspotController, scope: CoroutineScope, mutex: Mutex) {
    private val timer = LockedTimer(scope, mutex)
    private val mutableTest = MutableStateFlow<HotspotTest>(HotspotTest.None)

    /** The test that was started last. */
    val test: StateFlow<HotspotTest> = mutableTest.asStateFlow()

    /** Whether a test is waiting or running. */
    val inProgress: StateFlow<Boolean> = timer.running

    /** Runs a test once the user has had [time][DELAY] to lock the phone. */
    fun start() {
        mutableTest.value = HotspotTest.Waiting
        timer.start(DELAY) { run() }
    }

    /** Cancels a test that has not begun. One that has begun holds the lock until it is finished. */
    fun cancelWaiting() {
        if (!timer.running.value) return
        timer.cancel()
        mutableTest.value = HotspotTest.Finished(TestResult.Cancelled)
    }

    /** Holds the lock throughout, so that a Session waits until the original state is restored. */
    private suspend fun run() {
        mutableTest.value = HotspotTest.Running
        val original = hotspot.isOn.first()
        val switched = switchTo(!original)
        // Does nothing if the hotspot is still in its original state.
        val restored = switchTo(original)
        mutableTest.value = HotspotTest.Finished(
            when {
                restored is SwitchResult.Failed -> TestResult.RestoreFailed(restored.reason)
                switched is SwitchResult.Failed -> TestResult.SwitchFailed(switched.reason)
                else -> TestResult.Passed
            }
        )
    }

    private suspend fun switchTo(on: Boolean) = if (on) hotspot.turnOn() else hotspot.turnOff()

    companion object {
        /** How long a test waits before it switches the hotspot, so that the phone can be locked. */
        val DELAY = 10.seconds
    }
}
