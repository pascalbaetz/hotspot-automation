package dev.pbaetz.hotspotautomation.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pbaetz.hotspotautomation.data.Device
import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.PairedDevices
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

data class MainUiState(val triggerDevice: Device?, val pairedDevices: PairedDevices)

@HiltViewModel
class MainViewModel @Inject constructor(private val deviceRepository: DeviceRepository) : ViewModel() {
    private val refreshCount = MutableStateFlow(0)

    /** Null until everything has been loaded. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<MainUiState?> = combine(
        deviceRepository.triggerDevice,
        refreshCount.flatMapLatest { deviceRepository.pairedDevices }
    ) { triggerDevice, pairedDevices ->
        // The stored name is outdated if the device has been renamed since it was chosen.
        val current = (pairedDevices as? PairedDevices.Available)?.devices
            ?.find { it.address == triggerDevice?.address }
        MainUiState(current ?: triggerDevice, pairedDevices)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** Reads the paired devices again, because the permission may have changed unnoticed. */
    fun refresh() {
        refreshCount.update { it + 1 }
    }

    fun chooseTriggerDevice(device: Device) {
        viewModelScope.launch { deviceRepository.setTriggerDevice(device) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
