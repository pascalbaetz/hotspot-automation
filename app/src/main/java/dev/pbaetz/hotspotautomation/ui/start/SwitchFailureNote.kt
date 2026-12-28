package dev.pbaetz.hotspotautomation.ui.start

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.SwitchFailure

/** One sentence on why the hotspot could not be switched, also in a notification. */
@get:StringRes
val SwitchFailure.explanation: Int
    get() = when (this) {
        SwitchFailure.AccessibilityServiceNotRunning -> R.string.switch_failure_accessibility_service
        SwitchFailure.TileNotFound -> R.string.switch_failure_tile_not_found
        SwitchFailure.NoResponse -> R.string.switch_failure_no_response
    }

/**
 * Says why the hotspot could not be switched. If the tile was missing, it offers to open Quick
 * Settings, where it can be added.
 */
@Composable
fun SwitchFailureNote(reason: SwitchFailure, onOpenQuickSettings: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(reason.explanation), style = MaterialTheme.typography.bodyMedium)
        if (reason == SwitchFailure.TileNotFound) {
            OutlinedButton(onClick = onOpenQuickSettings) {
                Text(stringResource(R.string.open_quick_settings))
            }
        }
    }
}
