package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.FakeDeviceRepository
import dev.pbaetz.hotspotautomation.data.FakeReminderRepository
import dev.pbaetz.hotspotautomation.data.Moment
import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemindersTest {
    private val repository = FakeReminderRepository()
    private val deviceRepository = FakeDeviceRepository().apply { triggerDevice.value = CAR }
    private val calendar = FakePhoneCalendar()
    private var clock: FakePhoneClock? = null
    private lateinit var scope: CoroutineScope
    private val alarm = FakeReminderAlarm()
    private val notifier = FakeReminderNotifier(::localTime)

    @Test
    fun `a new Reminder is open and was never done`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")

        reminders.add(CHARGE, Period.Month)

        assertEquals(listOf("Charge: open, never done"), reminders.shown())
    }

    @Test
    fun `a Reminder marked as done is done and shows the date`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add(CHARGE, Period.Month)

        reminders.markAsDone(idOf(CHARGE))

        assertEquals(listOf("Charge: done, last done 2026-12-27"), reminders.shown())
    }

    @Test
    fun `a monthly Reminder is open again on the first day of the next month`() = runTest {
        val reminders = reminders(at = "2028-02-01T00:00")
        reminders.addDone(CHARGE, Period.Month)

        // A leap year
        passTimeUntil("2028-02-29T23:59")
        assertEquals(listOf("Charge: done, last done 2028-02-01"), reminders.shown())

        passTimeUntil("2028-03-01T00:00")
        assertEquals(listOf("Charge: open, last done 2028-02-01"), reminders.shown())
    }

    @Test
    fun `a yearly Reminder is open again on the first day of the next year`() = runTest {
        val reminders = reminders(at = "2027-03-10T12:00")
        reminders.addDone(CHARGE, Period.Year)

        passTimeUntil("2027-12-31T23:59")
        assertEquals(listOf("Charge: done, last done 2027-03-10"), reminders.shown())

        passTimeUntil("2028-01-01T00:00")
        assertEquals(listOf("Charge: open, last done 2027-03-10"), reminders.shown())
    }

    @Test
    fun `a weekly Reminder stays done in a week across the turn of the year`() = runTest {
        // A Monday
        val reminders = reminders(at = "2026-12-28T12:00")
        reminders.addDone(CHARGE, Period.Week)

        passTimeUntil("2027-01-03T23:59")
        assertEquals(listOf("Charge: done, last done 2026-12-28"), reminders.shown())

        passTimeUntil("2027-01-04T00:00")
        assertEquals(listOf("Charge: open, last done 2026-12-28"), reminders.shown())
    }

    @Test
    fun `the week begins on the first day of the week of the phone's region`() = runTest {
        calendar.firstDayOfWeek = DayOfWeek.SUNDAY
        // A Saturday
        val reminders = reminders(at = "2027-01-02T12:00")
        reminders.addDone(CHARGE, Period.Week)

        passTimeUntil("2027-01-03T00:00")

        assertEquals(listOf("Charge: open, last done 2027-01-02"), reminders.shown())
    }

    @Test
    fun `undoing restores that a Reminder was never done`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.addDone(CHARGE, Period.Month)

        reminders.undoMarkingAsDone(idOf(CHARGE))

        assertEquals(listOf("Charge: open, never done"), reminders.shown())
    }

    @Test
    fun `undoing restores the previous date, also later in the Period`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, Period.Month)
        passTimeUntil("2027-02-03T09:00")
        reminders.markAsDone(idOf(CHARGE))

        passTimeUntil("2027-02-28T23:59")
        reminders.undoMarkingAsDone(idOf(CHARGE))

        assertEquals(listOf("Charge: open, last done 2027-01-15"), reminders.shown())
    }

    @Test
    fun `once the next Period has begun, there is nothing left to undo`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, Period.Month)
        passTimeUntil("2027-02-01T00:00")

        reminders.undoMarkingAsDone(idOf(CHARGE))

        assertEquals(listOf("Charge: open, last done 2027-01-15"), reminders.shown())
    }

    @Test
    fun `marking a Reminder as done again in the same Period keeps the date and what undoing restores`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, Period.Month)
        passTimeUntil("2027-02-03T09:00")
        reminders.markAsDone(idOf(CHARGE))
        passTimeUntil("2027-02-04T09:00")

        reminders.markAsDone(idOf(CHARGE))
        assertEquals(listOf("Charge: done, last done 2027-02-03"), reminders.shown())

        reminders.undoMarkingAsDone(idOf(CHARGE))
        assertEquals(listOf("Charge: open, last done 2027-01-15"), reminders.shown())
    }

    @Test
    fun `editing a Reminder changes its name and keeps the dates`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, Period.Month)
        passTimeUntil("2027-02-03T09:00")
        reminders.markAsDone(idOf(CHARGE))

        reminders.edit(idOf(CHARGE), "Charge to 100%", Period.Month)
        assertEquals(listOf("Charge to 100%: done, last done 2027-02-03"), reminders.shown())

        reminders.undoMarkingAsDone(idOf("Charge to 100%"))
        assertEquals(listOf("Charge to 100%: open, last done 2027-01-15"), reminders.shown())
    }

    @Test
    fun `after changing the Period, a Reminder is open unless it was done in the new one`() = runTest {
        val reminders = reminders(at = "2027-02-03T09:00")
        reminders.addDone(CHARGE, Period.Month)
        passTimeUntil("2027-02-20T09:00")

        reminders.edit(idOf(CHARGE), CHARGE, Period.Week)
        assertEquals(listOf("Charge: open, last done 2027-02-03"), reminders.shown())

        reminders.edit(idOf(CHARGE), CHARGE, Period.Year)
        assertEquals(listOf("Charge: done, last done 2027-02-03"), reminders.shown())
    }

    @Test
    fun `editing a Reminder and marking it as done at the same time loses neither`() = runTest {
        val reminders = reminders(at = "2027-02-03T09:00")
        reminders.add(CHARGE, Period.Month)
        val id = idOf(CHARGE)

        listOf(
            launch { reminders.markAsDone(id) },
            launch { reminders.edit(id, "Charge to 100%", Period.Month) }
        ).joinAll()

        assertEquals(listOf("Charge to 100%: done, last done 2027-02-03"), reminders.shown())
    }

    @Test
    fun `a deleted Reminder is gone and the others stay`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add(CHARGE, Period.Month)
        reminders.add(TYRES, Period.Year)

        reminders.delete(idOf(CHARGE))

        assertEquals(listOf("Tyres: open, never done"), reminders.shown())
    }

    @Test
    fun `without a name, nothing is saved`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add(CHARGE, Period.Month)

        reminders.add(" ", Period.Month)
        reminders.edit(idOf(CHARGE), "", Period.Month)

        assertFalse(Reminders.isValidName(" "))
        assertTrue(Reminders.isValidName(CHARGE))
        assertEquals(listOf("Charge: open, never done"), reminders.shown())
    }

    @Test
    fun `spaces around the name are left out`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")

        reminders.add(" Charge ", Period.Month)
        reminders.add(TYRES, Period.Year)
        reminders.edit(idOf(TYRES), "Winter tyres ", Period.Year)

        assertEquals(listOf("Charge: open, never done", "Winter tyres: open, never done"), reminders.shown())
    }

    @Test
    fun `open Reminders come first, and both groups keep the order in which they were added`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.addDone("A", Period.Month)
        reminders.add("B", Period.Month)
        reminders.addDone("C", Period.Year)
        reminders.add("D", Period.Week)

        assertEquals(listOf("B", "D", "A", "C"), reminders.list.first().map { it.reminder.details.name })
    }

    @Test
    fun `a Reminder done just after midnight stays done after travelling back to the previous Period`() = runTest {
        val reminders = reminders(at = "2027-02-01T01:00")
        reminders.addDone(CHARGE, Period.Month)

        // It is 31 January there.
        calendar.timeZone = NEW_YORK
        assertEquals(listOf("Charge: done, last done 2027-02-01"), reminders.shown())

        passTimeUntil("2027-02-28T23:59")
        assertEquals(listOf("Charge: done, last done 2027-02-01"), reminders.shown())

        passTimeUntil("2027-03-01T00:00")
        assertEquals(listOf("Charge: open, last done 2027-02-01"), reminders.shown())
    }

    @Test
    fun `a Reminder is open as soon as a change of the time zone begins the next Period`() = runTest {
        calendar.timeZone = NEW_YORK
        val reminders = reminders(at = "2027-01-31T20:00")
        reminders.addDone(CHARGE, Period.Month)

        calendar.timeZone = BERLIN

        assertEquals(listOf("Charge: open, last done 2027-01-31"), reminders.shown())
    }

    @Test
    fun `a Reminder is open again when the next Period begins while the list is shown`() = runTest {
        val reminders = reminders(at = "2027-01-31T23:00")
        reminders.addDone(CHARGE, Period.Month)
        val shown = reminders.keepShowing(backgroundScope)

        advanceTimeBy(59.minutes)
        assertEquals(listOf("Charge: done, last done 2027-01-31"), shown.last())

        advanceTimeBy(2.minutes)
        assertEquals(listOf("Charge: open, last done 2027-01-31"), shown.last())
    }

    @Test
    fun `the list follows a change of the time zone while it is shown`() = runTest {
        calendar.timeZone = NEW_YORK
        val reminders = reminders(at = "2027-01-31T20:00")
        reminders.addDone(CHARGE, Period.Month)
        val shown = reminders.keepShowing(backgroundScope)
        runCurrent()

        calendar.timeZone = BERLIN
        advanceTimeBy(1.minutes + 1.seconds)

        assertEquals(
            listOf(listOf("Charge: done, last done 2027-01-31"), listOf("Charge: open, last done 2027-01-31")),
            shown
        )
    }

    @Test
    fun `an open Reminder notifies once a day at its time in the last days of the Period`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.add(CHARGE, Period.Month, windowDays = 2, moment = timeOfDay("18:00"))

        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-30T18:00", "Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `a Reminder that is done does not notify until the next Period's window`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, Period.Month, windowDays = 1)

        reminders.runUntil("2027-02-28T23:59")

        assertEquals(listOf("Charge at 2027-02-28T18:00"), notifier.sent)
    }

    @Test
    fun `a missed Period lapses without further notifications`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, Period.Month, windowDays = 1)

        reminders.runUntil("2027-02-27T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `while it is turned off, a Reminder does not notify`() = runTest {
        val reminders = reminders(at = "2027-01-30T09:00")
        reminders.add(CHARGE, Period.Month, windowDays = 2)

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
        reminders.add(CHARGE, Period.Month)
        reminders.add(TYRES, Period.Year)

        reminders.setEnabled(idOf(CHARGE), false)
        reminders.delete(idOf(TYRES))

        assertEquals(null, alarm.time)
    }

    @Test
    fun `the notification goes away when the Reminder is done, turned off or deleted`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        listOf("A", "B", "C", "D").forEach { reminders.add(it, Period.Month) }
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
        reminders.add(CHARGE, Period.Month, windowDays = 1)

        reminders.runUntil("2027-01-31T23:59")
        assertEquals(listOf(CHARGE), notifier.visible.toList())

        reminders.runUntil("2027-02-01T00:00")
        assertEquals(emptyList<String>(), notifier.visible.toList())
    }

    @Test
    fun `done on the notification marks the Reminder as done`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, Period.Month)
        reminders.runUntil("2027-01-31T20:00")
        val notification = notifier.notificationAbout(CHARGE)

        restartProcess().tapDone(notification)

        assertEquals(listOf("Charge: done, last done 2027-01-31"), reminders.shown())
        assertEquals(emptyList<String>(), notifier.visible.toList())
    }

    @Test
    fun `done on a notification that Android has not removed in time does not count for the new Period`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, Period.Month)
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
        reminders.add(CHARGE, Period.Month, windowDays = 31)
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
        reminders(at = "2027-01-30T09:00").add(CHARGE, Period.Month, windowDays = 2)
        alarm.cancel()
        passTimeUntil("2027-01-30T21:30")

        val reminders = restartProcess()
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-30T21:30", "Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `if the phone was off for the rest of the day, that notification is dropped`() = runTest {
        reminders(at = "2027-01-30T09:00").add(CHARGE, Period.Month, windowDays = 2)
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
        reminders.add(CHARGE, Period.Month)
        reminders.runUntil("2027-01-31T18:00")
        val id = idOf(CHARGE)

        reminders.markAsDone(id)
        reminders.undoMarkingAsDone(id)
        reminders.setEnabled(id, false)
        reminders.setEnabled(id, true)
        reminders.edit(id, CHARGE, Period.Week, moment = timeOfDay("20:00"))
        restartProcess().refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `a notification that Android blocks comes once it is allowed on the same day`() = runTest {
        notifier.blocked = true
        val reminders = reminders(at = "2027-01-30T09:00")
        reminders.add(CHARGE, Period.Month, windowDays = 2)
        reminders.runUntil("2027-01-30T19:00")

        notifier.blocked = false
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-30T19:00", "Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `the last days of a month follow its length`() = runTest {
        // A leap year
        val reminders = reminders(at = "2028-02-01T09:00")
        reminders.add(CHARGE, Period.Month, windowDays = 1)

        reminders.runUntil("2028-04-30T23:59")

        assertEquals(
            listOf("Charge at 2028-02-29T18:00", "Charge at 2028-03-31T18:00", "Charge at 2028-04-30T18:00"),
            notifier.sent
        )
    }

    @Test
    fun `with all days chosen, a Reminder notifies from the first to the last day, also in a short month`() = runTest {
        val reminders = reminders(at = "2027-02-01T09:00")
        reminders.add(CHARGE, Period.Month, windowDays = 31)

        reminders.runUntil("2027-02-28T23:59")

        assertEquals(28, notifier.sent.size)
        assertEquals("Charge at 2027-02-01T18:00", notifier.sent.first())
    }

    @Test
    fun `the last days of a week can lie across the turn of the year`() = runTest {
        // A Monday
        val reminders = reminders(at = "2026-12-28T09:00")
        reminders.add(CHARGE, Period.Week, windowDays = 4)

        reminders.runUntil("2027-01-06T23:59")

        assertEquals(
            listOf("2026-12-31", "2027-01-01", "2027-01-02", "2027-01-03").map { "Charge at ${it}T18:00" },
            notifier.sent
        )
    }

    @Test
    fun `where the week begins on a Sunday, its last day is a Saturday`() = runTest {
        calendar.firstDayOfWeek = DayOfWeek.SUNDAY
        val reminders = reminders(at = "2026-12-28T09:00")
        reminders.add(CHARGE, Period.Week, windowDays = 1)

        reminders.runUntil("2027-01-08T23:59")

        assertEquals(listOf("Charge at 2027-01-02T18:00"), notifier.sent)
    }

    @Test
    fun `the last days of a year include a leap day`() = runTest {
        val reminders = reminders(at = "2028-01-01T09:00")
        reminders.add(CHARGE, Period.Year, windowDays = 307)

        reminders.runUntil("2028-02-29T23:59")

        assertEquals(listOf("Charge at 2028-02-29T18:00"), notifier.sent)
    }

    @Test
    fun `the time of day stays the same when daylight saving time begins or ends`() = runTest {
        val reminders = reminders(at = "2027-03-27T09:00")
        reminders.add(CHARGE, Period.Month, windowDays = 5)
        reminders.runUntil("2027-03-28T23:59")
        assertEquals(listOf("Charge at 2027-03-27T18:00", "Charge at 2027-03-28T18:00"), notifier.sent)

        notifier.sent.clear()
        passTimeUntil("2027-10-30T09:00")
        reminders.refresh()
        reminders.runUntil("2027-10-31T23:59")
        assertEquals(listOf("Charge at 2027-10-30T18:00", "Charge at 2027-10-31T18:00"), notifier.sent)
    }

    @Test
    fun `a time that daylight saving time skips or repeats still notifies once`() = runTest {
        // The clock goes from 02:00 to 03:00 on this day.
        val reminders = reminders(at = "2027-03-28T00:30")
        reminders.add(CHARGE, Period.Week, windowDays = 1, moment = timeOfDay("02:30"))
        reminders.runUntil("2027-03-28T23:59")
        assertEquals(listOf("Charge at 2027-03-28T03:30"), notifier.sent)

        // And from 03:00 back to 02:00 on this one.
        notifier.sent.clear()
        passTimeUntil("2027-10-31T00:30")
        reminders.refresh()
        reminders.runUntil("2027-10-31T23:59")
        assertEquals(listOf("Charge at 2027-10-31T02:30"), notifier.sent)
    }

    @Test
    fun `after a change of the time zone, the time of day counts there`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, Period.Month)

        calendar.timeZone = NEW_YORK
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `travelling back to the day before does not repeat its notification`() = runTest {
        val reminders = reminders(at = "2027-01-30T09:00")
        reminders.add(CHARGE, Period.Month, moment = timeOfDay("00:30"))
        reminders.runUntil("2027-01-31T01:00")

        // It is 30 January there.
        calendar.timeZone = NEW_YORK
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        // The one in Berlin
        assertEquals(listOf("Charge at 2027-01-31T00:30"), notifier.sent)
    }

    @Test
    fun `a clock that was a year ahead for a while does not silence a Reminder`() = runTest {
        val reminders = reminders(at = "2028-01-31T09:00")
        reminders.add(CHARGE, Period.Month)
        reminders.runUntil("2028-01-31T18:00")
        notifier.sent.clear()

        passTimeUntil("2027-01-31T09:00")
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `a Reminder marked as done while the clock was a year ahead is open once the clock is right`() = runTest {
        val reminders = reminders(at = "2028-01-31T09:00")
        reminders.addDone(CHARGE, Period.Month)

        passTimeUntil("2027-01-31T09:00")
        reminders.refresh()
        assertEquals(listOf("Charge: open, last done 2028-01-31"), reminders.shown())

        reminders.runUntil("2027-01-31T23:59")
        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `a Reminder marked as done while the clock was some days ahead stays done in the same Period`() = runTest {
        val reminders = reminders(at = "2027-01-25T09:00")
        reminders.addDone(CHARGE, Period.Month)

        passTimeUntil("2027-01-20T09:00")

        assertEquals(listOf("Charge: done, last done 2027-01-25"), reminders.shown())
    }

    @Test
    fun `a notification from when the clock was a year ahead goes away once the clock is right`() = runTest {
        val reminders = reminders(at = "2028-01-31T09:00")
        reminders.add(CHARGE, Period.Month)
        reminders.runUntil("2028-01-31T18:00")

        passTimeUntil("2027-01-31T09:00")
        reminders.refresh()

        assertEquals(emptyList<String>(), notifier.visible.toList())
    }

    @Test
    fun `changing the time of day moves the notification`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, Period.Month, moment = timeOfDay("18:00"))

        reminders.edit(idOf(CHARGE), CHARGE, Period.Month, moment = timeOfDay("12:15"))
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T12:15"), notifier.sent)
    }

    @Test
    fun `a time that has already passed when the user changes something counts from the next day`() = runTest {
        val reminders = reminders(at = "2027-01-28T09:00")
        reminders.add("Added", Period.Month, moment = timeOfDay("08:00"))
        reminders.add("Moved", Period.Month, moment = timeOfDay("18:00"))
        reminders.edit(idOf("Moved"), "Moved", Period.Month, moment = timeOfDay("08:00"))
        reminders.add("Turned on", Period.Month, moment = timeOfDay("10:00"))
        reminders.setEnabled(idOf("Turned on"), false)
        reminders.addDone("Undone", Period.Month, moment = timeOfDay("10:00"))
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
        reminders.add(CHARGE, Period.Month)
        passTimeUntil("2027-01-31T18:10")

        reminders.edit(idOf(CHARGE), "Charge to 100%", Period.Month)

        assertEquals(listOf("Charge to 100% at 2027-01-31T18:10"), notifier.sent)
    }

    @Test
    fun `without a drive, getting in and out notify at 18 on the last day only`() = runTest {
        val reminders = reminders(at = "2027-01-28T09:00")
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("In at 2027-01-31T18:00", "Out at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `getting in notifies when the Trigger Device connects`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)
        reminders.add("At a time", Period.Month, moment = timeOfDay("18:00"))

        reminders.onDeviceConnected(CAR.address)

        assertEquals(listOf("In at 2027-01-30T08:00"), notifier.sent)
    }

    @Test
    fun `other Bluetooth devices have no effect`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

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
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(30.seconds)
        assertEquals(emptyList<String>(), notifier.sent)

        runCurrent()
        assertEquals(listOf("Out at 2027-01-30T08:00:30"), notifier.sent)
    }

    @Test
    fun `a reconnect within 30 seconds does not count as getting out`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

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
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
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
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(20.seconds)
        reminders.onDeviceDisconnected(CAR.address)
        advanceTimeBy(1.minutes)

        assertEquals(listOf("Out at 2027-01-30T08:00:30"), notifier.sent)
    }

    @Test
    fun `if the phone slept through the 30 seconds, a connect counts as getting out and in again`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

        reminders.onDeviceDisconnected(CAR.address)
        passTimeUntil("2027-01-30T17:00")
        reminders.onDeviceConnected(CAR.address)

        assertEquals(listOf("In at 2027-01-30T17:00", "Out at 2027-01-30T17:00"), notifier.sent.sorted())
    }

    @Test
    fun `only the Trigger Device that is active after the 30 seconds counts`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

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
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)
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
        reminders.add("Added", Period.Month, moment = Moment.GettingOut)
        reminders.addDone("Undone", Period.Month, moment = Moment.GettingOut)
        reminders.undoMarkingAsDone(idOf("Undone"))
        reminders.add("Turned on", Period.Month, moment = Moment.GettingOut)
        reminders.setEnabled(idOf("Turned on"), false)
        reminders.setEnabled(idOf("Turned on"), true)
        reminders.add("Moved", Period.Month, moment = timeOfDay("08:00"))
        reminders.edit(idOf("Moved"), "Moved", Period.Month, moment = Moment.GettingOut)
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
        reminders.add(CHARGE, Period.Month, moment = timeOfDay("08:00"))
        reminders.edit(idOf(CHARGE), CHARGE, Period.Month, moment = Moment.GettingOut)

        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `after moving a time that had passed to later on the same day, it still notifies then`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, Period.Month, moment = timeOfDay("08:00"))
        reminders.edit(idOf(CHARGE), CHARGE, Period.Month, moment = timeOfDay("20:00"))

        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T20:00"), notifier.sent)
    }

    @Test
    fun `a second drive on the same day brings no second notification, a drive on the next day does`() = runTest {
        val reminders = reminders(at = "2027-01-26T08:00")
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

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
        reminders.add("Later", Period.Month, windowDays = 2, moment = Moment.GettingIn)
        reminders.addDone("Done", Period.Month, moment = Moment.GettingIn)
        reminders.add("Off", Period.Month, moment = Moment.GettingOut)
        reminders.setEnabled(idOf("Off"), false)

        reminders.drive(from = "2027-01-29T08:00", to = "2027-01-29T09:00")
        assertEquals(emptyList<String>(), notifier.sent)

        reminders.drive(from = "2027-01-30T08:00", to = "2027-01-30T09:00")
        assertEquals(listOf("Later at 2027-01-30T08:00"), notifier.sent)
    }

    @Test
    fun `a Reminder that a drive has notified about on the last day does not notify at 18`() = runTest {
        val reminders = reminders(at = "2027-01-30T08:00")
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

        reminders.drive(from = "2027-01-30T23:30", to = "2027-01-31T00:30")
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(
            listOf("In at 2027-01-30T23:30", "Out at 2027-01-31T00:30:30", "In at 2027-01-31T18:00"),
            notifier.sent
        )
    }

    @Test
    fun `if the phone was off at 18 on the last day, the notification comes later on that day only`() = runTest {
        reminders(at = "2027-01-31T09:00").add(CHARGE, Period.Month, moment = Moment.GettingOut)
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
        reminders.add("In", Period.Month, moment = Moment.GettingIn)
        reminders.add("Out", Period.Month, moment = Moment.GettingOut)

        reminders.drive(from = "2027-01-30T08:00", to = "2027-01-30T09:00")

        assertEquals(listOf("In at 2027-01-30T08:00", "Out at 2027-01-30T09:00:30"), notifier.sent)
    }

    @Test
    fun `getting out that Android blocks notifies at 18 on the last day once it is allowed`() = runTest {
        notifier.blocked = true
        val reminders = reminders(at = "2027-01-31T08:00")
        reminders.add(CHARGE, Period.Month, moment = Moment.GettingOut)
        reminders.drive(from = "2027-01-31T08:00", to = "2027-01-31T09:00")

        notifier.blocked = false
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `a new Reminder begins as monthly and with getting out`() {
        assertEquals(Period.Month, Reminders.NEW.period)
        assertEquals(Moment.GettingOut, Reminders.NEW.moment)
    }

    @Test
    fun `Reminders that are turned off come last, whether they are done or not`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add("A", Period.Month)
        reminders.addDone("B", Period.Month)
        reminders.addDone("C", Period.Month)
        reminders.add("D", Period.Month)

        reminders.setEnabled(idOf("A"), false)
        reminders.setEnabled(idOf("B"), false)

        assertEquals(listOf("D", "C", "A", "B"), reminders.list.first().map { it.reminder.details.name })
    }

    @Test
    fun `a Reminder is due while it is turned on, open and in its Reminder Window`() = runTest {
        val reminders = reminders(at = "2027-01-29T23:59")
        reminders.add(CHARGE, Period.Month, windowDays = 2)
        val id = idOf(CHARGE)
        assertFalse(reminders.anyDue.first())

        // From the start of the day, not only from the time at which it notifies
        passTimeUntil("2027-01-30T00:00")
        assertTrue(reminders.anyDue.first())

        reminders.setEnabled(id, false)
        assertFalse(reminders.anyDue.first())
        reminders.setEnabled(id, true)
        assertTrue(reminders.anyDue.first())

        reminders.markAsDone(id)
        assertFalse(reminders.anyDue.first())
        reminders.undoMarkingAsDone(id)
        assertTrue(reminders.anyDue.first())

        passTimeUntil("2027-02-01T00:00")
        assertFalse(reminders.anyDue.first())
    }

    @Test
    fun `the Reminder Window begins as 2 days of a week, 7 of a month and 30 of a year`() {
        assertEquals(listOf(2, 7, 30), Period.entries.map(Reminders::defaultWindowDays))
        assertEquals(Reminders.defaultWindowDays(Reminders.NEW.period), Reminders.NEW.windowDays)
    }

    @Test
    fun `a Reminder Window has at least one day and at most the whole Period`() = runTest {
        assertEquals(listOf(7, 31, 366), Period.entries.map(Reminders::maxWindowDays))
        assertFalse(Reminders.isValidWindow(Period.Week, 0))
        assertTrue(Reminders.isValidWindow(Period.Week, 1))
        assertTrue(Reminders.isValidWindow(Period.Week, 7))
        assertFalse(Reminders.isValidWindow(Period.Week, 8))

        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add(CHARGE, Period.Week, windowDays = 8)
        reminders.add(TYRES, Period.Year, windowDays = 0)
        assertEquals(emptyList<String>(), reminders.shown())
    }

    /** On a phone whose clock shows [at]. */
    private fun TestScope.reminders(at: String): Reminders {
        clock = FakePhoneClock(testScheduler)
        scope = backgroundScope
        passTimeUntil(at)
        return restartProcess()
    }

    /** A new process, which only knows what is stored. */
    private fun restartProcess() =
        Reminders(repository, notifier, alarm, checkNotNull(clock), calendar, deviceRepository, scope)

    private fun localTime(): String =
        checkNotNull(clock).now().toJavaInstant().atZone(calendar.timeZone).toLocalDateTime().toString()

    /** When the phone's clock shows [localTime]. */
    private fun instantOf(localTime: String): Instant =
        LocalDateTime.parse(localTime).atZone(calendar.timeZone).toInstant().toKotlinInstant()

    /** Lets the phone sleep until its clock shows [localTime]. */
    private fun passTimeUntil(localTime: String) {
        val clock = checkNotNull(clock)
        clock.sleep(instantOf(localTime) - clock.now())
    }

    /** Like [passTimeUntil], but with the alarm going off whenever it is set for. */
    private suspend fun Reminders.runUntil(localTime: String) {
        val clock = checkNotNull(clock)
        val target = instantOf(localTime)
        while (true) {
            val next = alarm.time?.takeIf { it <= target } ?: break
            if (next > clock.now()) clock.sleep(next - clock.now())
            // Android forgets an alarm once it has gone off.
            alarm.cancel()
            refresh()
        }
        clock.sleep(target - clock.now())
    }

    /** Has the Trigger Device connected in between, and waits until it counts as disconnected. */
    private suspend fun Reminders.drive(from: String, to: String) {
        passTimeUntil(from)
        onDeviceConnected(CAR.address)
        passTimeUntil(to)
        onDeviceDisconnected(CAR.address)
        delay(31.seconds)
    }

    private fun timeOfDay(text: String): Moment = Moment.TimeOfDay(LocalTime.parse(text))

    private suspend fun Reminders.add(
        name: String,
        period: Period,
        windowDays: Int = 7,
        moment: Moment = timeOfDay("18:00")
    ) = add(ReminderDetails(name, period, windowDays, moment))

    private suspend fun Reminders.edit(
        id: Long,
        name: String,
        period: Period,
        windowDays: Int = 7,
        moment: Moment = timeOfDay("18:00")
    ) = edit(id, ReminderDetails(name, period, windowDays, moment))

    private suspend fun Reminders.addDone(
        name: String,
        period: Period,
        windowDays: Int = 7,
        moment: Moment = timeOfDay("18:00")
    ) {
        add(name, period, windowDays, moment)
        markAsDone(idOf(name))
    }

    private suspend fun Reminders.tapDone(notification: FakeReminderNotifier.Notification) =
        markAsDoneFromNotification(notification.reminderId, notification.date)

    private fun idOf(name: String): Long = repository.reminders.value.first { it.details.name == name }.id

    /** The list as the user sees it now. */
    private suspend fun Reminders.shown(): List<String> = list.first().map(::describe)

    /** Everything the user sees from now on while the list stays open. */
    private fun Reminders.keepShowing(scope: CoroutineScope): List<List<String>> {
        val shown = mutableListOf<List<String>>()
        scope.launch { list.collect { shown += it.map(::describe) } }
        return shown
    }

    private fun describe(listed: ListedReminder): String {
        val lastDoneOn: LocalDate? = listed.reminder.lastDoneOn
        val state = if (listed.open) "open" else "done"
        return "${listed.reminder.details.name}: $state, ${lastDoneOn?.let { "last done $it" } ?: "never done"}"
    }

    private companion object {
        const val CHARGE = "Charge"
        const val TYRES = "Tyres"
        val CAR = Device("00:00:00:00:00:01", "Car")
        val HEADPHONES = Device("00:00:00:00:00:02", "Headphones")
        val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    }
}
