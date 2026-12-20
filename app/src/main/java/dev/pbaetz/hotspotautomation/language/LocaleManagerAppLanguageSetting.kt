package dev.pbaetz.hotspotautomation.language

import android.app.LocaleManager
import android.content.Context
import android.os.LocaleList
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Uses Android's per-app language, so the app and Android's settings always show the same choice.
 * Setting it recreates the activities, which shows the new language right away.
 */
class LocaleManagerAppLanguageSetting @Inject constructor(@ApplicationContext context: Context) :
    AppLanguageSetting {
    private val localeManager = context.getSystemService(LocaleManager::class.java)

    override var language: AppLanguage
        get() = AppLanguage.fromLanguageTags(localeManager.applicationLocales.toLanguageTags())
        set(value) {
            localeManager.applicationLocales = LocaleList.forLanguageTags(value.languageTags)
        }
}
