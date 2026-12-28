package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Moment
import dev.pbaetz.hotspotautomation.data.PeriodUnit
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reminders for getting in and out, which follow the Trigger Device. */
class ReminderDriveTest : RemindersFixture() {
    @Test
    fun `without a drive, getting in and out notify at 18 on the last day only`() = runTest {
        val reminders = reminders(at = "2027-01-28T09:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("In at 2027-01-31T18:00", "Out at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `getting in notifies when the Trigger Device connects`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)
        reminders.add("At a time", PeriodUnit.Month, moment = timeOfDay("18:00"))

        reminders.onDeviceConnected(CAR.address)

        assertEquals(listOf("In at 2027-01-30T08:00"), notifier.sent)
    }

    @Test
    fun `other Bluetooth devices have no effect`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.onDeviceConnected(HEADPHONES.address)
        reminders.onDeviceDisconnected(HEADPHONES.address)
        advanceTimeBy(1.minutes)
        assertEquals(emptyList<String>(), notifier.sent)

        deviceRepository.triggerDevice.value = null
        reminders.onDeviceConnected(CAR.address)
        assertEquals(emptyList<String>(), notifier.sent)
    }

    @Test
    fun `getting out notifies once the Trigger Device has been disconnected for 30 seconds`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(30.seconds)
        assertEquals(emptyList<String>(), notifier.sent)

        runCurrent()
        assertEquals(listOf("Out at 2027-01-30T08:00:30"), notifier.sent)
    }

    @Test
    fun `a reconnect within 30 seconds does not count as getting out`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(29.seconds)
        reminders.onDeviceConnected(CAR.address)
        advanceTimeBy(1.minutes)
        assertEquals(emptyList<String>(), notifier.sent)

        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(31.seconds)
        assertEquals(listOf("Out at 2027-01-30T08:01:59"), notifier.sent)
    }

    @Test
    fun `a reconnect within 30 seconds counts as getting in, but still only once a day`() = runTest {
        val reminders = reminders(at = "2027-01-30T23:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.onDeviceConnected(CAR.address)

        passTimeUntil("2027-01-30T23:30")
        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(20.seconds)
        reminders.onDeviceConnected(CAR.address)
        assertEquals(listOf("In at 2027-01-30T23:00"), notifier.sent)

        passTimeUntil("2027-01-30T23:59:50")
        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(20.seconds)
        reminders.onDeviceConnected(CAR.address)
        assertEquals(listOf("In at 2027-01-30T23:00", "In at 2027-01-31T00:00:10"), notifier.sent)
    }

    @Test
    fun `a second disconnect does not restart the 30 seconds`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(20.seconds)
        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(1.minutes)

        assertEquals(listOf("Out at 2027-01-30T08:00:30"), notifier.sent)
    }

    @Test
    fun `if the phone slept through the 30 seconds, a connect counts as getting out and in again`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.onDeviceDisconnected(CAR.address)
        passTimeUntil("2027-01-30T17:00")
        reminders.onDeviceConnected(CAR.address)

        assertEquals(listOf("In at 2027-01-30T17:00", "Out at 2027-01-30T17:00"), notifier.sent.sorted())
    }

    @Test
    fun `only the Trigger Device that is active after the 30 seconds counts`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.onDeviceDisconnected(CAR.address)
        deviceRepository.triggerDevice.value = HEADPHONES
        advanceTimeBy(10.seconds)
        reminders.onDeviceConnected(HEADPHONES.address)
        advanceTimeBy(1.minutes)

        assertEquals(listOf("In at 2027-01-30T08:00:10"), notifier.sent)
    }

    @Test
    fun `the phone has to stay awake until getting out has notified`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)
        assertFalse(reminders.keepAwake.value)

        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(30.seconds)
        assertTrue(reminders.keepAwake.value)

        runCurrent()
        assertEquals(1, notifier.sent.size)
        assertFalse(reminders.keepAwake.value)
    }

    @Test
    fun `a time that has passed when the user changes something does not silence getting in and out`() = runTest {
        val reminders = reminders(at = "2027-01-31T19:00")
        reminders.add("Added", PeriodUnit.Month, moment = Moment.GettingOut)
        reminders.addDone("Undone", PeriodUnit.Month, moment = Moment.GettingOut)
        reminders.undoMarkingAsDone(idOf("Undone"))
        reminders.add("Turned on", PeriodUnit.Month, moment = Moment.GettingOut)
        reminders.setEnabled(idOf("Turned on"), false)
        reminders.setEnabled(idOf("Turned on"), true)
        reminders.add("Moved", PeriodUnit.Month, moment = timeOfDay("08:00"))
        reminders.edit(idOf("Moved"), "Moved", PeriodUnit.Month, moment = Moment.GettingOut)
        assertEquals(emptyList<String>(), notifier.sent)

        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(31.seconds)

        assertEquals(
            listOf("Added", "Undone", "Turned on", "Moved").map { "$it at 2027-01-31T19:00:30" },
            notifier.sent
        )
    }

    @Test
    fun `a time of day that had passed does not cost the notification at 18 on the last day`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, moment = timeOfDay("08:00"))
        reminders.edit(idOf(CHARGE), CHARGE, PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `after moving a time that had passed to later on the same day, it still notifies then`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, moment = timeOfDay("08:00"))
        reminders.edit(idOf(CHARGE), CHARGE, PeriodUnit.Month, moment = timeOfDay("20:00"))

        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T20:00"), notifier.sent)
    }

    @Test
    fun `a second drive on the same day brings no second notification, a drive on the next day does`() = runTest {
        val reminders = reminders(at = "2027-01-26T08:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.drive(from = "2027-01-26T08:00", to = "2027-01-26T09:00")
        restartProcess().drive(from = "2027-01-26T17:00", to = "2027-01-26T18:00")
        restartProcess().drive(from = "2027-01-27T08:00", to = "2027-01-27T09:00")

        assertEquals(
            listOf(
                "In at 2027-01-26T08:00",
                "Out at 2027-01-26T09:00:30",
                "In at 2027-01-27T08:00",
                "Out at 2027-01-27T09:00:30"
            ),
            notifier.sent
        )
    }

    @Test
    fun `a drive before the Reminder Window, or with the Reminder done or turned off, does not notify`() = runTest {
        val reminders = reminders(at = "2027-01-29T08:00")
        reminders.add("Later", PeriodUnit.Month, windowDays = 2, moment = Moment.GettingIn)
        reminders.addDone("Done", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Off", PeriodUnit.Month, moment = Moment.GettingOut)
        reminders.setEnabled(idOf("Off"), false)

        reminders.drive(from = "2027-01-29T08:00", to = "2027-01-29T09:00")
        assertEquals(emptyList<String>(), notifier.sent)

        reminders.drive(from = "2027-01-30T08:00", to = "2027-01-30T09:00")
        assertEquals(listOf("Later at 2027-01-30T08:00"), notifier.sent)
    }

    @Test
    fun `a Reminder that a drive has notified about on the last day does not notify at 18`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.drive(from = "2027-01-30T23:30", to = "2027-01-31T00:30")
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(
            listOf("In at 2027-01-30T23:30", "Out at 2027-01-31T00:30:30", "In at 2027-01-31T18:00"),
            notifier.sent
        )
    }

    @Test
    fun `if the phone was off at 18 on the last day, the notification comes later on that day only`() = runTest {
        reminders(at = "2027-01-31T09:00").add(CHARGE, PeriodUnit.Month, moment = Moment.GettingOut)
        alarm.cancel()
        passTimeUntil("2027-01-31T21:30")
        restartProcess().refresh()
        assertEquals(listOf("Charge at 2027-01-31T21:30"), notifier.sent)

        notifier.sent.clear()
        alarm.cancel()
        passTimeUntil("2027-03-01T00:10")
        restartProcess().refresh()
        assertEquals(emptyList<String>(), notifier.sent)
    }

    @Test
    fun `getting in and out also notify while the Automation is paused`() = runTest {
        deviceRepository.automationEnabled.value = false
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", PeriodUnit.Month, moment = Moment.GettingIn)
        reminders.add("Out", PeriodUnit.Month, moment = Moment.GettingOut)

        reminders.drive(from = "2027-01-30T08:00", to = "2027-01-30T09:00")

        assertEquals(listOf("In at 2027-01-30T08:00", "Out at 2027-01-30T09:00:30"), notifier.sent)
    }

    @Test
    fun `getting out that Android blocks notifies at 18 on the last day once it is allowed`() = runTest {
        notifier.blocked = true
        val reminders = reminders(at = "2027-01-31T08:00")
        reminders.add(CHARGE, PeriodUnit.Month, moment = Moment.GettingOut)
        reminders.drive(from = "2027-01-31T08:00", to = "2027-01-31T09:00")

        notifier.blocked = false
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }
}
