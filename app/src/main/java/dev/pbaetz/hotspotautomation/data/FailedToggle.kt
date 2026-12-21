package dev.pbaetz.hotspotautomation.data

/** What the Automation last failed to do with the hotspot, and why. */
data class FailedToggle(val toggle: Toggle, val reason: SwitchFailure)

/** Why the hotspot could not be switched. */
enum class SwitchFailure {
    /** The accessibility service, which taps the tile, was not running. */
    AccessibilityServiceNotRunning,

    /** Quick Settings opened, but the hotspot tile is not among the active tiles. */
    TileNotFound,

    /** The tile could not be tapped, or the hotspot did not switch in time after the tap. */
    NoResponse
}
