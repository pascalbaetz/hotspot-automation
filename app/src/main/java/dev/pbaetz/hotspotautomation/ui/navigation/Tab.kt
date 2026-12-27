package dev.pbaetz.hotspotautomation.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import dev.pbaetz.hotspotautomation.R
import kotlinx.serialization.Serializable

/** The first page of the Start tab. */
@Serializable
data object StartNavKey : NavKey

/** The Session History, a page in the Start tab. */
@Serializable
data object SessionHistoryNavKey : NavKey

/** The first page of the Reminders tab. */
@Serializable
data object RemindersNavKey : NavKey

/** The first page of the Settings tab. */
@Serializable
data object SettingsNavKey : NavKey

/** The tabs in the order of the navigation bar. The app opens on the first one. */
enum class Tab(
    val key: NavKey,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
    @param:StringRes val title: Int
) {
    Start(StartNavKey, R.drawable.ic_home, R.drawable.ic_home_filled, R.string.tab_start),
    Reminders(
        RemindersNavKey,
        R.drawable.ic_notifications,
        R.drawable.ic_notifications_filled,
        R.string.tab_reminders
    ),
    Settings(SettingsNavKey, R.drawable.ic_settings, R.drawable.ic_settings_filled, R.string.tab_settings)
}
