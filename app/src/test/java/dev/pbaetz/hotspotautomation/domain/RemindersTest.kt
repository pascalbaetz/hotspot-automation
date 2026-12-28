package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.PeriodUnit
import java.time.DayOfWeek
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Writing Reminders down, marking them as done, and the list. Notifications have their own test classes. */
class RemindersTest : RemindersFixture() {
    @Test
    fun `a new Reminder is open and was never done`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")

        reminders.add(CHARGE, PeriodUnit.Month)

        assertEquals(listOf("Charge: open, never done"), reminders.shown())
    }

    @Test
    fun `a Reminder marked as done is done and shows the date`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)

        reminders.markAsDone(idOf(CHARGE))

        assertEquals(listOf("Charge: done, last done 2026-12-27"), reminders.shown())
    }

    @Test
    fun `a monthly Reminder is open again on the first day of the next month`() = runTest {
        val reminders = reminders(at = "2028-02-01T00:00")
        reminders.addDone(CHARGE, PeriodUnit.Month)

        // A leap year
        passTimeUntil("2028-02-29T23:59")
        assertEquals(listOf("Charge: done, last done 2028-02-01"), reminders.shown())

        passTimeUntil("2028-03-01T00:00")
        assertEquals(listOf("Charge: open, last done 2028-02-01"), reminders.shown())
    }

    @Test
    fun `a yearly Reminder is open again on the first day of the next year`() = runTest {
        val reminders = reminders(at = "2027-03-10T12:00")
        reminders.addDone(CHARGE, PeriodUnit.Year)

        passTimeUntil("2027-12-31T23:59")
        assertEquals(listOf("Charge: done, last done 2027-03-10"), reminders.shown())

        passTimeUntil("2028-01-01T00:00")
        assertEquals(listOf("Charge: open, last done 2027-03-10"), reminders.shown())
    }

    @Test
    fun `a weekly Reminder stays done in a week across the turn of the year`() = runTest {
        // A Monday
        val reminders = reminders(at = "2026-12-28T12:00")
        reminders.addDone(CHARGE, PeriodUnit.Week)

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
        reminders.addDone(CHARGE, PeriodUnit.Week)

        passTimeUntil("2027-01-03T00:00")

        assertEquals(listOf("Charge: open, last done 2027-01-02"), reminders.shown())
    }

    @Test
    fun `undoing restores that a Reminder was never done`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month)

        reminders.undoMarkingAsDone(idOf(CHARGE))

        assertEquals(listOf("Charge: open, never done"), reminders.shown())
    }

    @Test
    fun `undoing restores the previous date, also later in the Period`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month)
        passTimeUntil("2027-02-03T09:00")
        reminders.markAsDone(idOf(CHARGE))

        passTimeUntil("2027-02-28T23:59")
        reminders.undoMarkingAsDone(idOf(CHARGE))

        assertEquals(listOf("Charge: open, last done 2027-01-15"), reminders.shown())
    }

    @Test
    fun `once the next Period has begun, there is nothing left to undo`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month)
        passTimeUntil("2027-02-01T00:00")

        reminders.undoMarkingAsDone(idOf(CHARGE))

        assertEquals(listOf("Charge: open, last done 2027-01-15"), reminders.shown())
    }

    @Test
    fun `marking a Reminder as done again in the same Period keeps the date and what undoing restores`() = runTest {
        val reminders = reminders(at = "2027-01-15T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month)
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
        reminders.addDone(CHARGE, PeriodUnit.Month)
        passTimeUntil("2027-02-03T09:00")
        reminders.markAsDone(idOf(CHARGE))

        reminders.edit(idOf(CHARGE), "Charge to 100%", PeriodUnit.Month)
        assertEquals(listOf("Charge to 100%: done, last done 2027-02-03"), reminders.shown())

        reminders.undoMarkingAsDone(idOf("Charge to 100%"))
        assertEquals(listOf("Charge to 100%: open, last done 2027-01-15"), reminders.shown())
    }

    @Test
    fun `after changing the Period, a Reminder is open unless it was done in the new one`() = runTest {
        val reminders = reminders(at = "2027-02-03T09:00")
        reminders.addDone(CHARGE, PeriodUnit.Month)
        passTimeUntil("2027-02-20T09:00")

        reminders.edit(idOf(CHARGE), CHARGE, PeriodUnit.Week)
        assertEquals(listOf("Charge: open, last done 2027-02-03"), reminders.shown())

        reminders.edit(idOf(CHARGE), CHARGE, PeriodUnit.Year)
        assertEquals(listOf("Charge: done, last done 2027-02-03"), reminders.shown())
    }

    @Test
    fun `editing a Reminder and marking it as done at the same time loses neither`() = runTest {
        val reminders = reminders(at = "2027-02-03T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        val id = idOf(CHARGE)

        listOf(
            launch { reminders.markAsDone(id) },
            launch { reminders.edit(id, "Charge to 100%", PeriodUnit.Month) }
        ).joinAll()

        assertEquals(listOf("Charge to 100%: done, last done 2027-02-03"), reminders.shown())
    }

    @Test
    fun `a deleted Reminder is gone and the others stay`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)
        reminders.add(TYRES, PeriodUnit.Year)

        reminders.delete(idOf(CHARGE))

        assertEquals(listOf("Tyres: open, never done"), reminders.shown())
    }

    @Test
    fun `without a name, nothing is saved`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add(CHARGE, PeriodUnit.Month)

        reminders.add(" ", PeriodUnit.Month)
        reminders.edit(idOf(CHARGE), "", PeriodUnit.Month)

        assertEquals(listOf("Charge: open, never done"), reminders.shown())
    }

    @Test
    fun `spaces around the name are left out`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")

        reminders.add(" Charge ", PeriodUnit.Month)
        reminders.add(TYRES, PeriodUnit.Year)
        reminders.edit(idOf(TYRES), "Winter tyres ", PeriodUnit.Year)

        assertEquals(listOf("Charge: open, never done", "Winter tyres: open, never done"), reminders.shown())
    }

    @Test
    fun `open Reminders come first, and both groups keep the order in which they were added`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.addDone("A", PeriodUnit.Month)
        reminders.add("B", PeriodUnit.Month)
        reminders.addDone("C", PeriodUnit.Year)
        reminders.add("D", PeriodUnit.Week)

        assertEquals(listOf("B", "D", "A", "C"), reminders.list.first().map { it.reminder.details.name })
    }

    @Test
    fun `a Reminder done just after midnight stays done after travelling back to the previous Period`() = runTest {
        val reminders = reminders(at = "2027-02-01T01:00")
        reminders.addDone(CHARGE, PeriodUnit.Month)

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
        reminders.addDone(CHARGE, PeriodUnit.Month)

        calendar.timeZone = BERLIN

        assertEquals(listOf("Charge: open, last done 2027-01-31"), reminders.shown())
    }

    @Test
    fun `Reminders that are turned off come last, whether they are done or not`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add("A", PeriodUnit.Month)
        reminders.addDone("B", PeriodUnit.Month)
        reminders.addDone("C", PeriodUnit.Month)
        reminders.add("D", PeriodUnit.Month)

        reminders.setEnabled(idOf("A"), false)
        reminders.setEnabled(idOf("B"), false)

        assertEquals(listOf("D", "C", "A", "B"), reminders.list.first().map { it.reminder.details.name })
    }

    @Test
    fun `a Reminder is due while it is turned on, open and in its Reminder Window`() = runTest {
        val reminders = reminders(at = "2027-01-29T23:59")
        reminders.add(CHARGE, PeriodUnit.Month, windowDays = 2)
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
    fun `with a Reminder Window that is not valid, nothing is saved`() = runTest {
        val reminders = reminders(at = "2026-12-27T09:00")
        reminders.add(CHARGE, PeriodUnit.Week, windowDays = 8)
        reminders.add(TYRES, PeriodUnit.Year, windowDays = 0)
        assertEquals(emptyList<String>(), reminders.shown())
    }
}
