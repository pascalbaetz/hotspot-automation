package dev.pbaetz.hotspotautomation.language

/**
 * The app's own language, which Android keeps apart from the system language and also lets the
 * user change in its settings. Android keeps it across restarts.
 */
interface AppLanguageSetting {
    var language: AppLanguage
}
