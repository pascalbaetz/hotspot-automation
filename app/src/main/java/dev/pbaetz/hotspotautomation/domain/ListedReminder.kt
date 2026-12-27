package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.Reminder

/** A Reminder as the user sees it on the current day. */
data class ListedReminder(val reminder: Reminder, val open: Boolean)
