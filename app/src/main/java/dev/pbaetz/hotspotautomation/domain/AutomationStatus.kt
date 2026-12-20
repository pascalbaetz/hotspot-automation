package dev.pbaetz.hotspotautomation.domain

/** What the Automation is doing, as shown on the screen. */
sealed interface AutomationStatus {
    data object NoSession : AutomationStatus

    /** The Automation is paused, so the Trigger Device connecting does nothing. */
    data object Paused : AutomationStatus

    data object InSession : AutomationStatus

    /** A Session is running, but after a Release the Automation leaves the hotspot alone until the next one. */
    data object Released : AutomationStatus
}
