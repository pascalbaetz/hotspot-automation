package dev.pbaetz.hotspotautomation.ui.start.triggerdevice

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Device
import kotlinx.coroutines.launch

private const val SHEET_HEIGHT_FRACTION = 0.7f

/** Closes itself after a device has been chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChooseDeviceSheet(
    triggerDevice: Device?,
    devices: List<Device>,
    onChooseDevice: (Device) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState =
        rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )
    val scope = rememberCoroutineScope()
    val query = rememberTextFieldState()
    val matches = devices.filter { it.name.contains(query.text.trim(), ignoreCase = true) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                // A fixed height, so that the sheet does not jump while the list is filtered
                .fillMaxHeight(SHEET_HEIGHT_FRACTION)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.trigger_device_choose), style = MaterialTheme.typography.titleLarge)
            SearchField(query)
            if (matches.isEmpty()) {
                Text(stringResource(R.string.no_matching_devices))
            }
            LazyColumn(modifier = Modifier.weight(1f).selectableGroup()) {
                items(matches, key = Device::address) { device ->
                    DeviceRow(
                        name = device.name,
                        selected = device.address == triggerDevice?.address,
                        onClick = {
                            onChooseDevice(device)
                            scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
                        }
                    )
                }
            }
        }
    }
}

/** Lower than Material's text fields, which are at least 56 dp high. */
@Composable
private fun SearchField(state: TextFieldState, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.search)
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant
    BasicTextField(
        state = state,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorator = { innerTextField ->
            Row(
                modifier = Modifier
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .heightIn(min = 40.dp)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = hintColor
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (state.text.isEmpty()) {
                        Text(text = label, color = hintColor, style = MaterialTheme.typography.bodyMedium)
                    }
                    innerTextField()
                }
            }
        }
    )
}

@Composable
private fun DeviceRow(name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(name)
    }
}
