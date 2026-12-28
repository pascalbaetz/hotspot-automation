package dev.pbaetz.hotspotautomation.ui.sessionhistory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.EndedSession
import dev.pbaetz.hotspotautomation.data.SessionHistoryRepository
import dev.pbaetz.hotspotautomation.data.failureReason
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionHistoryUiState(
    /** Those that match both filters, the newest first. */
    val sessions: List<EndedSession>,
    /** Whether there is no Session at all, whatever the filters. */
    val historyEmpty: Boolean,
    val failedOnly: Boolean,
    /** The devices to filter by, sorted by name. Empty unless the history contains more than one. */
    val triggerDevices: List<Device>,
    /** The one of the [triggerDevices] whose Sessions are shown, or null for all. */
    val triggerDevice: Device?
)

@HiltViewModel
class SessionHistoryViewModel @Inject constructor(
    private val history: SessionHistoryRepository,
    savedState: SavedStateHandle
) : ViewModel() {
    // Saved, so that the filters survive Android closing the app in the background.
    private val failedOnly = savedState.getMutableStateFlow(FAILED_ONLY, false)
    private val triggerDeviceAddress = savedState.getMutableStateFlow<String?>(TRIGGER_DEVICE_ADDRESS, null)

    /** Null until the Sessions have been loaded. */
    val uiState: StateFlow<SessionHistoryUiState?> =
        combine(history.sessions, failedOnly, triggerDeviceAddress, ::uiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    fun showFailedOnly(failedOnly: Boolean) {
        this.failedOnly.value = failedOnly
    }

    /** Shows only the Sessions of [device], or those of all devices if it is null. */
    fun showTriggerDevice(device: Device?) {
        triggerDeviceAddress.value = device?.address
    }

    /** Removes all Sessions, whatever the filters show. Also resets these, so that they hide no later Session. */
    fun clear() {
        viewModelScope.launch {
            history.clear()
            showFailedOnly(false)
            showTriggerDevice(null)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
        const val FAILED_ONLY = "failed_only"
        const val TRIGGER_DEVICE_ADDRESS = "trigger_device_address"
    }
}

private fun uiState(
    all: List<EndedSession>,
    failedOnly: Boolean,
    triggerDeviceAddress: String?
): SessionHistoryUiState {
    val devices = all.map(EndedSession::triggerDevice).distinctBy(Device::address)
    val offered = if (devices.size > 1) devices.sortedBy { it.name.lowercase() } else emptyList()
    val chosen = offered.find { it.address == triggerDeviceAddress }
    return SessionHistoryUiState(
        sessions = all.filter {
            (!failedOnly || it.outcome.failureReason != null) &&
                (chosen == null || it.triggerDevice.address == chosen.address)
        },
        historyEmpty = all.isEmpty(),
        failedOnly = failedOnly,
        triggerDevices = offered,
        triggerDevice = chosen
    )
}
