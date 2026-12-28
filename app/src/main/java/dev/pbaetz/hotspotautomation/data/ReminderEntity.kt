package dev.pbaetz.hotspotautomation.data

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import java.time.LocalDate
import java.time.LocalTime

/**
 * A Reminder. The dates and the time are not points in time, so that they stay the same in every time
 * zone.
 *
 * The default values are for Reminders from version 1 of the database, which repeat every single week,
 * month or year. For those, any date in [firstPeriodOn] gives the same Periods.
 *
 * @property period what the Period is counted in
 * @property time null unless [moment] is a time of day
 */
@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val name: String,
    val period: PeriodUnit,
    @ColumnInfo(defaultValue = "1") val periodCount: Int,
    @ColumnInfo(defaultValue = "1970-01-01") val firstPeriodOn: LocalDate,
    val windowDays: Int,
    val moment: MomentKind,
    val time: LocalTime?,
    val enabled: Boolean,
    val lastDoneOn: LocalDate?,
    val previouslyDoneOn: LocalDate?,
    val lastNotifiedOn: LocalDate?,
    val timePassedOn: LocalDate?
)
