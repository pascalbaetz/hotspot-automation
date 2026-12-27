package dev.pbaetz.hotspotautomation.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import dev.pbaetz.hotspotautomation.ui.navigation.FloatingNavigationBar
import dev.pbaetz.hotspotautomation.ui.navigation.FloatingNavigationBarOffset
import dev.pbaetz.hotspotautomation.ui.navigation.Navigator
import dev.pbaetz.hotspotautomation.ui.navigation.RemindersNavKey
import dev.pbaetz.hotspotautomation.ui.navigation.SessionHistoryNavKey
import dev.pbaetz.hotspotautomation.ui.navigation.SettingsNavKey
import dev.pbaetz.hotspotautomation.ui.navigation.StartNavKey
import dev.pbaetz.hotspotautomation.ui.navigation.Tab
import dev.pbaetz.hotspotautomation.ui.navigation.rememberNavigationState
import dev.pbaetz.hotspotautomation.ui.navigation.toEntries
import dev.pbaetz.hotspotautomation.ui.reminders.RemindersScreen
import dev.pbaetz.hotspotautomation.ui.sessionhistory.SessionHistoryScreen
import dev.pbaetz.hotspotautomation.ui.settings.SettingsScreen
import dev.pbaetz.hotspotautomation.ui.start.StartScreen

private val tabKeys = Tab.entries.map(Tab::key)

/** The whole app: the current page, and the navigation bar floating over it. */
@Composable
fun HotspotAutomationContent(modifier: Modifier = Modifier) {
    val navigationState = rememberNavigationState(startTab = Tab.Start.key, tabs = tabKeys)
    val navigator = remember(navigationState) { Navigator(navigationState) }
    Box(modifier = modifier.fillMaxSize()) {
        NavDisplay(
            entries = navigationState.toEntries(remember(navigator) { pageProvider(navigator) }),
            onBack = navigator::goBack
        )
        FloatingNavigationBar(
            tabs = Tab.entries,
            selected = Tab.entries.first { it.key == navigationState.currentTab },
            onSelect = { navigator.navigate(it.key) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = FloatingNavigationBarOffset)
        )
    }
}

/** Maps every key to its page. */
private fun pageProvider(navigator: Navigator) = entryProvider<NavKey> {
    entry<StartNavKey> {
        StartScreen(hiltViewModel(), onOpenSessionHistory = { navigator.navigate(SessionHistoryNavKey) })
    }
    entry<SessionHistoryNavKey> { SessionHistoryScreen(hiltViewModel(), onBack = navigator::goBack) }
    entry<RemindersNavKey> { RemindersScreen(hiltViewModel()) }
    entry<SettingsNavKey> { SettingsScreen(hiltViewModel()) }
}
