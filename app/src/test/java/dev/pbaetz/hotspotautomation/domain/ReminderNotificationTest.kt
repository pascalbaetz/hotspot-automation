package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.PeriodUnit
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** When a Reminder notifies at a time of day, and when its notification goes away. */
class ReminderNotificationTest : RemindersFixture() {
    @Test
    fun `an open Reminder notifies once a day at its time in the last days of the Period`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 2, moment = timeOfDay("18:00"))

        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-30T18:00", "Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `a Reminder that is done does not notify until the next Period's window`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month, windowDays = 1)

        reminders.runUntil("2027-02-28T23:59")

        assertEquals(listOf("Charge at 2027-02-28T18:00"), notifier.sent)
    }

    @Test
    fun `a missed Period lapses without further notifications`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 1)

        reminders.runUntil("2027-02-27T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `while it is turned off, a Reminder does not notify`() = runTest {
        val reminders = reminders(at = "2027-01-30T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 2)

        reminders.setEnabled(idOf(CHARGE), false)
        reminders.runUntil("2027-01-31T09:00")
        assertEquals(emptyList<String>(), notifier.sent)

        reminders.setEnabled(idOf(CHARGE), true)
        reminders.runUntil("2027-01-31T23:59")
        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `without a Reminder that is turned on, no alarm is set`() = runTest {
        val reminders = reminders(at = "2027-01-30T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        reminders.add(TYRES, PeriodUnit.Year)

        reminders.setEnabled(idOf(CHARGE), false)
        reminders.delete(idOf(TYRES))

        assertEquals(null, alarm.time)
    }

    @Test
    fun `the notification goes away when the Reminder is done, turned off or deleted`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        listOf("A", "B", "C", "D").forEach { reminders.add(it, PeriodUnit.Month) }
        reminders.runUntil("2027-01-31T18:00")
        assertEquals(listOf("A", "B", "C", "D"), notifier.visible.toList())

        reminders.markAsDone(idOf("A"))
        reminders.setEnabled(idOf("B"), false)
        reminders.delete(idOf("C"))

        assertEquals(listOf("D"), notifier.visible.toList())
    }

    @Test
    fun `the notification stays until its Period ends`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 1)

        reminders.runUntil("2027-01-31T23:59")
        assertEquals(listOf(CHARGE), notifier.visible.toList())

        reminders.runUntil("2027-02-01T00:00")
        assertEquals(emptyList<String>(), notifier.visible.toList())
    }

    @Test
    fun `done on the notification marks the Reminder as done`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        reminders.runUntil("2027-01-31T20:00")
        val notification = notifier.notificationAbout(CHARGE)

        restartProcess().tapDone(notification)

        assertEquals(listOf("Charge: done, last done 2027-01-31"), reminders.shown())
        assertEquals(emptyList<String>(), notifier.visible.toList())
    }

    @Test
    fun `done on a notification that Android has not removed in time does not count for the new Period`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        reminders.runUntil("2027-01-31T20:00")
        val notification = notifier.notificationAbout(CHARGE)
        // The alarm at midnight is late.
        passTimeUntil("2027-02-01T00:05")

        reminders.tapDone(notification)

        assertEquals(listOf("Charge: open, never done"), reminders.shown())
        assertEquals(emptyList<String>(), notifier.visible.toList())
    }

    @Test
    fun `done on an old notification does not count for a new Period that has notified meanwhile`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 31)
        reminders.runUntil("2027-01-31T20:00")
        val old = notifier.notificationAbout(CHARGE)
        alarm.cancel()
        passTimeUntil("2027-02-01T18:05")

        // The tap starts the process, which refreshes first.
        val restarted = restartProcess()
        restarted.refresh()
        val new = notifier.notificationAbout(CHARGE)
        restarted.tapDone(old)
        assertEquals(listOf("Charge: open, never done"), restarted.shown())
        assertEquals(listOf(CHARGE), notifier.visible.toList())

        restarted.tapDone(new)
        assertEquals(listOf("Charge: done, last done 2027-02-01"), restarted.shown())
    }

    @Test
    fun `if the phone was off at the set time, the notification comes later on the same day`() = runTest {
        reminders(at = "2027-01-30T09:00").add(CHARGE, PeriodUnit.Month, windowDays = 2)
        alarm.cancel()
        passTimeUntil("2027-01-30T21:30")

        val reminders = restartProcess()
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-30T21:30", "Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `if the phone was off for the rest of the day, that notification is dropped`() = runTest {
        reminders(at = "2027-01-30T09:00").add(CHARGE, PeriodUnit.Month, windowDays = 2)
        alarm.cancel()
        passTimeUntil("2027-01-31T00:10")

        val reminders = restartProcess()
        reminders.refresh()
        assertEquals(emptyList<String>(), notifier.sent)

        reminders.runUntil("2027-01-31T23:59")
        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `there is only one notification a day, whatever the user changes`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        reminders.runUntil("2027-01-31T18:00")
        val id = idOf(CHARGE)

        reminders.markAsDone(id)
        reminders.undoMarkingAsDone(id)
        reminders.setEnabled(id, false)
        reminders.setEnabled(id, true)
        reminders.edit(id, CHARGE, PeriodUnit.Week, moment = timeOfDay("20:00"))
        restartProcess().refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `a notification that Android blocks comes once it is allowed on the same day`() = runTest {
        notifier.blocked = true
        val reminders = reminders(at = "2027-01-30T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 2)
        reminders.runUntil("2027-01-30T19:00")

        notifier.blocked = false
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-30T19:00", "Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `changing the time of day moves the notification`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, moment = timeOfDay("18:00"))

        reminders.edit(idOf(CHARGE), CHARGE, PeriodUnit.Month, moment = timeOfDay("12:15"))
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T12:15"), notifier.sent)
    }

    @Test
    fun `a time that has already passed when the user changes something counts from the next day`() = runTest {
        val reminders = reminders(at = "2027-01-28T09:00")
        reminders.add("Added", PeriodUnit.Month, moment = timeOfDay("08:00"))
        reminders.add("Moved", PeriodUnit.Month, moment = timeOfDay("18:00"))
        reminders.edit(idOf("Moved"), "Moved", PeriodUnit.Month, moment = timeOfDay("08:00"))
        reminders.add("Turned on", PeriodUnit.Month, moment = timeOfDay("10:00"))
        reminders.setEnabled(idOf("Turned on"), false)
        reminders.addDone("Undone", PeriodUnit.Month, moment = timeOfDay("10:00"))
        reminders.runUntil("2027-01-28T11:00")
        reminders.setEnabled(idOf("Turned on"), true)
        reminders.undoMarkingAsDone(idOf("Undone"))

        reminders.runUntil("2027-01-28T23:59")
        assertEquals(emptyList<String>(), notifier.sent)

        reminders.runUntil("2027-01-29T23:59")
        assertEquals(
            listOf(
                "Added at 2027-01-29T08:00",
                "Moved at 2027-01-29T08:00",
                "Turned on at 2027-01-29T10:00",
                "Undone at 2027-01-29T10:00"
            ),
            notifier.sent
        )
    }

    @Test
    fun `a change while the alarm is late does not cost the notification`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        passTimeUntil("2027-01-31T18:10")

        reminders.edit(idOf(CHARGE), "Charge to 100%", PeriodUnit.Month)

        assertEquals(listOf("Charge to 100% at 2027-01-31T18:10"), notifier.sent)
    }
}
