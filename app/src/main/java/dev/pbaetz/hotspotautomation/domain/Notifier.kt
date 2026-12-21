package dev.pbaetz.hotspotautomation.domain

/** Tells the user what the Automation has done. Whether notifications are wanted is decided by the caller. */
interface Notifier {
    /** The Automation has turned the hotspot on. */
    fun hotspotTurnedOn()

    /** The Automation has turned the hotspot off. */
    fun hotspotTurnedOff()

    /** Turning the hotspot on has failed twice; the Automation tries again in the next Session. */
    fun turningOnFailed()

    /** Turning an Owned Hotspot off has failed twice; it may still be on. */
    fun turningOffFailed()

    /** The Trigger Device has connected, but the Automation cannot work because [missing] are missing. */
    fun prerequisitesMissing(missing: Set<Prerequisite>)

    /** Removes the notification about a failure, because turning the hotspot on or off works again. */
    fun dismissFailure()
}
