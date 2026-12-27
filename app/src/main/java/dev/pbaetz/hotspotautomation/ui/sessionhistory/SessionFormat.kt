package dev.pbaetz.hotspotautomation.ui.sessionhistory

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import dev.pbaetz.hotspotautomation.data.EndedSession
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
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
    private val dayFormat = formatter("EEEEdMMMMy")
    private val shortDayFormat = formatter("EEEdMMM")
    private val timeFormat = formatter(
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

    private fun formatter(skeleton: String) =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

/** Follows changes of the phone's settings, which the user can only make while the page is not resumed. */
@Composable
fun rememberSessionFormat(): SessionFormat {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return remember(context, configuration, lifecycleState) { SessionFormat(context) }
}

/**
 * The phone's locale, but with the language of the app if the user has chosen a different one for it.
 * An app in English on a phone set to Germany thus writes "27 December" and not "December 27".
 */
private fun phoneLocale(context: Context): Locale {
    val app = context.resources.configuration.locales[0]
    // Compose previews have no such service.
    val phone = context.getSystemService(LocaleManager::class.java)?.systemLocales?.get(0) ?: app
    if (phone.language == app.language) return phone
    return Locale.Builder().setLocale(phone).setLanguage(app.language).setScript(app.script).setVariant("").build()
}

private fun Context.withLocale(locale: Locale): Context =
    createConfigurationContext(Configuration(resources.configuration).apply { setLocale(locale) })
