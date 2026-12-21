package dev.pbaetz.hotspotautomation.domain

/** Remembers what it was told, in order. */
class FakeNotifier : Notifier {
    val sent = mutableListOf<Notice>()

    /** What each [Notice.PrerequisitesMissing] named. */
    val missingPrerequisites = mutableListOf<Set<Prerequisite>>()

    override fun hotspotTurnedOn() {
        sent += Notice.TurnedOn
    }

    override fun hotspotTurnedOff() {
        sent += Notice.TurnedOff
    }

    override fun turningOnFailed() {
        sent += Notice.TurningOnFailed
    }

    override fun turningOffFailed() {
        sent += Notice.TurningOffFailed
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
