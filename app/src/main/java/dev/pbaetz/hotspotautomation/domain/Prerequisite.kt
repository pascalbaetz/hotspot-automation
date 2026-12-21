package dev.pbaetz.hotspotautomation.domain

/** Something the Automation needs in order to work, in the order the screen lists them. */
enum class Prerequisite {
    /** The accessibility service that taps the hotspot tile is enabled. */
    AccessibilityService,

    /** The "Nearby devices" permission, without which the app learns of no Bluetooth connection. */
    BluetoothPermission,

    /** A Trigger Device has been chosen. */
    TriggerDeviceChosen,

    /** The Trigger Device is still paired with the phone. */
    TriggerDevicePaired
}
