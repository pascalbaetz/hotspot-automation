package dev.pbaetz.hotspotautomation.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import dev.pbaetz.hotspotautomation.domain.ListedReminder
import dev.pbaetz.hotspotautomation.domain.Prerequisite
import dev.pbaetz.hotspotautomation.domain.Prerequisites
import dev.pbaetz.hotspotautomation.domain.Reminders
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RemindersUiState(
    val reminders: List<ListedReminder>,
    /** What keeps the app from noticing that the user gets in or out, in the order to fix it. */
    val missingPrerequisites: List<Prerequisite>
)

@HiltViewModel
class RemindersViewModel @Inject constructor(
    private val reminders: Reminders,
    deviceRepository: DeviceRepository,
    prerequisites: Prerequisites
) : ViewModel() {
    private val refreshCount = MutableStateFlow(0)

    /** Android announces no changes, so it is read again on every refresh. */
    private val permissionMissing =
        refreshCount.map { Prerequisite.BluetoothPermission in prerequisites.missing() }

    /**
     * Null until the Reminders have been loaded. Stops without a delay once the list is out of sight,
     * so that it is up to date right away when the user returns on another day.
     */
    val uiState: StateFlow<RemindersUiState?> =
        combine(reminders.list, deviceRepository.triggerDevice, permissionMissing) { list, device, permissionMissing ->
            RemindersUiState(
                reminders = list,
                missingPrerequisites = listOfNotNull(
                    Prerequisite.BluetoothPermission.takeIf { permissionMissing },
                    Prerequisite.TriggerDeviceChosen.takeIf { device == null }
                )
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    fun add(details: ReminderDetails) {
        viewModelScope.launch { reminders.add(details) }
    }

    fun edit(id: Long, details: ReminderDetails) {
        viewModelScope.launch { reminders.edit(id, details) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { reminders.delete(id) }
    }

    /** Marks the Reminder as done, or undoes that. */
    fun setDone(id: Long, done: Boolean) {
        viewModelScope.launch { if (done) reminders.markAsDone(id) else reminders.undoMarkingAsDone(id) }
    }

    fun setEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { reminders.setEnabled(id, enabled) }
    }

    /**
     * Makes up for a notification that Android has blocked today, should it allow them by now. Also
     * checks the Bluetooth permission again, because it may have changed unnoticed.
     */
    fun refresh() {
        refreshCount.update { it + 1 }
        viewModelScope.launch { reminders.refresh() }
    }
}
