package dev.pbaetz.hotspotautomation.language

/** The languages the app can be shown in. [System] follows Android's language, falling back to English. */
enum class AppLanguage(
    /** In the comma-separated form that [android.os.LocaleList.forLanguageTags] takes. */
    val languageTags: String
) {
    System(""),
    German("de"),
    English("en");

    companion object {
        /** Only the first language counts, and one the app does not offer counts as [System]. */
        fun fromLanguageTags(tags: String): AppLanguage {
            val language = tags.substringBefore(',').substringBefore('-')
            return entries.find { it != System && it.languageTags == language } ?: System
        }
    }
}
