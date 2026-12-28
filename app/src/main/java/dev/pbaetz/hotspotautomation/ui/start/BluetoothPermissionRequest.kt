package dev.pbaetz.hotspotautomation.ui.start

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R

@Composable
fun BluetoothPermissionRequest(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // After repeated denials, Android ignores further requests, and only the settings still help.
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.bluetooth_permission_explanation), style = MaterialTheme.typography.bodyMedium)
        Button(onClick = { launcher.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
            Text(stringResource(R.string.bluetooth_permission_grant))
        }
        if (denied) {
            Text(stringResource(R.string.bluetooth_permission_denied), style = MaterialTheme.typography.bodyMedium)
            OutlinedButton(onClick = { context.openAppSettings() }) {
                Text(stringResource(R.string.open_app_settings))
            }
        }
    }
}
