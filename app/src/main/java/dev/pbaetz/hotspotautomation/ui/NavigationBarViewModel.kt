package dev.pbaetz.hotspotautomation.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pbaetz.hotspotautomation.domain.Reminders
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class NavigationBarViewModel @Inject constructor(reminders: Reminders) : ViewModel() {
    /** Whether the Reminders tab has a red dot. */
    val reminderDue: StateFlow<Boolean> =
        reminders.anyDue.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)
}
