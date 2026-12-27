package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Reminder

/**
 * A Reminder as the user sees it on the current day.
 *
 * @property due whether it is turned on, open and in its Reminder Window
 */
data class ListedReminder(val reminder: Reminder, val open: Boolean, val due: Boolean)
