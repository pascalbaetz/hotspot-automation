package dev.pbaetz.hotspotautomation.data

/** What a Session did with the hotspot. A Release changes nothing about it. */
sealed interface SessionOutcome {
    data object TurnedOn : SessionOutcome

    /** The hotspot was on without the Automation, so there was nothing to do. */
    data object AlreadyOn : SessionOutcome

    data class TurningOnFailed(val reason: SwitchFailure) : SessionOutcome

    /** The Automation had turned the hotspot on, but could not turn it off again. */
    data class TurningOffFailed(val reason: SwitchFailure) : SessionOutcome
}
