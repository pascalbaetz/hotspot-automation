package dev.pbaetz.hotspotautomation

import android.app.LocaleManager
import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.domain.PhoneCalendar
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.temporal.WeekFields
import javax.inject.Inject

class AndroidPhoneCalendar @Inject constructor(@ApplicationContext context: Context) : PhoneCalendar {
    private val localeManager = context.getSystemService(LocaleManager::class.java)

    override fun timeZone(): ZoneId = ZoneId.systemDefault()

    // Not the default locale, which has the region of the language chosen for the app. This one also
    // carries the first day of the week if the user has chosen one in Android's regional preferences.
    override fun firstDayOfWeek(): DayOfWeek = WeekFields.of(localeManager.systemLocales[0]).firstDayOfWeek
}
