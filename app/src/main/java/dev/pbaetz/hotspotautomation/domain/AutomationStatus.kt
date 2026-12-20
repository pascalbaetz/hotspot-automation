package dev.pbaetz.hotspotautomation.domain

/** What the Automation is doing, as shown on the screen. */
sealed interface AutomationStatus {
    data object NoSession : AutomationStatus

    data object InSession : AutomationStatus
}
