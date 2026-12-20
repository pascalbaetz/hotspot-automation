package dev.pbaetz.hotspotautomation.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.PairedDevices
import dev.pbaetz.hotspotautomation.data.Toggle
import dev.pbaetz.hotspotautomation.domain.AutomationStatus
import dev.pbaetz.hotspotautomation.language.AppLanguage
import dev.pbaetz.hotspotautomation.ui.language.LanguageSection
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme
import dev.pbaetz.hotspotautomation.ui.triggerdevice.TriggerDeviceSection

@Composable
fun MainScreen(viewModel: MainViewModel, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Also runs after the permission dialog closes and when the user returns from the settings.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    MainScreen(
        uiState = uiState,
        onToggleAutomation = viewModel::setAutomationEnabled,
        onToggleNotifications = viewModel::setNotificationsEnabled,
        onChooseDevice = viewModel::chooseTriggerDevice,
        onChooseLanguage = viewModel::chooseLanguage,
        onDismissAutoTurnOffHint = viewModel::dismissAutoTurnOffHint,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(
    uiState: MainUiState?,
    onToggleAutomation: (Boolean) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onChooseDevice: (Device) -> Unit,
    onChooseLanguage: (AppLanguage) -> Unit,
    onDismissAutoTurnOffHint: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppLogo()
                        Text(stringResource(R.string.app_name))
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState != null) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Status and Trigger Device always come first, with only the hint that explains the
                // status in between. The other settings follow below them.
                StatusCard(uiState.status, uiState.lastFailedToggle)
                if (uiState.showAutoTurnOffHint) AutoTurnOffHint(onDismiss = onDismissAutoTurnOffHint)
                val pairedDevices = uiState.pairedDevices
                TriggerDeviceSection(
                    triggerDevice = uiState.triggerDevice,
                    devices = (pairedDevices as? PairedDevices.Available)?.devices.orEmpty(),
                    onChooseDevice = onChooseDevice
                )
                when (pairedDevices) {
                    PairedDevices.PermissionMissing -> BluetoothPermissionRequest()

                    PairedDevices.BluetoothOff -> Text(stringResource(R.string.bluetooth_off))

                    is PairedDevices.Available -> if (pairedDevices.devices.isEmpty()) {
                        Text(stringResource(R.string.no_paired_devices))
                    }
                }
                AutomationSwitch(enabled = uiState.automationEnabled, onChange = onToggleAutomation)
                NotificationsSection(enabled = uiState.notificationsEnabled, onChange = onToggleNotifications)
                LanguageSection(language = uiState.language, onChooseLanguage = onChooseLanguage)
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
            uiState = MainUiState(
                AutomationStatus.InSession,
                automationEnabled = true,
                notificationsEnabled = true,
                car,
                PairedDevices.Available(listOf(car, headphones)),
                AppLanguage.System,
                showAutoTurnOffHint = true,
                lastFailedToggle = Toggle.TurnOn
            ),
            onToggleAutomation = {},
            onToggleNotifications = {},
            onChooseDevice = {},
            onChooseLanguage = {},
            onDismissAutoTurnOffHint = {}
        )
    }
}

@Preview
@Composable
private fun PermissionMissingPreview() {
    HotspotAutomationTheme {
        MainScreen(
            uiState = MainUiState(
                AutomationStatus.NoSession,
                automationEnabled = true,
                notificationsEnabled = true,
                null,
                PairedDevices.PermissionMissing,
                AppLanguage.German,
                showAutoTurnOffHint = false,
                lastFailedToggle = null
            ),
            onToggleAutomation = {},
            onToggleNotifications = {},
            onChooseDevice = {},
            onChooseLanguage = {},
            onDismissAutoTurnOffHint = {}
        )
    }
}

@Preview
@Composable
private fun PausedPreview() {
    val car = Device("00:00:00:00:00:01", "Car")
    HotspotAutomationTheme {
        MainScreen(
            uiState = MainUiState(
                AutomationStatus.Paused,
                automationEnabled = false,
                notificationsEnabled = true,
                car,
                PairedDevices.Available(listOf(car)),
                AppLanguage.System,
                showAutoTurnOffHint = false,
                lastFailedToggle = null
            ),
            onToggleAutomation = {},
            onToggleNotifications = {},
            onChooseDevice = {},
            onChooseLanguage = {},
            onDismissAutoTurnOffHint = {}
        )
    }
}

/**
 * The launcher icon, cut out as a circle like on the home screen. The layers of an adaptive icon are
 * larger than what the launcher shows, so they overflow the circle by half of its size.
 */
@Composable
private fun AppLogo(modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(32.dp).clip(CircleShape), contentAlignment = Alignment.Center) {
        // Decorative: the app name follows right after it.
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.requiredSize(48.dp))
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(48.dp))
    }
}
