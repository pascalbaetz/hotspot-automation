package dev.pbaetz.hotspotautomation.domain

/** Remembers what it was told, in order. */
class FakeNotifier : Notifier {
    val sent = mutableListOf<Notice>()

    override fun hotspotTurnedOn() {
        sent += Notice.TurnedOn
    }

    override fun hotspotTurnedOff() {
        sent += Notice.TurnedOff
    }

    enum class Notice { TurnedOn, TurnedOff }
}
