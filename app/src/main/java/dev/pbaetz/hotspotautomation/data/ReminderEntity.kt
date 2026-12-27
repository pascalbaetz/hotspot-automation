package dev.pbaetz.hotspotautomation.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A Reminder. The dates are ISO 8601 text such as 2026-12-27, and not points in time, so that they
 * stay the same in every time zone.
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val period: Period,
    val lastDoneOn: String?,
    val previouslyDoneOn: String?
)
