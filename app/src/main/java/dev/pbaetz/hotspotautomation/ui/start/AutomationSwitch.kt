package dev.pbaetz.hotspotautomation.ui.start

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Card
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.ui.SwitchRow

/** Enables or pauses the Automation. */
@Composable
fun AutomationSwitch(enabled: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth()) {
        SwitchRow(
            title = stringResource(R.string.automation_title),
            explanation = stringResource(R.string.automation_explanation),
            checked = enabled,
            onChange = onChange
        )
    }
}
