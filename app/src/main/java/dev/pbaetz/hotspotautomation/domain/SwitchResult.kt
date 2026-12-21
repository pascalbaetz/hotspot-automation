package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.SwitchFailure

/** The outcome of asking [HotspotController] to turn the hotspot on or off. */
sealed interface SwitchResult {
    /** The hotspot is observed to be in the requested state. */
    data object Switched : SwitchResult

    data class Failed(val reason: SwitchFailure) : SwitchResult
}
