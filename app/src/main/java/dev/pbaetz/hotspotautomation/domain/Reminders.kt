package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Period
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.data.ReminderRepository
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaInstant
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Holds all rules about Reminders and their Periods. Whether a Reminder is open is never stored, but
 * follows from the date it was last done and the current date, which comes from [clock] and [calendar].
 *
 * It knows nothing about Sessions, so it works independently of [HotspotAutomation].
 */
class Reminders(
    private val repository: ReminderRepository,
    private val clock: PhoneClock,
    private val calendar: PhoneCalendar
) {
    /** Handles one change at a time, so that none overwrites another. */
    private val mutex = Mutex()

    /**
     * All Reminders, the open ones first, and otherwise in the order in which they were added. While it
     * is collected, it follows the date, the time zone and the first day of the week.
     */
    val list: Flow<List<ListedReminder>> =
        combine(repository.reminders, everyMinute()) { reminders, _ -> listed(reminders) }.distinctUntilChanged()

    /** Does nothing if the [name] is not [valid][isValidName]. */
    suspend fun add(name: String, period: Period) {
        if (isValidName(name)) repository.add(name.trim(), period)
    }

    /** Keeps the dates on which the Reminder was done. Does nothing if the [name] is not [valid][isValidName]. */
    suspend fun edit(id: Long, name: String, period: Period) {
        if (isValidName(name)) change(id) { it.copy(name = name.trim(), period = period) }
    }

    suspend fun delete(id: Long) = mutex.withLock { repository.delete(id) }

    /** Marks the Reminder as done today. Does nothing if it is done for the current Period already. */
    suspend fun markAsDone(id: Long) = change(id) {
        val today = today()
        if (it.isDoneOn(today)) it else it.copy(lastDoneOn = today, previouslyDoneOn = it.lastDoneOn)
    }

    /** Restores the date before the last one. Does nothing once the Period in which it was done is over. */
    suspend fun undoMarkingAsDone(id: Long) = change(id) {
        if (it.isDoneOn(today())) it.copy(lastDoneOn = it.previouslyDoneOn, previouslyDoneOn = null) else it
    }

    private suspend fun change(id: Long, transform: (Reminder) -> Reminder) {
        mutex.withLock {
            val current = repository.reminders.first().find { it.id == id } ?: return
            val changed = transform(current)
            if (changed != current) repository.update(changed)
        }
    }

    private fun listed(reminders: List<Reminder>): List<ListedReminder> {
        val today = today()
        return reminders.map { ListedReminder(it, open = !it.isDoneOn(today)) }.sortedByDescending(ListedReminder::open)
    }

    /**
     * Whether the Reminder is done for the Period that contains [today]. A date after [today] counts
     * as well, because travelling west can take the phone back to the day before.
     */
    private fun Reminder.isDoneOn(today: LocalDate): Boolean = lastDoneOn != null && lastDoneOn >= period.startOn(today)

    /** The first day of the Period that contains [date]. */
    private fun Period.startOn(date: LocalDate): LocalDate = when (this) {
        Period.Week -> date.with(TemporalAdjusters.previousOrSame(calendar.firstDayOfWeek()))
        Period.Month -> date.withDayOfMonth(1)
        Period.Year -> date.withDayOfYear(1)
    }

    /**
     * Checking again is simpler than waiting for midnight, which the user can move by changing the
     * clock or the time zone, and which a timer misses while the phone sleeps.
     */
    private fun everyMinute(): Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(1.minutes)
        }
    }

    private fun today(): LocalDate = clock.now().toJavaInstant().atZone(calendar.timeZone()).toLocalDate()

    companion object {
        /** A Reminder cannot be saved without a name. */
        fun isValidName(name: CharSequence): Boolean = name.isNotBlank()
    }
}
