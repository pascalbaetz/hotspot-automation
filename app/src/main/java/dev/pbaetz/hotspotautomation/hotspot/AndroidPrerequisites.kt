package dev.pbaetz.hotspotautomation.hotspot

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.domain.Prerequisites
import javax.inject.Inject

class AndroidPrerequisites @Inject constructor(@param:ApplicationContext private val context: Context) :
    Prerequisites {
    override fun missing(): Set<Prerequisite> = buildSet {
        if (!accessibilityServiceEnabled()) add(Prerequisite.AccessibilityService)
        if (!bluetoothPermissionGranted()) add(Prerequisite.BluetoothPermission)
        if (hotspotTileActive() == false) add(Prerequisite.HotspotTile)
    }

    private fun accessibilityServiceEnabled(): Boolean = context.getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { info ->
            val service = info.resolveInfo.serviceInfo
            service.packageName == context.packageName && service.name == HotspotAccessibilityService::class.java.name
        }

    private fun bluetoothPermissionGranted() =
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

    /**
     * Reads System UI's list of active tiles, a comma-separated list of tile specs. Null if the phone
     * cannot tell: the setting is not public, and it is empty until the user first edits the tiles.
     * Unknown counts as active, so that a wrong guess never blocks the Automation.
     */
    private fun hotspotTileActive(): Boolean? = runCatching {
        Settings.Secure.getString(context.contentResolver, QS_TILES_SETTING)
    }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?.split(',')
        ?.any { it.trim() == HOTSPOT_TILE_SPEC }

    private companion object {
        const val QS_TILES_SETTING = "sysui_qs_tiles"
        const val HOTSPOT_TILE_SPEC = "hotspot"
    }
}
