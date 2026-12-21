package dev.pbaetz.hotspotautomation.hotspot

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.PackageManager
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
    }

    private fun accessibilityServiceEnabled(): Boolean = context.getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { info ->
            val service = info.resolveInfo.serviceInfo
            service.packageName == context.packageName && service.name == HotspotAccessibilityService::class.java.name
        }

    private fun bluetoothPermissionGranted() =
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
}
