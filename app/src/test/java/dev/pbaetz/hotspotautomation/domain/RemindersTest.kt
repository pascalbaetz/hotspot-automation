package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.FakeReminderRepository
import dev.pbaetz.hotspotautomation.data.Period
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toKotlinInstant
import kotlinx.coroutines.CoroutineScope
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
    private val calendar = FakePhoneCalendar()
    private var clock: FakePhoneClock? = null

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

        assertEquals(listOf("B", "D", "A", "C"), reminders.list.first().map { it.reminder.name })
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

    /** On a phone whose clock shows [at]. */
    private fun TestScope.reminders(at: String): Reminders {
        val clock = FakePhoneClock(testScheduler).also { clock = it }
        passTimeUntil(at)
        return Reminders(repository, clock, calendar)
    }

    /** Lets the phone sleep until its clock shows [localTime]. */
    private fun passTimeUntil(localTime: String) {
        val clock = checkNotNull(clock)
        val target = LocalDateTime.parse(localTime).atZone(calendar.timeZone).toInstant().toKotlinInstant()
        clock.sleep(target - clock.now())
    }

    private suspend fun Reminders.addDone(name: String, period: Period) {
        add(name, period)
        markAsDone(idOf(name))
    }

    private fun idOf(name: String): Long = repository.reminders.value.first { it.name == name }.id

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
        return "${listed.reminder.name}: $state, ${lastDoneOn?.let { "last done $it" } ?: "never done"}"
    }

    private companion object {
        const val CHARGE = "Charge"
        const val TYRES = "Tyres"
        val BERLIN: ZoneId = ZoneId.of("Europe/Berlin")
        val NEW_YORK: ZoneId = ZoneId.of("America/New_York")
    }
}
