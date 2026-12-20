package dev.pbaetz.hotspotautomation

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import dagger.hilt.android.AndroidEntryPoint
import dev.pbaetz.hotspotautomation.ui.MainScreen
import dev.pbaetz.hotspotautomation.ui.MainViewModel
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HotspotAutomationTheme {
                MainScreen(viewModel)
            }
        }
    }
}
