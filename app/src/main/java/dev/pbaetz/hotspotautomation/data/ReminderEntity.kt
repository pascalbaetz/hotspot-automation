package dev.pbaetz.hotspotautomation.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A Reminder. The dates and the time are ISO 8601 text such as 2026-12-27 and 18:00, and not points
 * in time, so that they stay the same in every time zone.
 *
 * @property time null unless [moment] is a time of day
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val period: Period,
    val windowDays: Int,
    val moment: MomentKind,
    val time: String?,
    val enabled: Boolean,
    val lastDoneOn: String?,
    val previouslyDoneOn: String?,
    val lastNotifiedOn: String?,
    val timePassedOn: String?
)
