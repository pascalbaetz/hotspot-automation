package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Moment
import dev.pbaetz.hotspotautomation.data.PeriodUnit
import dev.pbaetz.hotspotautomation.data.Reminder
import dev.pbaetz.hotspotautomation.data.timeOfDay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.time.toJavaInstant

/** Holds the rules about dates: when Periods and Reminder Windows begin and end, and when a Reminder notifies. */
internal class ReminderCalendar(private val phoneCalendar: PhoneCalendar) {
    /** What the phone's clock shows at [instant]. */
    fun at(instant: kotlin.time.Instant) = LocalNow(instant.toJavaInstant(), phoneCalendar.timeZone())

    /** Whether the Reminder is done for the Period that contains [today]. */
    fun isDone(reminder: Reminder, today: LocalDate): Boolean = isInPeriodOf(reminder, today, reminder.lastDoneOn)

    /**
     * Whether [date] counts for the Period that contains [today]. The day after [today] always does,
     * because travelling west can take the phone back to the day before. Any other date in a later
     * Period is from a clock that was wrong, and does not count.
     */
    fun isInPeriodOf(reminder: Reminder, today: LocalDate, date: LocalDate?): Boolean =
        date != null && (date in reminder.periodOn(today) || date == today.plusDays(1))

    fun isInWindow(reminder: Reminder, date: LocalDate): Boolean = date >= reminder.windowStartOn(date)

    /** Whether the time of today's notification has come. */
    fun isTimeToNotify(reminder: Reminder, now: LocalNow): Boolean =
        notifiesAtSetTime(reminder, now.date) && timeOn(reminder, now.date, now.zone) <= now.instant

    /** Whether the Reminder may notify on [date], be it at a set time or when the user gets in or out. */
    fun mayNotify(reminder: Reminder, date: LocalDate): Boolean = reminder.enabled && !isDone(reminder, date) &&
        isInWindow(reminder, date) && !reminder.lastNotifiedOn.stillCountsOn(date)

    /**
     * Whether a notification of this Reminder, should there be one, still applies on [date]. It no longer
     * does if a change of the Reminder has moved the Reminder Window away from the day it is from.
     */
    fun canHaveNotification(reminder: Reminder, date: LocalDate): Boolean {
        val notifiedOn = reminder.lastNotifiedOn ?: return false
        return reminder.enabled && !isDone(reminder, date) && isInPeriodOf(reminder, date, notifiedOn) &&
            isInWindow(reminder, notifiedOn)
    }

    /**
     * When the Reminder notifies next, or earlier than that, when its notification goes away with its
     * Period. Null if it is turned off.
     */
    fun nextUpdate(reminder: Reminder, now: LocalNow): Instant? {
        if (!reminder.enabled) return null
        val nextNotification = generateSequence(now.date) { reminder.nextDayInWindow(it) }
            .filter { notifiesAtSetTime(reminder, it) }
            .map { timeOn(reminder, it, now.zone) }
            .first { it > now.instant }
        val endOfPeriod = reminder.periodOn(now.date).endInclusive.plusDays(1).atStartOfDay(now.zone).toInstant()
        return if (canHaveNotification(reminder, now.date)) minOf(nextNotification, endOfPeriod) else nextNotification
    }

    /** Whether the Reminder notifies at a set time on [date], unless it does so earlier. */
    private fun notifiesAtSetTime(reminder: Reminder, date: LocalDate): Boolean =
        mayNotify(reminder, date) && !reminder.timePassedOn.stillCountsOn(date) &&
            (reminder.details.moment is Moment.TimeOfDay || date == reminder.periodOn(date).endInclusive)

    /** A time that daylight saving time skips is moved by an hour, and the first one counts if there are two. */
    private fun timeOn(reminder: Reminder, date: LocalDate, zone: ZoneId): Instant =
        date.atTime(reminder.details.moment.timeOfDay ?: LAST_DAY_TIME).atZone(zone).toInstant()

    /**
     * Whether what happened on this day still rules out a notification on [date]. That is also so if this
     * is the day after, because travelling west can take the phone back to the day before.
     */
    private fun LocalDate?.stillCountsOn(date: LocalDate): Boolean = this == date || this == date.plusDays(1)

    /** The first day after [date] in a Reminder Window. Skips the days between them, because Periods can be long. */
    private fun Reminder.nextDayInWindow(date: LocalDate): LocalDate {
        val nextDay = date.plusDays(1)
        return maxOf(nextDay, windowStartOn(nextDay))
    }

    /**
     * The first day of the Reminder Window at the end of the Period that contains [date]. Before that
     * Period if it is shorter than the Reminder Window.
     */
    private fun Reminder.windowStartOn(date: LocalDate): LocalDate =
        periodOn(date).endInclusive.minusDays(details.windowDays - 1L)

    /**
     * The Period that contains [date]. Counted in whole calendar weeks, months or years from the one in
     * which the first Period begins, so that there are no gaps whatever the first day of the week is.
     */
    private fun Reminder.periodOn(date: LocalDate): ClosedRange<LocalDate> {
        val (count, unit) = details.period
        val firstStart = unit.startOn(firstPeriodOn)
        val unitsSinceFirst = unit.chronoUnit.between(firstStart, unit.startOn(date))
        // Rounds down, because the date is before the first Period if the clock was ahead back then.
        val periodsSinceFirst = Math.floorDiv(unitsSinceFirst, count)
        val start = firstStart.plus(periodsSinceFirst * count, unit.chronoUnit)
        return start..start.plus(count.toLong(), unit.chronoUnit).minusDays(1)
    }

    /** The first day of the calendar week, month or year that contains [date]. */
    private fun PeriodUnit.startOn(date: LocalDate): LocalDate = when (this) {
        PeriodUnit.Week -> date.with(TemporalAdjusters.previousOrSame(phoneCalendar.firstDayOfWeek()))
        PeriodUnit.Month -> date.withDayOfMonth(1)
        PeriodUnit.Year -> date.withDayOfYear(1)
    }

    companion object {
        /** When a Reminder for getting in or out notifies on the last day of its Period, if it has not by then. */
        val LAST_DAY_TIME: LocalTime = LocalTime.of(18, 0)
    }
}

/** One point in time for a whole change, so that midnight cannot fall in the middle of it. */
internal class LocalNow(val instant: Instant, val zone: ZoneId) {
    val date: LocalDate = instant.atZone(zone).toLocalDate()
}
