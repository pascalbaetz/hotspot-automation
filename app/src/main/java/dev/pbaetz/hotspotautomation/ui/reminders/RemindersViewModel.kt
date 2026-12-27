package dev.pbaetz.hotspotautomation.ui.reminders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pbaetz.hotspotautomation.data.ReminderDetails
import dev.pbaetz.hotspotautomation.domain.ListedReminder
import dev.pbaetz.hotspotautomation.domain.Reminders
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class RemindersViewModel @Inject constructor(private val reminders: Reminders) : ViewModel() {
    /**
     * Null until the Reminders have been loaded. Stops without a delay once the list is out of sight,
     * so that it is up to date right away when the user returns on another day.
     */
    val list: StateFlow<List<ListedReminder>?> =
        reminders.list.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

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

    /** Makes up for a notification that Android has blocked today, should it allow them by now. */
    fun refresh() {
        viewModelScope.launch { reminders.refresh() }
    }
}
