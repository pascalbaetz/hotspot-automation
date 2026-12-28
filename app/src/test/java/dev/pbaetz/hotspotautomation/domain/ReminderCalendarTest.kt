package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.PeriodUnit
import java.time.DayOfWeek
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Reminder Windows in Periods of different length, and changes of the clock and the time zone. */
class ReminderCalendarTest : RemindersFixture() {
    @Test
    fun `the last days of a month follow its length`() = runTest {
        // A leap year
        val reminders = reminders(at = "2028-02-01T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 1)

        reminders.runUntil("2028-04-30T23:59")

        assertEquals(
            listOf("Charge at 2028-02-29T18:00", "Charge at 2028-03-31T18:00", "Charge at 2028-04-30T18:00"),
            notifier.sent
        )
    }

    @Test
    fun `with all days chosen, a Reminder notifies from the first to the last day, also in a short month`() = runTest {
        val reminders = reminders(at = "2027-02-01T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 31)

        reminders.runUntil("2027-02-28T23:59")

        assertEquals(28, notifier.sent.size)
        assertEquals("Charge at 2027-02-01T18:00", notifier.sent.first())
    }

    @Test
    fun `the last days of a week can lie across the turn of the year`() = runTest {
        // A Monday
        val reminders = reminders(at = "2026-12-28T09:00")
        reminders.add(CHARGE, PeriodUnit.Week, windowDays = 4)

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
        reminders.add(CHARGE, PeriodUnit.Week, windowDays = 1)

        reminders.runUntil("2027-01-08T23:59")

        assertEquals(listOf("Charge at 2027-01-02T18:00"), notifier.sent)
    }

    @Test
    fun `the last days of a year include a leap day`() = runTest {
        val reminders = reminders(at = "2028-01-01T09:00")
        reminders.add(CHARGE, PeriodUnit.Year, windowDays = 307)

        reminders.runUntil("2028-02-29T23:59")

        assertEquals(listOf("Charge at 2028-02-29T18:00"), notifier.sent)
    }

    @Test
    fun `the time of day stays the same when daylight saving time begins or ends`() = runTest {
        val reminders = reminders(at = "2027-03-27T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 5)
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
        reminders.add(CHARGE, PeriodUnit.Week, windowDays = 1, moment = timeOfDay("02:30"))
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
        reminders.add(CHARGE, PeriodUnit.Month)

        calendar.timeZone = NEW_YORK
        reminders.refresh()
        reminders.runUntil("2027-01-31T23:59")

        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `travelling back to the day before does not repeat its notification`() = runTest {
        val reminders = reminders(at = "2027-01-30T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, moment = timeOfDay("00:30"))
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
        reminders.add(CHARGE, PeriodUnit.Month)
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
        reminders.addDone(CHARGE, PeriodUnit.Month)

        passTimeUntil("2027-01-31T09:00")
        reminders.refresh()
        assertEquals(listOf("Charge: open, last done 2028-01-31"), reminders.shown())

        reminders.runUntil("2027-01-31T23:59")
        assertEquals(listOf("Charge at 2027-01-31T18:00"), notifier.sent)
    }

    @Test
    fun `a Reminder marked as done while the clock was some days ahead stays done in the same Period`() = runTest {
        val reminders = reminders(at = "2027-01-25T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month)

        passTimeUntil("2027-01-20T09:00")

        assertEquals(listOf("Charge: done, last done 2027-01-25"), reminders.shown())
    }

    @Test
    fun `a notification from when the clock was a year ahead goes away once the clock is right`() = runTest {
        val reminders = reminders(at = "2028-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        reminders.runUntil("2028-01-31T18:00")

        passTimeUntil("2027-01-31T09:00")
        reminders.refresh()

        assertEquals(emptyList<String>(), notifier.visible.toList())
    }
}
