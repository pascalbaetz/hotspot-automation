package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.EndedSession
import dev.pbaetz.hotspotautomation.data.SessionOutcome
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What [HotspotAutomation] records in the Session History. */
class SessionRecordingTest : HotspotAutomationFixture() {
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
}
