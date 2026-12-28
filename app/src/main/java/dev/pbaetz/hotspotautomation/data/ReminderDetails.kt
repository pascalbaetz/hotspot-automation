package dev.pbaetz.hotspotautomation.data

import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

private const val DEFAULT_DAYS_OF_WEEK = 2
private const val DEFAULT_DAYS_OF_MONTH = 7
private const val DEFAULT_DAYS_OF_YEAR = 30

/** After this many months, the lengths of months and years repeat. */
private const val MONTHS_OF_LEAP_CYCLE = 48L

/**
 * What the user decides about a Reminder.
 *
 * @property windowDays how many days at the end of the Period the Reminder Window has. May be more than
 * a short Period has, and then stands for all of it.
 * @property moment when it notifies on a day in the Reminder Window
 */
data class ReminderDetails(val name: String, val period: Period, val windowDays: Int, val moment: Moment) {
    /** Only valid details can be saved. */
    val isValid: Boolean
        get() = name.isNotBlank() && period.isValid && hasValidWindow

    val hasValidWindow: Boolean
        get() = windowDays in 1..period.maxWindowDays

    companion object {
        /** The time of day that is offered first. */
        val DEFAULT_TIME: LocalTime = LocalTime.of(18, 0)

        /** What a new Reminder begins with. Only the name is missing. */
        val NEW = ReminderDetails(
            name = "",
            period = Period(1, PeriodUnit.Month),
            windowDays = PeriodUnit.Month.defaultWindowDays,
            moment = Moment.GettingOut
        )
    }
}

/** The length of the Reminder Window until the user changes it. */
val PeriodUnit.defaultWindowDays: Int
    get() = when (this) {
        PeriodUnit.Week -> DEFAULT_DAYS_OF_WEEK
        PeriodUnit.Month -> DEFAULT_DAYS_OF_MONTH
        PeriodUnit.Year -> DEFAULT_DAYS_OF_YEAR
    }

/** The length of the longest such Period. In a shorter one, it stands for all of it. */
val Period.maxWindowDays: Int
    get() = (0 until MONTHS_OF_LEAP_CYCLE).maxOf {
        val start = LocalDate.of(2000, 1, 1).plusMonths(it)
        ChronoUnit.DAYS.between(start, start.plus(count.toLong(), unit.chronoUnit)).toInt()
    }
