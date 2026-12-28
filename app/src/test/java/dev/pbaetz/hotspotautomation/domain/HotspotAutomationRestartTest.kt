package dev.pbaetz.hotspotautomation.domain

import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What stays the same when the app process or the phone restarts, and what changes meanwhile. */
class HotspotAutomationRestartTest : HotspotAutomationFixture() {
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
}
