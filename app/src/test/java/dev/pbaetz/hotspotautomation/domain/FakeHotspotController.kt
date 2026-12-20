package dev.pbaetz.hotspotautomation.domain

import kotlinx.coroutines.flow.MutableSharedFlow

/** Reaches the requested state at once. Like the real one, it reports every change, however fast. */
class FakeHotspotController : HotspotController {
    override val isOn = MutableSharedFlow<Boolean>(replay = 1, extraBufferCapacity = BUFFER).apply { tryEmit(false) }

    /** Setting it switches the hotspot from outside the app. */
    var on: Boolean
        get() = isOn.replayCache.last()
        set(value) {
            isOn.tryEmit(value)
        }

    /** Runs after the hotspot has come on, before [turnOn] returns. */
    var whileTurningOn: () -> Unit = {}

    override suspend fun turnOn(): Boolean {
        if (!on) {
            on = true
            whileTurningOn()
        }
        return true
    }

    override suspend fun turnOff(): Boolean {
        on = false
        return true
    }

    private companion object {
        const val BUFFER = 64
    }
}
