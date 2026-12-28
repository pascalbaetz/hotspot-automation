package dev.pbaetz.hotspotautomation.ui.sessionhistory

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.pbaetz.hotspotautomation.R

/** Calls [onClear] only once the user has confirmed it. */
@Composable
internal fun ClearHistoryButton(onClear: () -> Unit, modifier: Modifier = Modifier) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    IconButton(onClick = { confirming = true }, modifier = modifier) {
        Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.session_history_clear))
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.session_history_clear_title)) },
            text = { Text(stringResource(R.string.session_history_clear_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onClear()
                    }
                ) { Text(stringResource(R.string.session_history_clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
