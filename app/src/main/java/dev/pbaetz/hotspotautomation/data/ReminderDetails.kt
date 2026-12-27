package dev.pbaetz.hotspotautomation.data

import java.time.LocalTime

/**
 * What the user decides about a Reminder.
 *
 * @property windowDays how many days at the end of the Period the Reminder Window has. May be more than
 * a short Period has, and then stands for all of it.
 * @property time when it notifies on a day in the Reminder Window
 */
data class ReminderDetails(val name: String, val period: Period, val windowDays: Int, val time: LocalTime)
