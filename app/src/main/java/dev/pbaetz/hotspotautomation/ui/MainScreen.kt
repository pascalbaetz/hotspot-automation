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
        actions = MainScreenActions(
            onToggleAutomation = viewModel::setAutomationEnabled,
            onToggleNotifications = viewModel::setNotificationsEnabled,
            onChooseDevice = viewModel::chooseTriggerDevice,
            onChooseLanguage = viewModel::chooseLanguage,
            onDismissAutoTurnOffHint = viewModel::dismissAutoTurnOffHint,
            onOpenQuickSettings = viewModel::openQuickSettings,
            onStartTest = viewModel::startTest
        ),
        modifier = modifier
    )
}

/** Everything the user can do on the screen. */
@Immutable
private data class MainScreenActions(
    val onToggleAutomation: (Boolean) -> Unit = {},
    val onToggleNotifications: (Boolean) -> Unit = {},
    val onChooseDevice: (Device) -> Unit = {},
    val onChooseLanguage: (AppLanguage) -> Unit = {},
    val onDismissAutoTurnOffHint: () -> Unit = {},
    val onOpenQuickSettings: () -> Unit = {},
    val onStartTest: () -> Unit = {}
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(uiState: MainUiState?, actions: MainScreenActions, modifier: Modifier = Modifier) {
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
        if (uiState != null) MainContent(uiState, actions, Modifier.padding(innerPadding))
    }
}

@Composable
private fun MainContent(uiState: MainUiState, actions: MainScreenActions, modifier: Modifier = Modifier) {
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    val pairedDevices = uiState.pairedDevices
    val devices = (pairedDevices as? PairedDevices.Available)?.devices.orEmpty()
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Status and Trigger Device always come first, with only the hint that explains the
        // status in between. The other settings follow below them.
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
        AutomationSwitch(enabled = uiState.automationEnabled, onChange = actions.onToggleAutomation)
        TestSection(
            test = uiState.test,
            availability = uiState.testAvailability,
            onStartTest = actions.onStartTest,
            onOpenQuickSettings = actions.onOpenQuickSettings
        )
        NotificationsSection(enabled = uiState.notificationsEnabled, onChange = actions.onToggleNotifications)
        LanguageSection(language = uiState.language, onChooseLanguage = actions.onChooseLanguage)
    }
}

private val previewCar = Device("00:00:00:00:00:01", "Car")

private val previewState = MainUiState(
    status = ShownStatus.Ready,
    missingPrerequisites = emptyList(),
    automationEnabled = true,
    notificationsEnabled = true,
    triggerDevice = previewCar,
    pairedDevices = PairedDevices.Available(listOf(previewCar, Device("00:00:00:00:00:02", "Headphones"))),
    language = AppLanguage.System,
    showAutoTurnOffHint = false,
    lastFailedToggle = null,
    test = HotspotTest.Finished(TestResult.Passed),
    testAvailability = TestAvailability.Available
)

@Preview
@Composable
private fun ReadyPreview() {
    HotspotAutomationTheme {
        MainScreen(uiState = previewState.copy(showAutoTurnOffHint = true), actions = MainScreenActions())
    }
}

@Preview
@Composable
private fun PausedPreview() {
    HotspotAutomationTheme {
        MainScreen(
            uiState = previewState.copy(
                status = ShownStatus.Paused,
                automationEnabled = false,
                test = HotspotTest.None
            ),
            actions = MainScreenActions()
        )
    }
}

@Preview
@Composable
private fun InSessionPreview() {
    HotspotAutomationTheme {
        MainScreen(
            uiState = previewState.copy(
                status = ShownStatus.InSession,
                test = HotspotTest.None,
                testAvailability = TestAvailability.DuringSession
            ),
            actions = MainScreenActions()
        )
    }
}

@Preview(heightDp = 1400)
@Composable
private fun BlockedPreview() {
    HotspotAutomationTheme {
        MainScreen(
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
            actions = MainScreenActions()
        )
    }
}

@Preview
@Composable
private fun LastErrorPreview() {
    HotspotAutomationTheme {
        MainScreen(
            uiState = previewState.copy(
                lastFailedToggle = FailedToggle(Toggle.TurnOn, SwitchFailure.TileNotFound),
                test = HotspotTest.Waiting
            ),
            actions = MainScreenActions()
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
