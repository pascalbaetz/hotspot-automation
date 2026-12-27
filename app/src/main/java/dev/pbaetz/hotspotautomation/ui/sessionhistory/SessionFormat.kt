package dev.pbaetz.hotspotautomation.ui.sessionhistory

import android.content.Context
import android.content.res.Configuration
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import dev.pbaetz.hotspotautomation.data.EndedSession
import dev.pbaetz.hotspotautomation.ui.dateTimeFormatter
import dev.pbaetz.hotspotautomation.ui.phoneLocale
import dev.pbaetz.hotspotautomation.ui.rememberPhoneFormat
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.time.Duration
import kotlin.time.Instant
import kotlin.time.toJavaInstant

/**
 * Writes the times of Sessions in the time zone and the format of the phone, including its choice
 * between 12 and 24 hours. Only the words are in the language of the app.
 */
class SessionFormat(context: Context) {
    private val zone = ZoneId.systemDefault()
    private val locale = phoneLocale(context)
    private val dayFormat = dateTimeFormatter(locale, "EEEEdMMMMy")
    private val shortDayFormat = dateTimeFormatter(locale, "EEEdMMM")
    private val timeFormat = dateTimeFormatter(
        locale,
        // Without a choice by the user, this depends on the locale of the context.
        if (DateFormat.is24HourFormat(context.withLocale(locale))) "Hm" else "hm"
    )
    private val durationFormat = MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.SHORT)

    /** The day on which the Session started. */
    fun dayOf(session: EndedSession): LocalDate = session.startedAt.local().toLocalDate()

    fun day(day: LocalDate): String = dayFormat.format(day)

    fun shortDay(day: LocalDate): String = shortDayFormat.format(day)

    fun time(instant: Instant): String = timeFormat.format(instant.local())

    /** In hours and minutes, or in seconds if it is shorter than a minute. */
    fun duration(session: EndedSession): String =
        (session.endedAt - session.startedAt).coerceAtLeast(Duration.ZERO).toComponents { hours, minutes, seconds, _ ->
            val inHours = Measure(hours, MeasureUnit.HOUR)
            val inMinutes = Measure(minutes, MeasureUnit.MINUTE)
            when {
                hours > 0 && minutes > 0 -> durationFormat.formatMeasures(inHours, inMinutes)
                hours > 0 -> durationFormat.format(inHours)
                minutes > 0 -> durationFormat.format(inMinutes)
                else -> durationFormat.format(Measure(seconds, MeasureUnit.SECOND))
            }
        }

    private fun Instant.local(): ZonedDateTime = toJavaInstant().atZone(zone)
}

@Composable
fun rememberSessionFormat(): SessionFormat = rememberPhoneFormat(::SessionFormat)

private fun Context.withLocale(locale: Locale): Context =
    createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })
