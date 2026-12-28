package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.data.Toggle
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.FailureDismissed
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurnedOff
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurnedOn
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurningOffFailed
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurningOnFailed
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The second attempt after a failure to switch the hotspot, and the error after that. */
class HotspotAutomationFailureTest : HotspotAutomationFixture() {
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
}
