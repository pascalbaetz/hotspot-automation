package dev.pbaetz.hotspotautomation.domain

import dev.pbaetz.hotspotautomation.data.SwitchFailure

/** Remembers what it was told, in order. */
class FakeNotifier : Notifier {
    val sent = mutableListOf<Notice>()

    /** The reason each [Notice.TurningOnFailed] and [Notice.TurningOffFailed] gave. */
    val failureReasons = mutableListOf<SwitchFailure>()

    /** What each [Notice.PrerequisitesMissing] named. */
    val missingPrerequisites = mutableListOf<Set<Prerequisite>>()

    override fun hotspotTurnedOn() {
        sent += Notice.TurnedOn
    }

    override fun hotspotTurnedOff() {
        sent += Notice.TurnedOff
    }

    override fun turningOnFailed(reason: SwitchFailure) {
        sent += Notice.TurningOnFailed
        failureReasons += reason
    }

    override fun turningOffFailed(reason: SwitchFailure) {
        sent += Notice.TurningOffFailed
        failureReasons += reason
    }

    override fun prerequisitesMissing(missing: Set<Prerequisite>) {
        sent += Notice.PrerequisitesMissing
        missingPrerequisites += missing
    }

    override fun dismissFailure() {
        sent += Notice.FailureDismissed
    }

    enum class Notice { TurnedOn, TurnedOff, TurningOnFailed, TurningOffFailed, PrerequisitesMissing, FailureDismissed }
}
