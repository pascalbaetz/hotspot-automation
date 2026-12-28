package dev.pbaetz.hotspotautomation.data

import java.time.LocalTime
import java.time.temporal.ChronoField

private const val DEFAULT_DAYS_OF_WEEK = 2
private const val DEFAULT_DAYS_OF_MONTH = 7
private const val DEFAULT_DAYS_OF_YEAR = 30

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
        get() = name.isNotBlank() && hasValidWindow

    val hasValidWindow: Boolean
        get() = windowDays in 1..period.maxWindowDays

    companion object {
        /** The time of day that is offered first. */
        val DEFAULT_TIME: LocalTime = LocalTime.of(18, 0)

        /** What a new Reminder begins with. Only the name is missing. */
        val NEW = ReminderDetails(
            name = "",
            period = Period.Month,
            windowDays = Period.Month.defaultWindowDays,
            moment = Moment.GettingOut
        )
    }
}

/** The length of the Reminder Window until the user changes it. */
val Period.defaultWindowDays: Int
    get() = when (this) {
        Period.Week -> DEFAULT_DAYS_OF_WEEK
        Period.Month -> DEFAULT_DAYS_OF_MONTH
        Period.Year -> DEFAULT_DAYS_OF_YEAR
    }

/** The length of the longest such Period. In a shorter one, it stands for all of it. */
val Period.maxWindowDays: Int
    get() = when (this) {
        Period.Week -> ChronoField.DAY_OF_WEEK
        Period.Month -> ChronoField.DAY_OF_MONTH
        Period.Year -> ChronoField.DAY_OF_YEAR
    }.range().maximum.toInt()
