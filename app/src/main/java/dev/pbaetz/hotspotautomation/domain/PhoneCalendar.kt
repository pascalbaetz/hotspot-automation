package dev.pbaetz.hotspotautomation.domain

import java.time.DayOfWeek
import java.time.ZoneId

/** The phone's settings that decide where calendar days and weeks begin. The user can change them at any time. */
interface PhoneCalendar {
    fun timeZone(): ZoneId

    fun firstDayOfWeek(): DayOfWeek
}
