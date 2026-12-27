package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.EndedSession
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.data.FakeSessionHistoryRepository
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent

/** What the tests of [HotspotAutomation] share: fakes, virtual time, and steps such as a whole Session. */
open class HotspotAutomationFixture {
    protected val hotspot = FakeHotspotController()
    protected val notifier = FakeNotifier()
    protected val connections = FakeDeviceConnections()
    protected val prerequisites = FakePrerequisites()
    protected val repository = FakeDeviceRepository().apply { triggerDevice.value = CAR }
    protected val history = FakeSessionHistoryRepository(CAR, HEADPHONES)
    private var clock: FakePhoneClock? = null
    private var process: Job? = null

    /** The app process dies; a later [automation] starts it again. */
    protected fun stopProcess() {
        process?.cancel()
        process = null
    }

    /**
     * Starts the app process anew, as Android may do at any time: the previous [HotspotAutomation]
     * stops, and a new one takes over with the same hotspot, repository and clock.
     */
    protected fun TestScope.automation(): HotspotAutomation {
        process?.cancel()
        val job = Job(backgroundScope.coroutineContext.job).also { process = it }
        return HotspotAutomation(
            hotspot,
            notifier,
            repository,
            history,
            connections,
            prerequisites,
            clock(),
            CoroutineScope(backgroundScope.coroutineContext + job)
        )
    }

    protected fun recordedOutcomes() = history.sessions.value.map(EndedSession::outcome)

    protected fun TestScope.clock() = clock ?: FakePhoneClock(testScheduler).also { clock = it }

    /** Changes a setting on the screen, and lets the Automation notice it. */
    protected fun TestScope.changeSetting(change: FakeDeviceRepository.() -> Unit) {
        repository.change()
        runCurrent()
    }

    /** The Trigger Device connects, disconnects, and stays disconnected for the whole Grace Period. */
    protected suspend fun TestScope.runWholeSession(automation: HotspotAutomation) {
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)
    }

    /** Like [runWholeSession], but someone else turns the hotspot off during the Session. */
    protected suspend fun TestScope.runSessionWithRelease(automation: HotspotAutomation) {
        automation.onDeviceConnected(CAR.address)
        switchFromOutside(on = false)
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)
    }

    /** Someone other than the Automation, such as the user or Android, switches the hotspot. */
    protected fun TestScope.switchFromOutside(on: Boolean) {
        hotspot.on = on
        runCurrent()
    }

    /**
     * The Trigger Device connects once the test has switched the hotspot on, while it takes [SWITCH_DURATION]
     * to switch it back off.
     */
    protected fun TestScope.connectWhileTestRuns(automation: HotspotAutomation) {
        hotspot.switchDuration = SWITCH_DURATION
        hotspot.whileTurningOn = {
            hotspot.whileTurningOn = {}
            backgroundScope.launch { automation.onDeviceConnected(CAR.address) }
        }
    }

    /** Lets [duration] pass and runs what is due at its end. */
    protected fun TestScope.elapse(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    protected companion object {
        val GRACE_PERIOD = 30.seconds
        val RETRY_DELAY = 5.seconds
        val TEST_DELAY = 10.seconds
        val SWITCH_DURATION = 1.seconds
        val CAR = Device("00:00:00:00:00:01", "Car")
        val HEADPHONES = Device("00:00:00:00:00:02", "Headphones")
    }
}
