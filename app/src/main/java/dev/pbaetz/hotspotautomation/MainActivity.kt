package dev.pbaetz.hotspotautomation

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import dev.pbaetz.hotspotautomation.ui.HotspotAutomationContent
import dev.pbaetz.hotspotautomation.ui.navigation.Tab
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    /** Set when a notification asks for a tab, until that tab is shown. */
    private var requestedTab by mutableStateOf<Tab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Not again after a rotation, when the user may have moved on.
        if (savedInstanceState == null) requestedTab = intent.requestedTab()
        enableEdgeToEdge()
        setContent {
            HotspotAutomationTheme {
                HotspotAutomationContent(
                    requestedTab = requestedTab,
                    onRequestedTabShow = { requestedTab = null }
                )
            }
        }
    }

    /** Called instead of [onCreate] if the app is already open. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requestedTab = intent.requestedTab()
    }

    private fun Intent.requestedTab(): Tab? = if (action == ACTION_SHOW_REMINDERS) Tab.Reminders else null

    companion object {
        private const val ACTION_SHOW_REMINDERS = "dev.pbaetz.hotspotautomation.SHOW_REMINDERS"

        /** Opens the app on the Reminders tab, or switches to it if the app is already open. */
        fun remindersIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
            .setAction(ACTION_SHOW_REMINDERS)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
