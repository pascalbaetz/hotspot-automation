package dev.pbaetz.hotspotautomation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import dev.pbaetz.hotspotautomation.ui.HotspotAutomationContent
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HotspotAutomationTheme {
                HotspotAutomationContent()
            }
        }
    }
}
