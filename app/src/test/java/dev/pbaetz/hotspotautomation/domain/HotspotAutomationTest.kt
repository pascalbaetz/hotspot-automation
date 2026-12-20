package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotAutomationTest {
    private val hotspot = FakeHotspotController()
    private val repository = FakeDeviceRepository().apply { triggerDevice.value = CAR }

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

    private fun TestScope.automation() = HotspotAutomation(hotspot, repository, backgroundScope)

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

    /** Lets [duration] pass and runs what is due at its end. */
    private fun TestScope.elapse(duration: Duration) {
        advanceTimeBy(duration)
        runCurrent()
    }

    private companion object {
        val GRACE_PERIOD = 30.seconds
        val CAR = Device("00:00:00:00:00:01", "Car")
        val HEADPHONES = Device("00:00:00:00:00:02", "Headphones")
    }
}
