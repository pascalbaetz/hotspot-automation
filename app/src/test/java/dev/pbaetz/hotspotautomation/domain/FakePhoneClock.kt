package dev.pbaetz.hotspotautomation.domain

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.test.TestCoroutineScheduler

/** Follows the virtual time of [scheduler], plus the time the phone [sleep]s through. */
class FakePhoneClock(private val scheduler: TestCoroutineScheduler) : PhoneClock {
    private var bootCount = 1
    private var slept = Duration.ZERO
    private var bootedAt = Duration.ZERO

    override fun sinceBoot(): Duration = scheduler.currentTime.milliseconds + slept - bootedAt

    override fun bootCount(): Int = bootCount

    /** Lets [duration] pass during which timers do not run, like a phone in deep sleep. */
    fun sleep(duration: Duration) {
        slept += duration
    }

    fun restartPhone() {
        bootCount++
        bootedAt += sinceBoot()
    }
}
