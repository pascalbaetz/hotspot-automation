package dev.pbaetz.hotspotautomation.domain

import kotlinx.coroutines.flow.MutableStateFlow

/** Reaches the requested state at once. */
class FakeHotspotController : HotspotController {
    override val isOn = MutableStateFlow(false)

    override suspend fun turnOn(): Boolean {
        isOn.value = true
        return true
    }

    override suspend fun turnOff(): Boolean {
        isOn.value = false
        return true
    }
}
