package dev.pbaetz.hotspotautomation.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.pbaetz.hotspotautomation.data.DeviceRepository
import dev.pbaetz.hotspotautomation.language.AppLanguage
import dev.pbaetz.hotspotautomation.language.AppLanguageSetting
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    /** Whether the hotspot notifications are on. */
    val notificationsEnabled: Boolean,
    val language: AppLanguage
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val deviceRepository: DeviceRepository,
    private val languageSetting: AppLanguageSetting
) : ViewModel() {
    // Android has no listener for the app language, but changing it recreates the activity, which
    // refreshes the page.
    private val language = MutableStateFlow(languageSetting.language)

    /** Null until everything has been loaded. */
    val uiState: StateFlow<SettingsUiState?> =
        combine(deviceRepository.notificationsEnabled, language, ::SettingsUiState)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    /** Reads the app language again, because it may have changed unnoticed. */
    fun refresh() {
        language.value = languageSetting.language
    }

    fun chooseLanguage(language: AppLanguage) {
        languageSetting.language = language
        this.language.value = language
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { deviceRepository.setNotificationsEnabled(enabled) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
