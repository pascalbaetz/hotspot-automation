package dev.pbaetz.hotspotautomation.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.domain.Prerequisite

/** A few words that name the prerequisite, also in a notification. */
@get:StringRes
val Prerequisite.shortName: Int
    get() = when (this) {
        Prerequisite.AccessibilityService -> R.string.prerequisite_accessibility_service
        Prerequisite.BluetoothPermission -> R.string.prerequisite_bluetooth_permission
        Prerequisite.HotspotTile -> R.string.prerequisite_hotspot_tile
        Prerequisite.TriggerDeviceChosen -> R.string.prerequisite_trigger_device_chosen
        Prerequisite.TriggerDevicePaired -> R.string.prerequisite_trigger_device_paired
    }

/** What the screen offers to fix the prerequisites that Android's settings cannot fix alone. */
@Immutable
data class PrerequisiteFixes(
    /** The Trigger Device's name, for when it is no longer paired. */
    val triggerDeviceName: String?,
    /** Null if no device can be chosen, because none is paired or Bluetooth is off. */
    val onChooseTriggerDevice: (() -> Unit)?,
    val onOpenQuickSettings: () -> Unit
)

/** Each missing prerequisite with a short explanation and buttons to the closest matching setting. */
@Composable
fun MissingPrerequisites(missing: List<Prerequisite>, fixes: PrerequisiteFixes, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.prerequisites_missing_title), style = MaterialTheme.typography.labelLarge)
        for (prerequisite in missing) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(prerequisite.shortName), style = MaterialTheme.typography.titleMedium)
                when (prerequisite) {
                    // Asks for the permission, and points to the app settings once Android no longer asks.
                    Prerequisite.BluetoothPermission -> BluetoothPermissionRequest()

                    Prerequisite.AccessibilityService -> AccessibilityServiceFix()

                    // Only the accessibility service can open Quick Settings.
                    Prerequisite.HotspotTile -> PrerequisiteFix(
                        explanation = stringResource(R.string.prerequisite_hotspot_tile_explanation),
                        action = R.string.prerequisite_hotspot_tile_open,
                        onAction = fixes.onOpenQuickSettings.takeUnless { Prerequisite.AccessibilityService in missing }
                    )

                    Prerequisite.TriggerDeviceChosen -> TriggerDeviceFix(
                        explanation = stringResource(R.string.prerequisite_trigger_device_chosen_explanation),
                        onChooseTriggerDevice = fixes.onChooseTriggerDevice
                    )

                    Prerequisite.TriggerDevicePaired -> TriggerDeviceFix(
                        explanation = stringResource(
                            R.string.prerequisite_trigger_device_paired_explanation,
                            fixes.triggerDeviceName.orEmpty()
                        ),
                        onChooseTriggerDevice = fixes.onChooseTriggerDevice
                    )
                }
            }
        }
    }
}

@Composable
private fun AccessibilityServiceFix(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.prerequisite_accessibility_service_explanation),
            style = MaterialTheme.typography.bodyMedium
        )
        Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
            Text(stringResource(R.string.prerequisite_accessibility_service_open))
        }
        // Android restricts accessibility for apps from outside an app store until it is allowed there.
        OutlinedButton(onClick = { context.openAppSettings() }) {
            Text(stringResource(R.string.open_app_settings))
        }
    }
}

/** Offers to choose a different Trigger Device if one can be chosen, and the Bluetooth settings to pair one. */
@Composable
private fun TriggerDeviceFix(explanation: String, onChooseTriggerDevice: (() -> Unit)?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(explanation, style = MaterialTheme.typography.bodyMedium)
        if (onChooseTriggerDevice != null) {
            Button(onClick = onChooseTriggerDevice) {
                Text(stringResource(R.string.trigger_device_choose))
            }
        }
        OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }) {
            Text(stringResource(R.string.open_bluetooth_settings))
        }
    }
}

/** Shows the button only if [onAction] is given. */
@Composable
private fun PrerequisiteFix(
    explanation: String,
    @StringRes action: Int,
    onAction: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(explanation, style = MaterialTheme.typography.bodyMedium)
        if (onAction != null) {
            Button(onClick = onAction) {
                Text(stringResource(action))
            }
        }
    }
}

fun Context.openAppSettings() {
    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
}
