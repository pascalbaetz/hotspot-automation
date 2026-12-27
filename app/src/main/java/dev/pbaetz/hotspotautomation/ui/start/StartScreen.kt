package dev.pbaetz.hotspotautomation.ui.start

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.data.PairedDevices
import dev.pbaetz.hotspotautomation.data.SwitchFailure
import dev.pbaetz.hotspotautomation.data.Toggle
import dev.pbaetz.hotspotautomation.domain.HotspotTest
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.domain.TestResult
import dev.pbaetz.hotspotautomation.ui.Page
import dev.pbaetz.hotspotautomation.ui.PageColumn
import dev.pbaetz.hotspotautomation.ui.start.triggerdevice.TriggerDeviceSection
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme

@Composable
fun StartScreen(viewModel: StartViewModel, onOpenSessionHistory: () -> Unit, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Also runs after the permission dialog closes and when the user returns from the settings.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    StartScreen(
        uiState = uiState,
        actions = StartScreenActions(
            onToggleAutomation = viewModel::setAutomationEnabled,
            onChooseDevice = viewModel::chooseTriggerDevice,
            onDismissAutoTurnOffHint = viewModel::dismissAutoTurnOffHint,
            onOpenQuickSettings = viewModel::openQuickSettings,
            onStartTest = viewModel::startTest,
            onOpenSessionHistory = onOpenSessionHistory
        ),
        modifier = modifier
    )
}

/** Everything the user can do on the screen. */
@Immutable
private data class StartScreenActions(
    val onToggleAutomation: (Boolean) -> Unit = {},
    val onChooseDevice: (Device) -> Unit = {},
    val onDismissAutoTurnOffHint: () -> Unit = {},
    val onOpenQuickSettings: () -> Unit = {},
    val onStartTest: () -> Unit = {},
    val onOpenSessionHistory: () -> Unit = {}
)

@Composable
private fun StartScreen(uiState: StartUiState?, actions: StartScreenActions, modifier: Modifier = Modifier) {
    Page(
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppLogo()
                Text(stringResource(R.string.app_name))
            }
        },
        modifier = modifier
    ) { padding ->
        if (uiState != null) {
            NotificationPermissionRequest(notificationsEnabled = uiState.notificationsEnabled)
            StartContent(uiState, actions, padding)
        }
    }
}

@Composable
private fun StartContent(uiState: StartUiState, actions: StartScreenActions, padding: PaddingValues) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val pairedDevices = uiState.pairedDevices
    val devices = (pairedDevices as? PairedDevices.Available)?.devices.orEmpty()
    PageColumn(padding) {
        // Status and Trigger Device always come first, with only the hint that explains the
        // status in between. The rest follows below them.
        StatusCard(
            status = uiState.status,
            missing = uiState.missingPrerequisites,
            lastFailedToggle = uiState.lastFailedToggle,
            fixes = PrerequisiteFixes(
                triggerDeviceName = uiState.triggerDevice?.name,
                onChooseTriggerDevice = if (devices.isEmpty()) null else ({ sheetOpen = true })
            ),
            onOpenQuickSettings = actions.onOpenQuickSettings
        )
        if (uiState.showAutoTurnOffHint) AutoTurnOffHint(onDismiss = actions.onDismissAutoTurnOffHint)
        TriggerDeviceSection(
            triggerDevice = uiState.triggerDevice,
            devices = devices,
            sheetOpen = sheetOpen,
            onSheetOpenChange = { sheetOpen = it },
            onChooseDevice = actions.onChooseDevice
        )
        when (pairedDevices) {
            // The status asks for the permission.
            PairedDevices.PermissionMissing -> Unit

            PairedDevices.BluetoothOff -> Text(stringResource(R.string.bluetooth_off))

            is PairedDevices.Available -> if (pairedDevices.devices.isEmpty()) {
                Text(stringResource(R.string.no_paired_devices))
            }
        }
        LastSessionCard(lastSession = uiState.lastSession, onOpenHistory = actions.onOpenSessionHistory)
        AutomationSwitch(enabled = uiState.automationEnabled, onChange = actions.onToggleAutomation)
        TestSection(
            test = uiState.test,
            availability = uiState.testAvailability,
            onStartTest = actions.onStartTest,
            onOpenQuickSettings = actions.onOpenQuickSettings
        )
    }
}

private val previewCar = Device("00:00:00:00:00:01", "Car")

private val previewState = StartUiState(
    status = ShownStatus.Ready,
    missingPrerequisites = emptyList(),
    automationEnabled = true,
    notificationsEnabled = true,
    triggerDevice = previewCar,
    pairedDevices = PairedDevices.Available(listOf(previewCar, Device("00:00:00:00:00:02", "Headphones"))),
    showAutoTurnOffHint = false,
    lastFailedToggle = null,
    lastSession = null,
    test = HotspotTest.Finished(TestResult.Passed),
    testAvailability = TestAvailability.Available
)

@Preview
@Composable
private fun ReadyPreview() {
    HotspotAutomationTheme {
        StartScreen(uiState = previewState.copy(showAutoTurnOffHint = true), actions = StartScreenActions())
    }
}

@Preview
@Composable
private fun PausedPreview() {
    HotspotAutomationTheme {
        StartScreen(
            uiState = previewState.copy(
                status = ShownStatus.Paused,
                automationEnabled = false,
                test = HotspotTest.None
            ),
            actions = StartScreenActions()
        )
    }
}

@Preview
@Composable
private fun InSessionPreview() {
    HotspotAutomationTheme {
        StartScreen(
            uiState = previewState.copy(
                status = ShownStatus.InSession,
                test = HotspotTest.None,
                testAvailability = TestAvailability.DuringSession
            ),
            actions = StartScreenActions()
        )
    }
}

@Preview(heightDp = 1400)
@Composable
private fun BlockedPreview() {
    HotspotAutomationTheme {
        StartScreen(
            uiState = previewState.copy(
                status = ShownStatus.Blocked,
                missingPrerequisites = listOf(
                    Prerequisite.AccessibilityService,
                    Prerequisite.TriggerDevicePaired
                ),
                pairedDevices = PairedDevices.Available(listOf(Device("00:00:00:00:00:02", "Headphones"))),
                test = HotspotTest.Finished(TestResult.SwitchFailed(SwitchFailure.AccessibilityServiceNotRunning)),
                testAvailability = TestAvailability.PrerequisiteMissing
            ),
            actions = StartScreenActions()
        )
    }
}

@Preview
@Composable
private fun LastErrorPreview() {
    HotspotAutomationTheme {
        StartScreen(
            uiState = previewState.copy(
                lastFailedToggle = FailedToggle(Toggle.TurnOn, SwitchFailure.TileNotFound),
                test = HotspotTest.Waiting
            ),
            actions = StartScreenActions()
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
