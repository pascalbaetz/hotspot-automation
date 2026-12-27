package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurnedOff
import dev.pbaetz.hotspotautomation.domain.FakeNotifier.Notice.TurnedOn
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Notifications about turning the hotspot on and off. */
class HotspotAutomationNotificationTest : HotspotAutomationFixture() {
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
}
