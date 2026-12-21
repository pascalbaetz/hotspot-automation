package dev.pbaetz.hotspotautomation.domain

/**
 * Checks the prerequisites that concern the phone rather than the Trigger Device: the accessibility
 * service, the Bluetooth permission and the hotspot tile.
 */
fun interface Prerequisites {
    /** The ones missing right now. Android announces no changes, so ask again to notice them. */
    fun missing(): Set<Prerequisite>
}
