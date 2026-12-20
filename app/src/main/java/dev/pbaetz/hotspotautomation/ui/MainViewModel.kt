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
import dev.pbaetz.hotspotautomation.language.AppLanguage
import dev.pbaetz.hotspotautomation.language.AppLanguageSetting
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val status: AutomationStatus,
    val automationEnabled: Boolean,
    val notificationsEnabled: Boolean,
    val triggerDevice: Device?,
    val pairedDevices: PairedDevices,
    val language: AppLanguage,
    /** Whether to tell the user that Android may turn the hotspot off by itself. */
    val showAutoTurnOffHint: Boolean,
    /** What the Automation last failed to do, until turning the hotspot on or off works again. */
    val lastFailedToggle: FailedToggle?
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val deviceRepository: DeviceRepository,
    private val languageSetting: AppLanguageSetting,
    private val hints: HintRepository,
    automation: HotspotAutomation
) : ViewModel() {
    private val refreshCount = MutableStateFlow(0)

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
        deviceRepository.triggerDevice,
        refreshCount.flatMapLatest { deviceRepository.pairedDevices },
        language,
        combine(hints.autoTurnOffHintDismissed, automation.lastFailedToggle, ::Pair)
    ) {
            (status, enabled, notificationsEnabled),
            triggerDevice,
            pairedDevices,
            language,
            (hintDismissed, lastFailedToggle)
        ->
        // The stored name is outdated if the device has been renamed since it was chosen.
        val current = (pairedDevices as? PairedDevices.Available)?.devices
            ?.find { it.address == triggerDevice?.address }
        MainUiState(
            status = status,
            automationEnabled = enabled,
            notificationsEnabled = notificationsEnabled,
            triggerDevice = current ?: triggerDevice,
            pairedDevices = pairedDevices,
            language = language,
            showAutoTurnOffHint = !hintDismissed,
            lastFailedToggle = lastFailedToggle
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

    fun dismissAutoTurnOffHint() {
        viewModelScope.launch { hints.dismissAutoTurnOffHint() }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
