package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.data.Toggle
import kotlin.time.Duration
import kotlinx.coroutines.delay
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

    /** How long [turnOn] and [turnOff] take, during which other events can come in, like with the real one. */
    var switchDuration = Duration.ZERO

    /** How many of the next calls to [turnOn] and [turnOff] fail, leaving the hotspot as it is. */
    var failures = 0

    /** Why they fail. */
    var failureReason = SwitchFailure.NoResponse

    /** Every call to [turnOn] and [turnOff], in order. */
    val attempts = mutableListOf<Toggle>()

    override suspend fun turnOn(): SwitchResult {
        delay(switchDuration)
        attempts += Toggle.TurnOn
        if (fails()) return SwitchResult.Failed(failureReason)
        if (!on) {
            on = true
            whileTurningOn()
        }
        return SwitchResult.Switched
    }

    override suspend fun turnOff(): SwitchResult {
        delay(switchDuration)
        attempts += Toggle.TurnOff
        if (fails()) return SwitchResult.Failed(failureReason)
        on = false
        return SwitchResult.Switched
    }

    private fun fails() = (failures > 0).also { if (it) failures-- }

    private companion object {
        const val BUFFER = 64
    }
}
