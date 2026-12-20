package dev.pbaetz.hotspotautomation.ui.language

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.language.AppLanguage

@Composable
fun LanguageSection(language: AppLanguage, onChooseLanguage: (AppLanguage) -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.language_title), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                AppLanguage.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == language,
                        onClick = { onChooseLanguage(option) },
                        shape = SegmentedButtonDefaults.itemShape(index, AppLanguage.entries.size)
                    ) {
                        Text(stringResource(option.label))
                    }
                }
            }
        }
    }
}

private val AppLanguage.label: Int
    get() = when (this) {
        AppLanguage.System -> R.string.language_system
        AppLanguage.German -> R.string.language_german
        AppLanguage.English -> R.string.language_english
    }
