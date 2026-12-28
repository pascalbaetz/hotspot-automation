package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.data.Toggle
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Test, which the user starts to check whether the app can switch the hotspot. */
class HotspotTestTest : HotspotAutomationFixture() {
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
}
