package dev.pbaetz.hotspotautomation.ui.settings

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.language.AppLanguage
import dev.pbaetz.hotspotautomation.ui.Page
import dev.pbaetz.hotspotautomation.ui.PageColumn
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, modifier: Modifier = Modifier) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Also runs when the user returns from Android's settings.
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose {}
    }
    SettingsScreen(
        uiState = uiState,
        onToggleNotifications = viewModel::setNotificationsEnabled,
        onChooseLanguage = viewModel::chooseLanguage,
        modifier = modifier
    )
}

@Composable
private fun SettingsScreen(
    uiState: SettingsUiState?,
    onToggleNotifications: (Boolean) -> Unit,
    onChooseLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Page(title = { Text(stringResource(R.string.tab_settings)) }, modifier = modifier) { padding ->
        if (uiState != null) {
            PageColumn(padding) {
                NotificationsSection(enabled = uiState.notificationsEnabled, onChange = onToggleNotifications)
                LanguageSection(language = uiState.language, onChooseLanguage = onChooseLanguage)
            }
        }
    }
}

@Preview
@Composable
private fun SettingsPreview() {
    HotspotAutomationTheme {
        SettingsScreen(
            uiState = SettingsUiState(notificationsEnabled = true, language = AppLanguage.System),
            onToggleNotifications = {},
            onChooseLanguage = {}
        )
    }
}
