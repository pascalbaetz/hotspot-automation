package dev.pbaetz.hotspotautomation.domain

/**
 * Checks the prerequisites that concern the phone rather than the Trigger Device: the accessibility
 * service and the Bluetooth permission. Whether the hotspot tile can be found only shows when Quick
 * Settings are open, so a failed switch reports it instead.
 */
fun interface Prerequisites {
    /** The ones missing right now. Android announces no changes, so ask again to notice them. */
    fun missing(): Set<Prerequisite>
}
