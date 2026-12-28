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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPopTransitionSpec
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
    // Navigation 3 also takes a tap on the start tab for going back, because that forgets the other tabs.
    var goingBack by remember { mutableStateOf(false) }
    Box(modifier = modifier.fillMaxSize()) {
        NavDisplay(
            entries = navigationState.toEntries(remember(navigator) { pageProvider(navigator) }),
            onBack = {
                goingBack = true
                navigator.goBack()
            },
            popTransitionSpec = { if (goingBack) slideAway() else defaultPopTransitionSpec<NavKey>()() },
            // By default, the swipe shrinks the page.
            predictivePopTransitionSpec = { slideAway() }
        )
        FloatingNavigationBar(
            tabs = Tab.entries,
            selected = Tab.entries.first { it.key == navigationState.currentTab },
            dueTabs = if (reminderDue) setOf(Tab.Reminders) else emptySet(),
            onSelect = {
                goingBack = false
                navigator.navigate(it.key)
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = FloatingNavigationBarOffset)
        )
    }
}

/** Uncovers the previous page, which stays in place underneath. */
private fun AnimatedContentTransitionScope<*>.slideAway() =
    EnterTransition.None togetherWith slideOutOfContainer(SlideDirection.End)

/**
 * For a page opened from another one: it slides in over that one, and out again on the way back. Tabs
 * fade into each other instead, unless the user goes back.
 */
private val slidingOverPrevious =
    NavDisplay.transitionSpec {
        slideIntoContainer(SlideDirection.Start) togetherWith ExitTransition.KeepUntilTransitionsFinished
    } + NavDisplay.popTransitionSpec {
        slideAway()
    }

/** Maps every key to its page. */
private fun pageProvider(navigator: Navigator) = entryProvider<NavKey> {
    entry<StartNavKey> {
        StartScreen(hiltViewModel(), onOpenSessionHistory = { navigator.navigate(SessionHistoryNavKey) })
    }
    entry<SessionHistoryNavKey>(metadata = slidingOverPrevious) {
        SessionHistoryScreen(hiltViewModel(), onBack = navigator::goBack)
    }
    entry<RemindersNavKey> { RemindersScreen(hiltViewModel(), onOpenStart = { navigator.navigate(StartNavKey) }) }
    entry<SettingsNavKey> { SettingsScreen(hiltViewModel()) }
}
