package dev.pbaetz.hotspotautomation.hotspot

/** Opens Quick Settings for the user, so that they can add the hotspot tile. */
fun interface QuickSettingsPanel {
    /** Does nothing while the accessibility service is not running, because only it can open them. */
    fun open()
}
