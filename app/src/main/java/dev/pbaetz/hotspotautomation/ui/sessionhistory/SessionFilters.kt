package dev.pbaetz.hotspotautomation.ui.sessionhistory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Device

/** One row of chips per filter. The one for the Trigger Device is left out without [triggerDevices]. */
@Composable
internal fun SessionFilters(
    failedOnly: Boolean,
    triggerDevices: List<Device>,
    triggerDevice: Device?,
    onShowFailedOnly: (Boolean) -> Unit,
    onShowTriggerDevice: (Device?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ChoiceRow {
            Choice(stringResource(R.string.session_filter_all), !failedOnly, onClick = { onShowFailedOnly(false) })
            Choice(stringResource(R.string.session_filter_failed), failedOnly, onClick = { onShowFailedOnly(true) })
        }
        if (triggerDevices.isNotEmpty()) {
            ChoiceRow {
                Choice(
                    label = stringResource(R.string.session_filter_all_devices),
                    selected = triggerDevice == null,
                    onClick = { onShowTriggerDevice(null) }
                )
                triggerDevices.forEach { device ->
                    Choice(
                        label = device.name,
                        selected = device.address == triggerDevice?.address,
                        onClick = { onShowTriggerDevice(device) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(modifier: Modifier = Modifier, choices: @Composable () -> Unit) {
    FlowRow(modifier = modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { choices() }
}

/** Announced as a radio button and not as a checkbox, because exactly one per row is selected. */
@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        modifier = modifier.semantics { role = Role.RadioButton }
    )
}
