package dev.pbaetz.hotspotautomation.data

/**
 * The kind of a [SessionOutcome] as it is stored, by name, next to the reason of a failure. So the
 * names must stay the same.
 */
enum class StoredOutcome {
    TurnedOn,
    AlreadyOn,
    TurningOnFailed,
    TurningOffFailed;

    /** A failure stored without a known [reason] counts as [SwitchFailure.NoResponse]. */
    fun withReason(reason: SwitchFailure?): SessionOutcome = when (this) {
        TurnedOn -> SessionOutcome.TurnedOn
        AlreadyOn -> SessionOutcome.AlreadyOn
        TurningOnFailed -> SessionOutcome.TurningOnFailed(reason ?: SwitchFailure.NoResponse)
        TurningOffFailed -> SessionOutcome.TurningOffFailed(reason ?: SwitchFailure.NoResponse)
    }
}

val SessionOutcome.stored: StoredOutcome
    get() = when (this) {
        SessionOutcome.TurnedOn -> StoredOutcome.TurnedOn
        SessionOutcome.AlreadyOn -> StoredOutcome.AlreadyOn
        is SessionOutcome.TurningOnFailed -> StoredOutcome.TurningOnFailed
        is SessionOutcome.TurningOffFailed -> StoredOutcome.TurningOffFailed
    }

/** Null unless the outcome is a failure. */
val SessionOutcome.failureReason: SwitchFailure?
    get() = when (this) {
        SessionOutcome.TurnedOn, SessionOutcome.AlreadyOn -> null
        is SessionOutcome.TurningOnFailed -> reason
        is SessionOutcome.TurningOffFailed -> reason
    }
