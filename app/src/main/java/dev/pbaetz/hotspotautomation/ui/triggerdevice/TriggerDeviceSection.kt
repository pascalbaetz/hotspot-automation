package dev.pbaetz.hotspotautomation.ui.triggerdevice

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Device

/**
 * Shows the Trigger Device. Tapping it opens a sheet to choose one of the [devices], unless there
 * are none.
 */
@Composable
fun TriggerDeviceSection(
    triggerDevice: Device?,
    devices: List<Device>,
    onChooseDevice: (Device) -> Unit,
    modifier: Modifier = Modifier
) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    TriggerDeviceCard(
        triggerDevice = triggerDevice,
        onClick = if (devices.isEmpty()) null else ({ sheetOpen = true }),
        modifier = modifier
    )
    if (sheetOpen && devices.isNotEmpty()) {
        ChooseDeviceSheet(
            triggerDevice = triggerDevice,
            devices = devices,
            onChooseDevice = onChooseDevice,
            onDismiss = { sheetOpen = false }
        )
    }
}

/** Only looks tappable if [onClick] is given. */
@Composable
private fun TriggerDeviceCard(triggerDevice: Device?, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val clickable = if (onClick == null) {
        Modifier
    } else {
        Modifier.clickable(
            onClickLabel = stringResource(R.string.trigger_device_choose),
            role = Role.Button,
            onClick = onClick
        )
    }
    Card(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = clickable.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.trigger_device_title), style = MaterialTheme.typography.labelLarge)
                Text(
                    text = triggerDevice?.name ?: stringResource(R.string.trigger_device_none),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = stringResource(R.string.trigger_device_explanation),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (onClick != null) {
                Icon(painterResource(R.drawable.ic_unfold_more), contentDescription = null)
            }
        }
    }
}
