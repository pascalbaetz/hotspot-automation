package dev.pbaetz.hotspotautomation.ui

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * What [create] makes from the phone's settings. Follows changes of these, which the user can only
 * make while the page is not resumed.
 */
@Composable
fun <T> rememberPhoneFormat(create: (Context) -> T): T {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return remember(context, configuration, lifecycleState) { create(context) }
}

/** Writes the parts of a date or time that [skeleton] names, in the way that is usual in [locale]. */
fun dateTimeFormatter(locale: Locale, skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

/**
 * The phone's locale, but with the language of the app if the user has chosen a different one for it.
 * An app in English on a phone set to Germany thus writes "27 December" and not "December 27".
 */
fun phoneLocale(context: Context): Locale {
    val app = context.resources.configuration.locales[0]
    // Compose previews have no such service.
    val phone = context.getSystemService(LocaleManager::class.java)?.systemLocales?.get(0) ?: app
    if (phone.language == app.language) return phone
    return Locale.Builder().setLocale(phone).setLanguage(app.language).setScript(app.script).setVariant("").build()
}

/** Writes a time of day in the format of the phone, including its choice between 12 and 24 hours. */
fun timeFormatter(context: Context): DateTimeFormatter =
    dateTimeFormatter(phoneLocale(context), if (uses24Hours(context)) "Hm" else "hm")

/** Without a choice by the user, this depends on the phone's region. */
fun uses24Hours(context: Context): Boolean {
    val configuration = Configuration(context.resources.configuration).apply { setLocale(phoneLocale(context)) }
    return DateFormat.is24HourFormat(context.createConfigurationContext(configuration))
}
