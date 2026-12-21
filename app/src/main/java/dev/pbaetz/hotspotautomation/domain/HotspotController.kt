package dev.pbaetz.hotspotautomation.domain

import kotlinx.coroutines.flow.Flow

/**
 * Observes and switches the phone's Wi-Fi hotspot. Turning it on or off is a request for a target
 * state, never a blind toggle.
 */
interface HotspotController {
    /** Whether the hotspot is on. Emits the current state first, then every change, also a quick off and on. */
    val isOn: Flow<Boolean>

    /**
     * Does nothing if the hotspot is already on. Returns [SwitchResult.Switched] once the hotspot is
     * observed to be on, or why that did not happen.
     */
    suspend fun turnOn(): SwitchResult

    /** Like [turnOn], for turning it off. */
    suspend fun turnOff(): SwitchResult
}
