package dev.pbaetz.hotspotautomation.data

import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * A device that has been chosen as the Trigger Device at some point. Rows are never deleted. That at
 * most one of them is [active] is ensured by [DefaultDeviceRepository], not by the schema.
 *
 * @property name kept from when the device was last chosen, because Android only reveals it while
 *   Bluetooth is on and the permission is granted.
 */
@Entity(tableName = "trigger_devices")
data class TriggerDeviceEntity(@PrimaryKey val address: String, val name: String, val active: Boolean)
