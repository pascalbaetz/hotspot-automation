package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.PrerequisitesMissing
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** How the hotspot follows Sessions, changes from outside, the settings and missing Prerequisites. */
class HotspotAutomationTest : HotspotAutomationFixture() {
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
}
