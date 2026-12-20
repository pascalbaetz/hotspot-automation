package dev.pbaetz.hotspotautomation.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.PairedDevices
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme
import kotlinx.coroutines.launch

private const val SHEET_HEIGHT_FRACTION = 0.7f

@Composable
fun MainScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Also runs after the permission dialog closes and when the user returns from the settings.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    MainScreen(uiState = uiState, onChooseDevice = viewModel::chooseTriggerDevice, modifier = modifier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(uiState: MainUiState?, onChooseDevice: (Device) -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }
    ) { innerPadding ->
        if (uiState != null) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val pairedDevices = uiState.pairedDevices
                TriggerDeviceChooser(
                    triggerDevice = uiState.triggerDevice,
                    devices = (pairedDevices as? PairedDevices.Available)?.devices.orEmpty(),
                    onChooseDevice = onChooseDevice
                )
                when (pairedDevices) {
                    PairedDevices.PermissionMissing -> PermissionRequest()

                    PairedDevices.BluetoothOff -> Text(stringResource(R.string.bluetooth_off))

                    is PairedDevices.Available -> if (pairedDevices.devices.isEmpty()) {
                        Text(stringResource(R.string.no_paired_devices))
                    }
                }
            }
        }
    }
}

/**
 * Shows the Trigger Device. Tapping it opens a sheet to choose one of the [devices], unless there
 * are none.
 */
@Composable
private fun TriggerDeviceChooser(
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

/** Closes itself after a device has been chosen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseDeviceSheet(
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

@Composable
private fun PermissionRequest(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // After repeated denials, Android ignores further requests, and only the settings still help.
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.bluetooth_permission_explanation))
        Button(onClick = { launcher.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
            Text(stringResource(R.string.bluetooth_permission_grant))
        }
        if (denied) {
            Text(stringResource(R.string.bluetooth_permission_denied))
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                    )
                }
            ) {
                Text(stringResource(R.string.open_app_settings))
            }
        }
    }
}

@Preview
@Composable
private fun DevicesPreview() {
    val car = Device("00:00:00:00:00:01", "Car")
    val headphones = Device("00:00:00:00:00:02", "Headphones")
    HotspotAutomationTheme {
        MainScreen(
            uiState = MainUiState(car, PairedDevices.Available(listOf(car, headphones))),
            onChooseDevice = {}
        )
    }
}

@Preview
@Composable
private fun PermissionMissingPreview() {
    HotspotAutomationTheme {
        MainScreen(uiState = MainUiState(null, PairedDevices.PermissionMissing), onChooseDevice = {})
    }
}
