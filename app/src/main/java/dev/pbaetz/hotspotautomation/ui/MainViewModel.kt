package dev.pbaetz.hotspotautomation.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.FailedToggle
import dev.pbaetz.hotspotautomation.data.HintRepository
import dev.pbaetz.hotspotautomation.data.PairedDevices
import dev.pbaetz.hotspotautomation.domain.AutomationStatus
import dev.pbaetz.hotspotautomation.domain.HotspotAutomation
import dev.pbaetz.hotspotautomation.domain.HotspotTest
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.domain.Prerequisites
import dev.pbaetz.hotspotautomation.hotspot.QuickSettingsPanel
import dev.pbaetz.hotspotautomation.language.AppLanguage
import dev.pbaetz.hotspotautomation.language.AppLanguageSetting
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The status at the top of the screen. */
enum class ShownStatus {
    /** The Automation is enabled, no Session runs, and nothing is missing. */
    Ready,

    /** The Automation is enabled and no Session runs, but a prerequisite is missing. */
    Blocked,
    Paused,
    InSession,

    /** A Session runs, but after a Release the Automation leaves the hotspot alone. */
    Released
}

/** Whether the user can start a test of switching the hotspot, or why not. */
enum class TestAvailability {
    Available,

    /** The test would interfere with the Session. */
    DuringSession,

    /** A prerequisite of the phone is missing, so the test would fail. */
    PrerequisiteMissing,

    /** A test is waiting or running. */
    TestRunning
}

data class MainUiState(
    val status: ShownStatus,
    /** All missing prerequisites, in the order to fix them, whatever the status. */
    val missingPrerequisites: List<Prerequisite>,
    val automationEnabled: Boolean,
    val notificationsEnabled: Boolean,
    val triggerDevice: Device?,
    val pairedDevices: PairedDevices,
    val language: AppLanguage,
    /** Whether to tell the user that Android may turn the hotspot off by itself. */
    val showAutoTurnOffHint: Boolean,
    /** What the Automation last failed to do, until turning the hotspot on or off works again. */
    val lastFailedToggle: FailedToggle?,
    val test: HotspotTest,
    val testAvailability: TestAvailability
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val deviceRepository: DeviceRepository,
    private val languageSetting: AppLanguageSetting,
    private val hints: HintRepository,
    prerequisites: Prerequisites,
    private val quickSettings: QuickSettingsPanel,
    private val automation: HotspotAutomation
) : ViewModel() {
    private val refreshCount = MutableStateFlow(0)

    /** Android announces no changes, so they are read again on every refresh. */
    private val phonePrerequisitesMissing = refreshCount.map { prerequisites.missing() }

    // Android has no listener for the app language, but changing it recreates the activity, which
    // refreshes the screen.
    private val language = MutableStateFlow(languageSetting.language)

    /** Null until everything has been loaded. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<MainUiState?> = combine(
        combine(
            automation.status,
            deviceRepository.automationEnabled,
            deviceRepository.notificationsEnabled,
            ::Triple
        ),
        combine(deviceRepository.triggerDevice, refreshCount.flatMapLatest { deviceRepository.pairedDevices }, ::Pair),
        combine(phonePrerequisitesMissing, automation.test, ::Pair),
        language,
        combine(hints.autoTurnOffHintDismissed, automation.lastFailedToggle, ::Pair)
    ) {
            (status, enabled, notificationsEnabled),
            (triggerDevice, pairedDevices),
            (phoneMissing, test),
            language,
            (hintDismissed, lastFailedToggle)
        ->
        val paired = (pairedDevices as? PairedDevices.Available)?.devices
        // The stored name is outdated if the device has been renamed since it was chosen.
        val current = paired?.find { it.address == triggerDevice?.address }
        val missing = buildSet {
            addAll(phoneMissing)
            when {
                triggerDevice == null -> add(Prerequisite.TriggerDeviceChosen)

                // Only known while Bluetooth is on and the permission is granted.
                paired != null && current == null -> add(Prerequisite.TriggerDevicePaired)
            }
        }.sorted()
        MainUiState(
            status = shownStatus(status, missing.isNotEmpty()),
            missingPrerequisites = missing,
            automationEnabled = enabled,
            notificationsEnabled = notificationsEnabled,
            triggerDevice = current ?: triggerDevice,
            pairedDevices = pairedDevices,
            language = language,
            showAutoTurnOffHint = !hintDismissed,
            lastFailedToggle = lastFailedToggle,
            test = test,
            testAvailability = testAvailability(status, phoneMissing, test)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /**
     * Reads the paired devices and the app language again, because the permission and the language
     * may have changed unnoticed.
     */
    fun refresh() {
        refreshCount.update { it + 1 }
        language.value = languageSetting.language
    }

    fun chooseLanguage(language: AppLanguage) {
        languageSetting.language = language
        this.language.value = language
    }

    /** Pausing ends a running Session, but leaves the hotspot as it is. */
    fun setAutomationEnabled(enabled: Boolean) {
        viewModelScope.launch { deviceRepository.setAutomationEnabled(enabled) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { deviceRepository.setNotificationsEnabled(enabled) }
    }

    /** Choosing a different Trigger Device ends a running Session, but leaves the hotspot as it is. */
    fun chooseTriggerDevice(device: Device) {
        viewModelScope.launch { deviceRepository.setTriggerDevice(device) }
    }

    /** Waits 10 seconds, then switches the hotspot to the opposite state and back. */
    fun startTest() {
        viewModelScope.launch { automation.startTest() }
    }

    fun openQuickSettings() = quickSettings.open()

    fun dismissAutoTurnOffHint() {
        viewModelScope.launch { hints.dismissAutoTurnOffHint() }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/** Pausing and a running Session say more than a missing prerequisite, which is listed below them. */
private fun shownStatus(status: AutomationStatus, prerequisiteMissing: Boolean) = when (status) {
    AutomationStatus.Paused -> ShownStatus.Paused
    AutomationStatus.InSession -> ShownStatus.InSession
    AutomationStatus.Released -> ShownStatus.Released
    AutomationStatus.NoSession -> if (prerequisiteMissing) ShownStatus.Blocked else ShownStatus.Ready
}

/** The Trigger Device plays no part in the test, so only the phone's prerequisites count. */
private fun testAvailability(status: AutomationStatus, phoneMissing: Set<Prerequisite>, test: HotspotTest) = when {
    status == AutomationStatus.InSession || status == AutomationStatus.Released -> TestAvailability.DuringSession
    test == HotspotTest.Waiting || test == HotspotTest.Running -> TestAvailability.TestRunning
    phoneMissing.isNotEmpty() -> TestAvailability.PrerequisiteMissing
    else -> TestAvailability.Available
}
