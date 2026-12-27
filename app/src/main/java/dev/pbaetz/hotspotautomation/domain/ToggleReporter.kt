package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.data.Toggle
import kotlinx.coroutines.flow.first

/** Tells the user what [HotspotAutomation] has done, unless they have turned notifications off. */
internal class ToggleReporter(private val notifier: Notifier, private val deviceRepository: DeviceRepository) {
    /**
     * Notifies about the outcome of [toggle]. A failure is kept as the last one until a toggle works
     * again, also if the user has turned notifications off. Then its notification goes as well.
     */
    suspend fun report(toggle: Toggle, result: SwitchResult) {
        val failure = (result as? SwitchResult.Failed)?.reason
        // Also with notifications turned off: a notification from before would otherwise stay.
        if (failure == null && deviceRepository.lastFailedToggle.first() != null) notifier.dismissFailure()
        deviceRepository.saveLastFailedToggle(failure?.let { FailedToggle(toggle, it) })
        notify {
            when (toggle) {
                Toggle.TurnOn -> if (failure == null) hotspotTurnedOn() else turningOnFailed(failure)
                Toggle.TurnOff -> if (failure == null) hotspotTurnedOff() else turningOffFailed(failure)
            }
        }
    }

    /** Notifies that no Session has started, because [missing] are missing. */
    suspend fun reportMissing(missing: Set<Prerequisite>) = notify { prerequisitesMissing(missing) }

    private suspend fun notify(send: Notifier.() -> Unit) {
        if (deviceRepository.notificationsEnabled.first()) notifier.send()
    }
}
