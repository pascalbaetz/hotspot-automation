package dev.pbaetz.hotspotautomation.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPopTransitionSpec
import androidx.navigation3.ui.defaultTransitionSpec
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

/**
 * The whole app: the current page, and the navigation bar floating over it.
 *
 * @param requestedTab a tab to switch to, or null to stay where the user is
 */
@Composable
fun HotspotAutomationContent(
    requestedTab: Tab?,
    onRequestedTabShow: () -> Unit,
    modifier: Modifier = Modifier,
    navigationBarViewModel: NavigationBarViewModel = hiltViewModel()
) {
    val reminderDue by navigationBarViewModel.reminderDue.collectAsStateWithLifecycle()
    val navigationState = rememberNavigationState(startTab = Tab.Start.key, tabs = tabKeys)
    val navigator = remember(navigationState) { Navigator(navigationState) }
    val currentOnRequestedTabShow by rememberUpdatedState(onRequestedTabShow)
    LaunchedEffect(requestedTab, navigator) {
        if (requestedTab != null) {
            navigator.navigate(requestedTab.key)
            currentOnRequestedTabShow()
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        NavDisplay(
            entries = navigationState.toEntries(remember(navigator) { pageProvider(navigator) }),
            onBack = navigator::goBack,
            // Tabs fade into each other, pages slide. An entry can bring its own animation in its metadata.
            transitionSpec = { if (navigator.switchedTab) defaultTransitionSpec<NavKey>()() else slideOver() },
            // Switching to the start tab also ends up here, because that forgets the other tabs.
            popTransitionSpec = { if (navigator.switchedTab) defaultPopTransitionSpec<NavKey>()() else slideAway() },
            // By default, the swipe shrinks the page.
            predictivePopTransitionSpec = { slideAway() }
        )
        FloatingNavigationBar(
            tabs = Tab.entries,
            selected = Tab.entries.first { it.key == navigationState.currentTab },
            dueTabs = if (reminderDue) setOf(Tab.Reminders) else emptySet(),
            onSelect = { navigator.navigate(it.key) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = FloatingNavigationBarOffset)
        )
    }
}

/** Slides the new page in over the previous one, which stays in place underneath. */
private fun AnimatedContentTransitionScope<*>.slideOver() =
    slideIntoContainer(SlideDirection.Start) togetherWith ExitTransition.KeepUntilTransitionsFinished

/** Uncovers the previous page, which stays in place underneath. */
private fun AnimatedContentTransitionScope<*>.slideAway() =
    EnterTransition.None togetherWith slideOutOfContainer(SlideDirection.End)

/** Maps every key to its page. */
private fun pageProvider(navigator: Navigator) = entryProvider<NavKey> {
    entry<StartNavKey> {
        StartScreen(hiltViewModel(), onOpenSessionHistory = { navigator.navigate(SessionHistoryNavKey) })
    }
    entry<SessionHistoryNavKey> {
        SessionHistoryScreen(hiltViewModel(), onBack = navigator::goBack)
    }
    entry<RemindersNavKey> { RemindersScreen(hiltViewModel(), onOpenStart = { navigator.navigate(StartNavKey) }) }
    entry<SettingsNavKey> { SettingsScreen(hiltViewModel()) }
}
