package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.EndedSession
import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.data.FakeSessionHistoryRepository
import dev.pbaetz.hotspotautomation.data.SessionOutcome
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.data.Toggle
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.FailureDismissed
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.PrerequisitesMissing
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurnedOff
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurnedOn
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurningOffFailed
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurningOnFailed
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotAutomationTest {
    private val hotspot = FakeHotspotController()
    private val notifier = FakeNotifier()
    private val connections = FakeDeviceConnections()
    private val prerequisites = FakePrerequisites()
    private val repository = FakeDeviceRepository().apply { triggerDevice.value = CAR }
    private val history = FakeSessionHistoryRepository(CAR, HEADPHONES)
    private var clock: FakePhoneClock? = null
    private var process: Job? = null

    @Test
    fun `connecting the Trigger Device turns the hotspot on`() = runTest {
        val automation = automation()

        automation.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `another device connecting leaves the hotspot off`() = runTest {
        val automation = automation()

        automation.onDeviceConnected(HEADPHONES.address)

        assertFalse(hotspot.on)
    }

    @Test
    fun `the hotspot stays on until the Grace Period is over`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD - 1.milliseconds)

        assertTrue(hotspot.on)
    }

    @Test
    fun `the hotspot turns off when the Grace Period is over`() = runTest {
        val automation = automation()

        runWholeSession(automation)

        assertFalse(hotspot.on)
    }

    @Test
    fun `a reconnect within the Grace Period keeps the hotspot on`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        advanceTimeBy(GRACE_PERIOD - 1.seconds)

        automation.onDeviceConnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
    }

    @Test
    fun `a hotspot that was already on when the Session started stays on when it ends`() = runTest {
        hotspot.on = true
        val automation = automation()

        runWholeSession(automation)

        assertTrue(hotspot.on)
    }

    @Test
    fun `a hotspot that was already on stays on even if the previous Session turned it on`() = runTest {
        val automation = automation()
        runWholeSession(automation)
        hotspot.on = true

        runWholeSession(automation)

        assertTrue(hotspot.on)
    }

    @Test
    fun `another device disconnecting leaves the hotspot on`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        automation.onDeviceDisconnected(HEADPHONES.address)
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
    }

    @Test
    fun `no Session runs before the Trigger Device connects`() = runTest {
        val automation = automation()

        assertEquals(AutomationStatus.NoSession, automation.status.value)
    }

    @Test
    fun `connecting the Trigger Device starts a Session`() = runTest {
        val automation = automation()

        automation.onDeviceConnected(CAR.address)

        assertEquals(AutomationStatus.InSession, automation.status.value)
    }

    @Test
    fun `the Session runs on during the Grace Period`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD - 1.milliseconds)

        assertEquals(AutomationStatus.InSession, automation.status.value)
    }

    @Test
    fun `the Session ends when the Grace Period is over`() = runTest {
        val automation = automation()

        runWholeSession(automation)

        assertEquals(AutomationStatus.NoSession, automation.status.value)
    }

    @Test
    fun `the Trigger Device reconnecting after a disconnect without a Session turns the hotspot on`() = runTest {
        val automation = automation()
        automation.onDeviceDisconnected(CAR.address)
        advanceTimeBy(GRACE_PERIOD / 2)

        automation.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `the Grace Period runs after the Trigger Device disconnects`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        automation.onDeviceDisconnected(CAR.address)

        assertTrue(automation.gracePeriodRunning.value)
    }

    @Test
    fun `another device connecting during the Grace Period leaves it running`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)

        automation.onDeviceConnected(HEADPHONES.address)

        assertTrue(automation.gracePeriodRunning.value)
    }

    @Test
    fun `no Grace Period runs once the Session has ended`() = runTest {
        val automation = automation()

        runWholeSession(automation)

        assertFalse(automation.gracePeriodRunning.value)
    }

    @Test
    fun `a reconnect stops the Grace Period`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)

        automation.onDeviceConnected(CAR.address)

        assertFalse(automation.gracePeriodRunning.value)
    }

    @Test
    fun `a hotspot turned off and on again by hand stays on when the Session ends`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        switchFromOutside(on = false)
        switchFromOutside(on = true)

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
    }

    @Test
    fun `a reconnect within the Grace Period after a turn-off from outside leaves the hotspot off`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        switchFromOutside(on = false)
        automation.onDeviceDisconnected(CAR.address)
        advanceTimeBy(GRACE_PERIOD / 2)

        automation.onDeviceConnected(CAR.address)

        assertFalse(hotspot.on)
    }

    @Test
    fun `a hotspot turned off and on again in quick succession stays on when the Session ends`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.on = false
        hotspot.on = true

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
    }

    @Test
    fun `a hotspot turned off and on again while the app is still turning it on stays on when the Session ends`() =
        runTest {
            val automation = automation()
            hotspot.whileTurningOn = {
                hotspot.on = false
                hotspot.on = true
            }

            runWholeSession(automation)

            assertTrue(hotspot.on)
        }

    @Test
    fun `the Session after a turn-off from outside turns the hotspot on`() = runTest {
        val automation = automation()
        runSessionWithRelease(automation)

        automation.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `the Session after a turn-off from outside turns the hotspot off when it ends`() = runTest {
        val automation = automation()
        runSessionWithRelease(automation)

        runWholeSession(automation)

        assertFalse(hotspot.on)
    }

    @Test
    fun `a hotspot turned off by Android and on again by hand stays on after a reconnect and the Session end`() =
        runTest {
            val automation = automation()
            automation.onDeviceConnected(CAR.address)
            automation.onDeviceDisconnected(CAR.address)
            switchFromOutside(on = false)
            switchFromOutside(on = true)

            automation.onDeviceConnected(CAR.address)
            automation.onDeviceDisconnected(CAR.address)
            elapse(GRACE_PERIOD)

            assertTrue(hotspot.on)
        }

    @Test
    fun `turning an Owned Hotspot off from outside shows the Release`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        switchFromOutside(on = false)

        assertEquals(AutomationStatus.Released, automation.status.value)
    }

    @Test
    fun `a Session after a Release ends when the Grace Period is over`() = runTest {
        val automation = automation()

        runSessionWithRelease(automation)

        assertEquals(AutomationStatus.NoSession, automation.status.value)
    }

    @Test
    fun `the Session after a Release is shown as running`() = runTest {
        val automation = automation()
        runSessionWithRelease(automation)

        automation.onDeviceConnected(CAR.address)

        assertEquals(AutomationStatus.InSession, automation.status.value)
    }

    @Test
    fun `connecting the Trigger Device while paused leaves the hotspot off`() = runTest {
        val automation = automation()
        changeSetting { automationEnabled.value = false }

        automation.onDeviceConnected(CAR.address)

        assertFalse(hotspot.on)
    }

    @Test
    fun `the Automation shows when it is paused`() = runTest {
        automation().let { automation ->
            changeSetting { automationEnabled.value = false }

            assertEquals(AutomationStatus.Paused, automation.status.value)
        }
    }

    @Test
    fun `pausing during a Session leaves the hotspot on`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        changeSetting { automationEnabled.value = false }

        assertTrue(hotspot.on)
    }

    @Test
    fun `pausing during a Session leaves the hotspot on after the Trigger Device disconnects`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        changeSetting { automationEnabled.value = false }

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
    }

    @Test
    fun `pausing during the Grace Period leaves the hotspot on`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)

        changeSetting { automationEnabled.value = false }
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
        assertFalse(automation.gracePeriodRunning.value)
    }

    @Test
    fun `choosing a different Trigger Device during a Session leaves the hotspot on after the old one disconnects`() =
        runTest {
            val automation = automation()
            automation.onDeviceConnected(CAR.address)

            changeSetting { triggerDevice.value = HEADPHONES }
            automation.onDeviceDisconnected(CAR.address)
            elapse(GRACE_PERIOD)

            assertTrue(hotspot.on)
            assertEquals(AutomationStatus.NoSession, automation.status.value)
        }

    @Test
    fun `choosing a Trigger Device that is already connected leaves the hotspot off`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(HEADPHONES.address)

        changeSetting { triggerDevice.value = HEADPHONES }

        assertFalse(hotspot.on)
        assertEquals(AutomationStatus.NoSession, automation.status.value)
    }

    @Test
    fun `choosing the Trigger Device again during a Session keeps the Session`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        changeSetting { triggerDevice.value = CAR.copy(name = "Renamed car") }
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertFalse(hotspot.on)
    }

    @Test
    fun `re-enabling while the Trigger Device is connected leaves the hotspot off`() = runTest {
        val automation = automation()
        changeSetting { automationEnabled.value = false }
        automation.onDeviceConnected(CAR.address)

        changeSetting { automationEnabled.value = true }

        assertFalse(hotspot.on)
        assertEquals(AutomationStatus.NoSession, automation.status.value)
    }

    @Test
    fun `after re-enabling, the next connection of the Trigger Device turns the hotspot on`() = runTest {
        val automation = automation()
        changeSetting { automationEnabled.value = false }
        automation.onDeviceConnected(CAR.address)
        changeSetting { automationEnabled.value = true }
        automation.onDeviceDisconnected(CAR.address)

        automation.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `the Automation stays paused after a restart`() = runTest {
        changeSetting { automationEnabled.value = false }

        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        assertFalse(hotspot.on)
        assertEquals(AutomationStatus.Paused, automation.status.value)
    }

    @Test
    fun `after a process restart during a Session, an Owned Hotspot turns off when the Session ends`() = runTest {
        automation().onDeviceConnected(CAR.address)

        val restarted = automation()
        restarted.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertFalse(hotspot.on)
        assertEquals(AutomationStatus.NoSession, restarted.status.value)
    }

    @Test
    fun `the Session continues after a process restart`() = runTest {
        automation().onDeviceConnected(CAR.address)

        val restarted = automation()
        runCurrent()

        assertEquals(AutomationStatus.InSession, restarted.status.value)
    }

    @Test
    fun `an Owned Hotspot that is off when the process comes back counts as a Release`() = runTest {
        automation().onDeviceConnected(CAR.address)
        stopProcess()
        hotspot.on = false

        val restarted = automation()
        runCurrent()

        assertEquals(AutomationStatus.Released, restarted.status.value)
    }

    @Test
    fun `an Owned Hotspot turned off from outside after a process restart counts as a Release`() = runTest {
        automation().onDeviceConnected(CAR.address)
        val restarted = automation()
        runCurrent()

        switchFromOutside(on = false)
        switchFromOutside(on = true)
        restarted.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
    }

    @Test
    fun `the Grace Period goes on after a process restart`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        advanceTimeBy(GRACE_PERIOD / 2)

        val restarted = automation()
        runCurrent()

        assertTrue(restarted.gracePeriodRunning.value)
    }

    @Test
    fun `the Grace Period counts from the disconnect, not from the process restart`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        advanceTimeBy(GRACE_PERIOD / 2)

        automation()
        elapse(GRACE_PERIOD / 2)

        assertFalse(hotspot.on)
    }

    @Test
    fun `a Grace Period that ended while the process was gone ends the Session when it comes back`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        stopProcess()
        advanceTimeBy(GRACE_PERIOD * 2)

        val restarted = automation()
        runCurrent()

        assertFalse(hotspot.on)
        assertEquals(AutomationStatus.NoSession, restarted.status.value)
    }

    @Test
    fun `the Trigger Device disconnecting while the process was gone starts the Grace Period`() = runTest {
        automation().onDeviceConnected(CAR.address)
        stopProcess()

        // Android restarts the process to deliver the disconnect.
        val restarted = automation()
        restarted.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertFalse(hotspot.on)
    }

    @Test
    fun `after a Release, a process restart does not turn the hotspot on again in the same Session`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        switchFromOutside(on = false)
        automation.onDeviceDisconnected(CAR.address)

        val restarted = automation()
        restarted.onDeviceConnected(CAR.address)

        assertFalse(hotspot.on)
        assertEquals(AutomationStatus.Released, restarted.status.value)
    }

    @Test
    fun `after a phone restart, the Trigger Device connecting turns the hotspot on`() = runTest {
        automation().onDeviceConnected(CAR.address)
        stopProcess()
        clock().restartPhone()
        hotspot.on = false

        val restarted = automation()
        restarted.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `a phone restart ends the Session`() = runTest {
        automation().onDeviceConnected(CAR.address)
        stopProcess()
        clock().restartPhone()

        val restarted = automation()
        runCurrent()

        assertEquals(AutomationStatus.NoSession, restarted.status.value)
    }

    @Test
    fun `a reconnect after the phone slept through the Grace Period starts a new Session`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        switchFromOutside(on = false)
        automation.onDeviceDisconnected(CAR.address)
        clock().sleep(GRACE_PERIOD)

        automation.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `pausing during a Session survives a process restart`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        changeSetting { automationEnabled.value = false }

        val restarted = automation()
        restarted.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
    }

    @Test
    fun `a pause that the process could not apply before it died still leaves the hotspot on`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        stopProcess()
        repository.automationEnabled.value = false
        advanceTimeBy(GRACE_PERIOD)

        automation()
        runCurrent()

        assertTrue(hotspot.on)
    }

    @Test
    fun `without a Trigger Device after an update, the running Session ends and leaves the hotspot on`() = runTest {
        automation().onDeviceConnected(CAR.address)
        stopProcess()
        repository.triggerDevice.value = null

        val updated = automation()
        elapse(GRACE_PERIOD)

        assertEquals(AutomationStatus.NoSession, updated.status.value)
        assertNull(repository.session.value)
        assertTrue(hotspot.on)
    }

    @Test
    fun `without a Trigger Device after an update, a device connecting leaves the hotspot off`() = runTest {
        repository.triggerDevice.value = null
        val automation = automation()

        automation.onDeviceConnected(CAR.address)

        assertFalse(hotspot.on)
    }

    @Test
    fun `the Grace Period starts if the Trigger Device is gone when the process comes back`() = runTest {
        automation().onDeviceConnected(CAR.address)
        stopProcess()
        connections.connected[CAR.address] = false

        val restarted = automation()
        runCurrent()
        elapse(GRACE_PERIOD)

        assertFalse(hotspot.on)
        assertEquals(AutomationStatus.NoSession, restarted.status.value)
    }

    @Test
    fun `the Session continues if the Trigger Device is still connected when the process comes back`() = runTest {
        automation().onDeviceConnected(CAR.address)
        stopProcess()
        connections.connected[CAR.address] = true

        val restarted = automation()
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
        assertFalse(restarted.gracePeriodRunning.value)
    }

    @Test
    fun `a new Trigger Device connecting right after it was chosen starts a new Session`() = runTest {
        val automation = automation()
        runCurrent()
        automation.onDeviceConnected(CAR.address)
        switchFromOutside(on = false)

        repository.triggerDevice.value = HEADPHONES
        automation.onDeviceConnected(HEADPHONES.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `the Trigger Device is kept through a pause and a restart`() = runTest {
        automation()
        changeSetting { automationEnabled.value = false }

        val restarted = automation()
        changeSetting { automationEnabled.value = true }
        restarted.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `turning the hotspot on sends a notification`() = runTest {
        val automation = automation()

        automation.onDeviceConnected(CAR.address)

        assertEquals(listOf(TurnedOn), notifier.sent)
    }

    @Test
    fun `turning the hotspot off at the end of the Session sends a notification`() = runTest {
        val automation = automation()

        runWholeSession(automation)

        assertEquals(listOf(TurnedOn, TurnedOff), notifier.sent)
    }

    @Test
    fun `with notifications turned off, a whole Session sends no notification`() = runTest {
        repository.notificationsEnabled.value = false
        val automation = automation()

        runWholeSession(automation)

        assertEquals(emptyList<FakeNotifier.Notice>(), notifier.sent)
    }

    @Test
    fun `a hotspot that was already on sends no notification during the whole Session`() = runTest {
        hotspot.on = true
        val automation = automation()

        runWholeSession(automation)

        assertEquals(emptyList<FakeNotifier.Notice>(), notifier.sent)
    }

    @Test
    fun `a reconnect within the Grace Period sends no notification`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        advanceTimeBy(GRACE_PERIOD / 2)

        automation.onDeviceConnected(CAR.address)

        assertEquals(listOf(TurnedOn), notifier.sent)
    }

    @Test
    fun `the end of a Session after a Release sends no notification`() = runTest {
        val automation = automation()

        runSessionWithRelease(automation)

        assertEquals(listOf(TurnedOn), notifier.sent)
    }

    @Test
    fun `pausing during a Session sends no notification`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        changeSetting { automationEnabled.value = false }

        assertEquals(listOf(TurnedOn), notifier.sent)
    }

    @Test
    fun `turning notifications off during a Session silences the end of the Session`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        repository.notificationsEnabled.value = false
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertEquals(listOf(TurnedOn), notifier.sent)
    }

    @Test
    fun `after a process restart during a Session, turning the Owned Hotspot off sends a notification`() = runTest {
        automation().onDeviceConnected(CAR.address)

        automation().onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertEquals(listOf(TurnedOn, TurnedOff), notifier.sent)
    }

    @Test
    fun `a failure to turn the hotspot on is followed by one more attempt after 5 seconds`() = runTest {
        hotspot.failures = 1
        val automation = automation()

        launch { automation.onDeviceConnected(CAR.address) }
        elapse(RETRY_DELAY - 1.milliseconds)
        val attemptsBefore = hotspot.attempts.size
        elapse(1.milliseconds)

        assertEquals(1, attemptsBefore)
        assertEquals(listOf(Toggle.TurnOn, Toggle.TurnOn), hotspot.attempts)
        assertTrue(hotspot.on)
    }

    @Test
    fun `after two failures to turn the hotspot on, nothing more is attempted in the Session`() = runTest {
        hotspot.failures = 2
        val automation = automation()

        runWholeSession(automation)

        assertEquals(listOf(Toggle.TurnOn, Toggle.TurnOn), hotspot.attempts)
        assertEquals(listOf(TurningOnFailed), notifier.sent)
    }

    @Test
    fun `after two failures to turn the hotspot on, the next Session tries again`() = runTest {
        hotspot.failures = 2
        val automation = automation()
        runWholeSession(automation)

        automation.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `a failure to turn the hotspot off is followed by one more attempt after 5 seconds`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 1

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD + RETRY_DELAY - 1.milliseconds)
        val attemptsBefore = hotspot.attempts.size
        elapse(1.milliseconds)

        assertEquals(2, attemptsBefore)
        assertEquals(listOf(Toggle.TurnOn, Toggle.TurnOff, Toggle.TurnOff), hotspot.attempts)
        assertFalse(hotspot.on)
    }

    @Test
    fun `turning the hotspot off at the second attempt reports no error`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 1

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD + RETRY_DELAY)

        assertEquals(listOf(TurnedOn, TurnedOff), notifier.sent)
    }

    @Test
    fun `after two failures to turn the hotspot off, an error is reported and nothing more is attempted`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 2

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD + RETRY_DELAY + GRACE_PERIOD)

        assertEquals(listOf(Toggle.TurnOn, Toggle.TurnOff, Toggle.TurnOff), hotspot.attempts)
        assertEquals(listOf(TurnedOn, TurningOffFailed), notifier.sent)
    }

    @Test
    fun `no error is shown before anything has failed`() = runTest {
        val automation = automation()

        runWholeSession(automation)

        assertNull(automation.lastFailedToggle.first())
    }

    @Test
    fun `after two failures to turn the hotspot on, the error is shown`() = runTest {
        hotspot.failures = 2
        val automation = automation()

        automation.onDeviceConnected(CAR.address)
        elapse(RETRY_DELAY)

        assertEquals(Toggle.TurnOn, automation.lastFailedToggle.first()?.toggle)
    }

    @Test
    fun `turning the hotspot on at the second attempt reports no error`() = runTest {
        hotspot.failures = 1
        val automation = automation()

        automation.onDeviceConnected(CAR.address)
        elapse(RETRY_DELAY)

        assertNull(automation.lastFailedToggle.first())
        assertEquals(listOf(TurnedOn), notifier.sent)
    }

    @Test
    fun `after two failures to turn the hotspot off, the error is shown`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 2

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD + RETRY_DELAY)

        assertEquals(Toggle.TurnOff, automation.lastFailedToggle.first()?.toggle)
    }

    @Test
    fun `with notifications turned off, an error sends no notification but is still shown`() = runTest {
        repository.notificationsEnabled.value = false
        hotspot.failures = 2
        val automation = automation()

        automation.onDeviceConnected(CAR.address)
        elapse(RETRY_DELAY)

        assertEquals(emptyList<FakeNotifier.Notice>(), notifier.sent)
        assertEquals(Toggle.TurnOn, automation.lastFailedToggle.first()?.toggle)
    }

    @Test
    fun `the error disappears once turning the hotspot on works again`() = runTest {
        hotspot.failures = 2
        val automation = automation()
        runWholeSession(automation)

        automation.onDeviceConnected(CAR.address)

        assertNull(automation.lastFailedToggle.first())
    }

    @Test
    fun `the error notification disappears once turning the hotspot on works again`() = runTest {
        hotspot.failures = 2
        val automation = automation()
        runWholeSession(automation)

        automation.onDeviceConnected(CAR.address)

        assertEquals(listOf(TurningOnFailed, FailureDismissed, TurnedOn), notifier.sent)
    }

    @Test
    fun `with notifications turned off since, the error notification still disappears`() = runTest {
        hotspot.failures = 2
        val automation = automation()
        runWholeSession(automation)
        changeSetting { notificationsEnabled.value = false }

        automation.onDeviceConnected(CAR.address)

        assertEquals(listOf(TurningOnFailed, FailureDismissed), notifier.sent)
    }

    @Test
    fun `the error is still shown after a process restart`() = runTest {
        hotspot.failures = 2
        automation().onDeviceConnected(CAR.address)
        elapse(RETRY_DELAY)

        val restarted = automation()

        assertEquals(Toggle.TurnOn, restarted.lastFailedToggle.first()?.toggle)
    }

    @Test
    fun `pausing before the second attempt to turn the hotspot on leaves it off`() = runTest {
        hotspot.failures = 1
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        changeSetting { automationEnabled.value = false }
        elapse(RETRY_DELAY)

        assertFalse(hotspot.on)
        assertEquals(listOf(Toggle.TurnOn), hotspot.attempts)
    }

    @Test
    fun `the Trigger Device disconnecting before the second attempt to turn the hotspot on does not delay it`() =
        runTest {
            hotspot.failures = 1
            val automation = automation()
            automation.onDeviceConnected(CAR.address)

            automation.onDeviceDisconnected(CAR.address)

            assertTrue(automation.gracePeriodRunning.value)
        }

    @Test
    fun `a hotspot turned on from outside before the second attempt stays on when the Session ends`() = runTest {
        hotspot.failures = 1
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        switchFromOutside(on = true)
        elapse(RETRY_DELAY)
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertTrue(hotspot.on)
        assertEquals(listOf(Toggle.TurnOn), hotspot.attempts)
        assertNull(automation.lastFailedToggle.first())
    }

    @Test
    fun `a hotspot turned off and on again from outside before the second attempt to turn it off stays on`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 1
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        switchFromOutside(on = false)
        switchFromOutside(on = true)
        elapse(RETRY_DELAY)

        assertTrue(hotspot.on)
        assertEquals(listOf(Toggle.TurnOn, Toggle.TurnOff), hotspot.attempts)
    }

    @Test
    fun `a new Session before the second attempt to turn the hotspot off keeps it on`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 1
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        automation.onDeviceConnected(CAR.address)
        elapse(RETRY_DELAY)

        assertTrue(hotspot.on)
    }

    @Test
    fun `the phone is kept awake until the second attempt`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 2
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        val awakeBefore = automation.keepAwake.value
        elapse(RETRY_DELAY)

        assertTrue(awakeBefore)
        assertFalse(automation.keepAwake.value)
    }

    @Test
    fun `after two failures to turn the hotspot on, the error shows why`() = runTest {
        val automation = automation()
        hotspot.failures = 2
        hotspot.failureReason = SwitchFailure.TileNotFound

        automation.onDeviceConnected(CAR.address)
        elapse(RETRY_DELAY)

        assertEquals(FailedToggle(Toggle.TurnOn, SwitchFailure.TileNotFound), automation.lastFailedToggle.first())
    }

    @Test
    fun `after two failures to turn the hotspot off, the error shows why`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 2
        hotspot.failureReason = SwitchFailure.AccessibilityServiceNotRunning

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)
        elapse(RETRY_DELAY)

        assertEquals(
            FailedToggle(Toggle.TurnOff, SwitchFailure.AccessibilityServiceNotRunning),
            automation.lastFailedToggle.first()
        )
    }

    @Test
    fun `the error notification says why turning the hotspot on failed`() = runTest {
        val automation = automation()
        hotspot.failures = 2
        hotspot.failureReason = SwitchFailure.TileNotFound

        automation.onDeviceConnected(CAR.address)
        elapse(RETRY_DELAY)

        assertEquals(listOf(SwitchFailure.TileNotFound), notifier.failureReasons)
    }

    @Test
    fun `a test that cannot find the hotspot tile says so`() = runTest {
        val automation = automation()
        hotspot.failures = 1
        hotspot.failureReason = SwitchFailure.TileNotFound

        automation.startTest()
        elapse(TEST_DELAY)

        assertEquals(HotspotTest.Finished(TestResult.SwitchFailed(SwitchFailure.TileNotFound)), automation.test.value)
    }

    @Test
    fun `connecting the Trigger Device while a prerequisite is missing reports it`() = runTest {
        val automation = automation()
        prerequisites.missing += Prerequisite.AccessibilityService

        automation.onDeviceConnected(CAR.address)

        assertEquals(listOf(PrerequisitesMissing), notifier.sent)
        assertEquals(listOf(setOf(Prerequisite.AccessibilityService)), notifier.missingPrerequisites)
    }

    @Test
    fun `connecting the Trigger Device while a prerequisite is missing starts no Session`() = runTest {
        val automation = automation()
        prerequisites.missing += Prerequisite.BluetoothPermission

        automation.onDeviceConnected(CAR.address)

        assertFalse(hotspot.on)
        assertEquals(AutomationStatus.NoSession, automation.status.value)
    }

    @Test
    fun `with notifications turned off, a missing prerequisite at connect sends no notification`() = runTest {
        val automation = automation()
        prerequisites.missing += Prerequisite.AccessibilityService
        changeSetting { notificationsEnabled.value = false }

        automation.onDeviceConnected(CAR.address)

        assertEquals(emptyList<FakeNotifier.Notice>(), notifier.sent)
    }

    @Test
    fun `once the missing prerequisite is in place, the next connection turns the hotspot on`() = runTest {
        val automation = automation()
        prerequisites.missing += Prerequisite.AccessibilityService
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)

        prerequisites.missing.clear()
        automation.onDeviceConnected(CAR.address)

        assertTrue(hotspot.on)
    }

    @Test
    fun `a test switches the hotspot on and off again after 10 seconds`() = runTest {
        val automation = automation()

        automation.startTest()
        elapse(TEST_DELAY)

        assertEquals(listOf(Toggle.TurnOn, Toggle.TurnOff), hotspot.attempts)
        assertFalse(hotspot.on)
        assertEquals(HotspotTest.Finished(TestResult.Passed), automation.test.value)
    }

    @Test
    fun `a test of a running hotspot turns it off and on again`() = runTest {
        hotspot.on = true
        val automation = automation()

        automation.startTest()
        elapse(TEST_DELAY)

        assertEquals(listOf(Toggle.TurnOff, Toggle.TurnOn), hotspot.attempts)
        assertTrue(hotspot.on)
    }

    @Test
    fun `a test waits 10 seconds before it switches the hotspot`() = runTest {
        val automation = automation()

        automation.startTest()
        elapse(TEST_DELAY - 1.milliseconds)

        assertEquals(emptyList<Toggle>(), hotspot.attempts)
        assertEquals(HotspotTest.Waiting, automation.test.value)
    }

    @Test
    fun `a test that cannot switch the hotspot fails and leaves it as it was`() = runTest {
        val automation = automation()
        hotspot.failures = 1

        automation.startTest()
        elapse(TEST_DELAY)

        assertFalse(hotspot.on)
        assertEquals(HotspotTest.Finished(TestResult.SwitchFailed(SwitchFailure.NoResponse)), automation.test.value)
    }

    @Test
    fun `a test that cannot switch the hotspot back fails`() = runTest {
        val automation = automation()
        hotspot.whileTurningOn = { hotspot.failures = 1 }

        automation.startTest()
        elapse(TEST_DELAY)

        assertEquals(HotspotTest.Finished(TestResult.RestoreFailed(SwitchFailure.NoResponse)), automation.test.value)
    }

    @Test
    fun `a test sends no notification`() = runTest {
        val automation = automation()

        automation.startTest()
        elapse(TEST_DELAY)

        assertEquals(emptyList<FakeNotifier.Notice>(), notifier.sent)
    }

    @Test
    fun `a hotspot that a test could not turn off again stays on when the next Session ends`() = runTest {
        val automation = automation()
        hotspot.whileTurningOn = { hotspot.failures = 1 }
        automation.startTest()
        elapse(TEST_DELAY)
        hotspot.whileTurningOn = {}

        runWholeSession(automation)

        assertTrue(hotspot.on)
    }

    @Test
    fun `no test runs during a Session`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)

        automation.startTest()
        elapse(TEST_DELAY)

        assertEquals(listOf(Toggle.TurnOn), hotspot.attempts)
        assertEquals(HotspotTest.None, automation.test.value)
    }

    @Test
    fun `no test runs while a prerequisite is missing`() = runTest {
        val automation = automation()
        prerequisites.missing += Prerequisite.BluetoothPermission

        automation.startTest()
        elapse(TEST_DELAY)

        assertEquals(emptyList<Toggle>(), hotspot.attempts)
        assertEquals(HotspotTest.None, automation.test.value)
    }

    @Test
    fun `the Trigger Device connecting while a test waits starts the Session and cancels the test`() = runTest {
        val automation = automation()
        automation.startTest()
        elapse(TEST_DELAY / 2)

        automation.onDeviceConnected(CAR.address)
        elapse(TEST_DELAY)

        assertEquals(listOf(Toggle.TurnOn), hotspot.attempts)
        assertEquals(AutomationStatus.InSession, automation.status.value)
        assertEquals(HotspotTest.Finished(TestResult.Cancelled), automation.test.value)
    }

    @Test
    fun `the Trigger Device connecting while a test runs starts the Session once the hotspot is restored`() = runTest {
        val automation = automation()
        automation.startTest()
        connectWhileTestRuns(automation)

        // The test switches twice, then the Session once.
        elapse(TEST_DELAY + SWITCH_DURATION * 3)

        assertEquals(listOf(Toggle.TurnOn, Toggle.TurnOff, Toggle.TurnOn), hotspot.attempts)
        assertEquals(HotspotTest.Finished(TestResult.Passed), automation.test.value)
        assertEquals(AutomationStatus.InSession, automation.status.value)
    }

    @Test
    fun `the hotspot turned on by a Session that waited for a test turns off when the Session ends`() = runTest {
        val automation = automation()
        automation.startTest()
        connectWhileTestRuns(automation)
        elapse(TEST_DELAY + SWITCH_DURATION * 3)

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD + SWITCH_DURATION)

        assertFalse(hotspot.on)
    }

    @Test
    fun `the phone is kept awake while a test waits`() = runTest {
        val automation = automation()

        automation.startTest()
        runCurrent()
        val awakeBefore = automation.keepAwake.value
        elapse(TEST_DELAY)

        assertTrue(awakeBefore)
        assertFalse(automation.keepAwake.value)
    }

    @Test
    fun `a Session that ends through the Grace Period is recorded with its times and Trigger Device`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        advanceTimeBy(25.minutes)

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        val end = FakePhoneClock.START + 25.minutes + GRACE_PERIOD
        assertEquals(
            listOf(EndedSession(FakePhoneClock.START, end, CAR, SessionOutcome.TurnedOn)),
            history.sessions.value
        )
    }

    @Test
    fun `a Session with a hotspot that was already on is recorded as such`() = runTest {
        hotspot.on = true
        val automation = automation()

        runWholeSession(automation)

        assertEquals(listOf(SessionOutcome.AlreadyOn), recordedOutcomes())
    }

    @Test
    fun `a Session whose two attempts to turn the hotspot on fail is recorded with the last reason`() = runTest {
        val automation = automation()
        hotspot.failures = 2
        automation.onDeviceConnected(CAR.address)
        hotspot.failureReason = SwitchFailure.TileNotFound
        elapse(RETRY_DELAY)

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertEquals(listOf(SessionOutcome.TurningOnFailed(SwitchFailure.TileNotFound)), recordedOutcomes())
    }

    @Test
    fun `a Session that ends before the second attempt to turn the hotspot on is recorded as failed`() = runTest {
        val automation = automation()
        hotspot.failures = 1
        hotspot.failureReason = SwitchFailure.AccessibilityServiceNotRunning
        automation.onDeviceConnected(CAR.address)

        changeSetting { automationEnabled.value = false }

        assertEquals(
            listOf(SessionOutcome.TurningOnFailed(SwitchFailure.AccessibilityServiceNotRunning)),
            recordedOutcomes()
        )
    }

    @Test
    fun `a Session that turns the hotspot on at the second attempt is recorded as turned on`() = runTest {
        val automation = automation()
        hotspot.failures = 1
        automation.onDeviceConnected(CAR.address)
        elapse(RETRY_DELAY)

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertEquals(listOf(SessionOutcome.TurnedOn), recordedOutcomes())
    }

    @Test
    fun `a hotspot turned on from outside before the second attempt is recorded as already on`() = runTest {
        val automation = automation()
        hotspot.failures = 1
        automation.onDeviceConnected(CAR.address)
        switchFromOutside(on = true)
        elapse(RETRY_DELAY)

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertEquals(listOf(SessionOutcome.AlreadyOn), recordedOutcomes())
    }

    @Test
    fun `a Session whose Owned Hotspot cannot be turned off changes to failed once the second attempt fails`() =
        runTest {
            val automation = automation()
            automation.onDeviceConnected(CAR.address)
            hotspot.failures = 2

            automation.onDeviceDisconnected(CAR.address)
            elapse(GRACE_PERIOD)
            val before = history.sessions.value.single()
            elapse(RETRY_DELAY)

            assertEquals(SessionOutcome.TurnedOn, before.outcome)
            assertEquals(
                listOf(before.copy(outcome = SessionOutcome.TurningOffFailed(SwitchFailure.NoResponse))),
                history.sessions.value
            )
        }

    @Test
    fun `a Session whose Owned Hotspot turns off at the second attempt stays recorded as turned on`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 1

        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD + RETRY_DELAY)

        assertEquals(listOf(SessionOutcome.TurnedOn), recordedOutcomes())
    }

    @Test
    fun `a Session after a phone restart is recorded when the process starts again`() = runTest {
        automation().onDeviceConnected(CAR.address)
        stopProcess()
        advanceTimeBy(10.minutes)
        clock().restartPhone()

        automation()
        runCurrent()

        assertEquals(
            listOf(
                EndedSession(FakePhoneClock.START, FakePhoneClock.START + 10.minutes, CAR, SessionOutcome.TurnedOn)
            ),
            history.sessions.value
        )
    }

    @Test
    fun `a Session that ends by pausing is recorded at that moment`() = runTest {
        automation().onDeviceConnected(CAR.address)
        advanceTimeBy(10.minutes)

        changeSetting { automationEnabled.value = false }

        assertEquals(
            listOf(
                EndedSession(FakePhoneClock.START, FakePhoneClock.START + 10.minutes, CAR, SessionOutcome.TurnedOn)
            ),
            history.sessions.value
        )
    }

    @Test
    fun `a Session that ends by choosing a different Trigger Device is recorded with the old one`() = runTest {
        automation().onDeviceConnected(CAR.address)
        advanceTimeBy(10.minutes)

        changeSetting { triggerDevice.value = HEADPHONES }

        assertEquals(
            listOf(
                EndedSession(FakePhoneClock.START, FakePhoneClock.START + 10.minutes, CAR, SessionOutcome.TurnedOn)
            ),
            history.sessions.value
        )
    }

    @Test
    fun `a Session keeps its start and outcome through a process restart`() = runTest {
        automation().onDeviceConnected(CAR.address)
        advanceTimeBy(10.minutes)

        automation().onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        val end = FakePhoneClock.START + 10.minutes + GRACE_PERIOD
        assertEquals(
            listOf(EndedSession(FakePhoneClock.START, end, CAR, SessionOutcome.TurnedOn)),
            history.sessions.value
        )
    }

    @Test
    fun `a Session with a Release stays recorded as turned on`() = runTest {
        runSessionWithRelease(automation())

        assertEquals(listOf(SessionOutcome.TurnedOn), recordedOutcomes())
    }

    @Test
    fun `if the process dies between recording a Session and removing it, there is only one entry`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        val running = repository.session.value
        elapse(GRACE_PERIOD)
        val recorded = history.sessions.value
        stopProcess()
        repository.session.value = running

        automation()
        elapse(1.minutes)

        assertNull(repository.session.value)
        assertEquals(1, recorded.size)
        assertEquals(recorded, history.sessions.value)
    }

    @Test
    fun `every Session has its own entry, the newest first`() = runTest {
        val automation = automation()
        runWholeSession(automation)
        hotspot.on = true
        runWholeSession(automation)

        assertEquals(listOf(SessionOutcome.AlreadyOn, SessionOutcome.TurnedOn), recordedOutcomes())
    }

    @Test
    fun `a running Session is not recorded yet`() = runTest {
        automation().onDeviceConnected(CAR.address)
        elapse(10.minutes)

        assertEquals(emptyList<EndedSession>(), history.sessions.value)
    }

    @Test
    fun `a Session that runs while the history is cleared is still recorded when it ends`() = runTest {
        val automation = automation()
        runWholeSession(automation)
        val start = FakePhoneClock.START + testScheduler.currentTime.milliseconds
        automation.onDeviceConnected(CAR.address)

        history.clear()
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        assertEquals(
            listOf(EndedSession(start, start + GRACE_PERIOD, CAR, SessionOutcome.TurnedOn)),
            history.sessions.value
        )
    }

    @Test
    fun `a Session cleared before the second attempt to turn the hotspot off does not come back`() = runTest {
        val automation = automation()
        automation.onDeviceConnected(CAR.address)
        hotspot.failures = 2
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)

        history.clear()
        elapse(RETRY_DELAY)

        assertEquals(emptyList<EndedSession>(), history.sessions.value)
    }

    @Test
    fun `a Test is not recorded`() = runTest {
        automation().startTest()
        elapse(TEST_DELAY)

        assertEquals(emptyList<EndedSession>(), history.sessions.value)
    }

    @Test
    fun `a drive while the Automation is paused is not recorded`() = runTest {
        repository.automationEnabled.value = false

        runWholeSession(automation())

        assertEquals(emptyList<EndedSession>(), history.sessions.value)
    }

    @Test
    fun `a drive while a prerequisite is missing is not recorded`() = runTest {
        prerequisites.missing += Prerequisite.AccessibilityService

        runWholeSession(automation())

        assertEquals(emptyList<EndedSession>(), history.sessions.value)
    }

    @Test
    fun `a Session without a start time ends without being recorded, even if turning the hotspot off fails`() =
        runTest {
            automation().onDeviceConnected(CAR.address)
            stopProcess()
            repository.session.value = repository.session.value?.copy(startedAt = null, outcome = null)
            hotspot.failures = 2

            automation().onDeviceDisconnected(CAR.address)
            elapse(GRACE_PERIOD + RETRY_DELAY)

            assertNull(repository.session.value)
            assertEquals(emptyList<EndedSession>(), history.sessions.value)
        }

    /** The app process dies; a later [automation] starts it again. */
    private fun stopProcess() {
        process?.cancel()
        process = null
    }

    /**
     * Starts the app process anew, as Android may do at any time: the previous [HotspotAutomation]
     * stops, and a new one takes over with the same hotspot, repository and clock.
     */
    private fun TestScope.automation(): HotspotAutomation {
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

    private fun recordedOutcomes() = history.sessions.value.map(EndedSession::outcome)

    private fun TestScope.clock() = clock ?: FakePhoneClock(testScheduler).also { clock = it }

    /** Changes a setting on the screen, and lets the Automation notice it. */
    private fun TestScope.changeSetting(change: FakeDeviceRepository.() -> Unit) {
        repository.change()
        runCurrent()
    }

    /** The Trigger Device connects, disconnects, and stays disconnected for the whole Grace Period. */
    private suspend fun TestScope.runWholeSession(automation: HotspotAutomation) {
        automation.onDeviceConnected(CAR.address)
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)
    }

    /** Like [runWholeSession], but someone else turns the hotspot off during the Session. */
    private suspend fun TestScope.runSessionWithRelease(automation: HotspotAutomation) {
        automation.onDeviceConnected(CAR.address)
        switchFromOutside(on = false)
        automation.onDeviceDisconnected(CAR.address)
        elapse(GRACE_PERIOD)
    }

    /** Someone other than the Automation, such as the user or Android, switches the hotspot. */
    private fun TestScope.switchFromOutside(on: Boolean) {
        hotspot.on = on
        runCurrent()
    }

    /**
     * The Trigger Device connects once the test has switched the hotspot on, while it takes [SWITCH_DURATION]
     * to switch it back off.
     */
    private fun TestScope.connectWhileTestRuns(automation: HotspotAutomation) {
        hotspot.switchDuration = SWITCH_DURATION
        hotspot.whileTurningOn = {
            hotspot.whileTurningOn = {}
            backgroundScope.launch { automation.onDeviceConnected(CAR.address) }
        }
    }

    /** Lets [duration] pass and runs what is due at its end. */
    private fun TestScope.elapse(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    private companion object {
        val GRACE_PERIOD = 30.seconds
        val RETRY_DELAY = 5.seconds
        val TEST_DELAY = 10.seconds
        val SWITCH_DURATION = 1.seconds
        val CAR = Device("00:00:00:00:00:01", "Car")
        val HEADPHONES = Device("00:00:00:00:00:02", "Headphones")
    }
}
