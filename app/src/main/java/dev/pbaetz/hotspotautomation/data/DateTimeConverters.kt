package dev.pbaetz.hotspotautomation.data

import androidx.room3.ColumnTypeConverter
import java.time.LocalDate
import java.time.LocalTime

/**
 * Stores dates and times of day as ISO 8601 text such as 2026-12-27 and 18:00, because Room has no
 * converters for them.
 */
class DateTimeConverters {
    @ColumnTypeConverter
    fun dateToText(date: LocalDate?): String? = date?.toString()

    @ColumnTypeConverter
    fun textToDate(text: String?): LocalDate? = text?.let(LocalDate::parse)

    @ColumnTypeConverter
    fun timeToText(time: LocalTime?): String? = time?.toString()

    @ColumnTypeConverter
    fun textToTime(text: String?): LocalTime? = text?.let(LocalTime::parse)
}
