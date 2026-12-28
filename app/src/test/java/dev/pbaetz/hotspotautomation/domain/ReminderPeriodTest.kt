package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.PeriodUnit
import java.time.DayOfWeek
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** Periods of more than one calendar week, month or year. */
class ReminderPeriodTest : RemindersFixture() {
    @Test
    fun `a Reminder for every 2 weeks stays done until the second week is over`() = runTest {
        // A Wednesday
        val reminders = reminders(at = "2027-01-06T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Week, count = 2)

        passTimeUntil("2027-01-17T23:59")
        assertEquals(listOf("Charge: done, last done 2027-01-06"), reminders.shown())

        passTimeUntil("2027-01-18T00:00")
        assertEquals(listOf("Charge: open, last done 2027-01-06"), reminders.shown())
    }

    @Test
    fun `a Reminder for every 6 months stays done across the turn of the year`() = runTest {
        val reminders = reminders(at = "2026-10-31T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month, count = 6)

        passTimeUntil("2027-03-31T23:59")
        assertEquals(listOf("Charge: done, last done 2026-10-31"), reminders.shown())

        passTimeUntil("2027-04-01T00:00")
        assertEquals(listOf("Charge: open, last done 2026-10-31"), reminders.shown())
    }

    @Test
    fun `a Reminder for every 2 years stays done until the second year is over`() = runTest {
        val reminders = reminders(at = "2027-06-01T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Year, count = 2)

        passTimeUntil("2028-12-31T23:59")
        assertEquals(listOf("Charge: done, last done 2027-06-01"), reminders.shown())

        passTimeUntil("2029-01-01T00:00")
        assertEquals(listOf("Charge: open, last done 2027-06-01"), reminders.shown())
    }

    @Test
    fun `marking a Reminder as done late does not move the next Period`() = runTest {
        val reminders = reminders(at = "2027-01-06T09:00")
        reminders.add(CHARGE, PeriodUnit.Week, count = 2)
        // The last day of the second Period
        passTimeUntil("2027-01-31T09:00")
        reminders.markAsDone(idOf(CHARGE))

        passTimeUntil("2027-02-01T00:00")

        assertEquals(listOf("Charge: open, last done 2027-01-31"), reminders.shown())
    }

    @Test
    fun `the first Period begins anew only when the user changes how often a Reminder repeats`() = runTest {
        val reminders = reminders(at = "2027-01-10T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month, count = 2)
        passTimeUntil("2027-02-10T09:00")

        // January and February stay together.
        reminders.edit(idOf(CHARGE), "Charge to 100%", PeriodUnit.Month, count = 2)
        assertEquals(listOf("Charge to 100%: done, last done 2027-01-10"), reminders.shown())

        // From February to April
        reminders.edit(idOf("Charge to 100%"), CHARGE, PeriodUnit.Month, count = 3)
        assertEquals(listOf("Charge: open, last done 2027-01-10"), reminders.shown())
        reminders.markAsDone(idOf(CHARGE))
        passTimeUntil("2027-04-30T23:59")
        assertEquals(listOf("Charge: done, last done 2027-02-10"), reminders.shown())
        passTimeUntil("2027-05-01T00:00")
        assertEquals(listOf("Charge: open, last done 2027-02-10"), reminders.shown())
    }

    @Test
    fun `the Reminder Window lies at the end of every whole Period`() = runTest {
        val reminders = reminders(at = "2027-01-10T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 2, count = 2)

        reminders.runUntil("2027-05-31T23:59")

        assertEquals(
            listOf("2027-02-27", "2027-02-28", "2027-04-29", "2027-04-30").map { "Charge at ${it}T18:00" },
            notifier.sent
        )
    }

    @Test
    fun `the Reminder Window can cover the whole Period`() = runTest {
        // A Monday
        val reminders = reminders(at = "2027-01-04T09:00")
        reminders.add(CHARGE, PeriodUnit.Week, windowDays = 14, count = 2)

        reminders.runUntil("2027-01-17T23:59")

        assertEquals(14, notifier.sent.size)
    }

    @Test
    fun `a notification stays into the next month of the same Period and goes away with the Period`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 59, count = 2)
        reminders.runUntil("2027-01-31T18:00")

        reminders.runUntil("2027-02-01T09:00")
        assertEquals(1, notifier.visible.size)

        reminders.runUntil("2027-02-28T23:59")
        assertEquals(1, notifier.visible.size)
        reminders.runUntil("2027-03-01T00:00")
        assertEquals(0, notifier.visible.size)
    }

    @Test
    fun `a notification goes away if a longer Period moves the Reminder Window to a later month`() = runTest {
        val reminders = reminders(at = "2027-01-31T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        reminders.runUntil("2027-01-31T18:00")
        assertEquals(1, notifier.visible.size)

        reminders.edit(idOf(CHARGE), CHARGE, PeriodUnit.Month, count = 2)

        assertEquals(0, notifier.visible.size)
    }

    @Test
    fun `after a change of the first day of the week, Periods still join on without gaps`() = runTest {
        // A Wednesday
        val reminders = reminders(at = "2027-01-06T09:00")
        reminders.add(CHARGE, PeriodUnit.Week, windowDays = 1, count = 2)

        calendar.firstDayOfWeek = DayOfWeek.SUNDAY
        reminders.refresh()
        reminders.runUntil("2027-02-14T23:59")

        // Saturdays, two weeks apart
        assertEquals(
            listOf("2027-01-16", "2027-01-30", "2027-02-13").map { "Charge at ${it}T18:00" },
            notifier.sent
        )
    }

    @Test
    fun `a clock that was ahead when the Reminder was added does not break its Periods`() = runTest {
        val reminders = reminders(at = "2028-01-10T09:00")
        reminders.add(CHARGE, PeriodUnit.Month, count = 2)

        // Counted back from January 2028, November and December 2027 belong together.
        passTimeUntil("2027-11-10T09:00")
        reminders.markAsDone(idOf(CHARGE))

        passTimeUntil("2027-12-31T23:59")
        assertEquals(listOf("Charge: done, last done 2027-11-10"), reminders.shown())
        passTimeUntil("2028-01-01T00:00")
        assertEquals(listOf("Charge: open, last done 2027-11-10"), reminders.shown())
    }
}
