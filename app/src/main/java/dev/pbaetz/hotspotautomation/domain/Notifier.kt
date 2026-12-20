package dev.pbaetz.hotspotautomation.domain

/** Tells the user what the Automation has done. Whether notifications are wanted is decided by the caller. */
interface Notifier {
    /** The Automation has turned the hotspot on. */
    fun hotspotTurnedOn()

    /** The Automation has turned the hotspot off. */
    fun hotspotTurnedOff()
}
