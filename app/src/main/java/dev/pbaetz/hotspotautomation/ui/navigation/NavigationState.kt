package dev.pbaetz.hotspotautomation.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator

/**
 * Where the user is in the app. Only [Navigator] changes it.
 *
 * @param startTab the tab the app opens on, and through whose first page the user leaves it
 * @param visitedTabs the keys of the visited tabs, with the current one last
 * @param pages the back stack of every tab, which begins with the tab's own key
 */
class NavigationState(
    val startTab: NavKey,
    val visitedTabs: NavBackStack<NavKey>,
    val pages: Map<NavKey, NavBackStack<NavKey>>
) {
    val currentTab: NavKey
        get() = visitedTabs.last()

    val currentPages: NavBackStack<NavKey>
        get() = pages.getValue(currentTab)

    val currentPage: NavKey
        get() = currentPages.last()
}

/** A navigation state that survives rotation and process death. */
@Composable
fun rememberNavigationState(startTab: NavKey, tabs: List<NavKey>): NavigationState {
    val visitedTabs = rememberNavBackStack(startTab)
    // The key ties each saved stack to its tab, even if an update of the app adds or moves tabs.
    val pages = tabs.associateWith { tab -> key(tab) { rememberNavBackStack(tab) } }
    return remember(startTab, tabs) { NavigationState(startTab, visitedTabs, pages) }
}

/**
 * The open pages of all visited tabs as one list, whose last entry is the current page.
 *
 * Every tab keeps its own decorated entries, whether it has been visited or not. So a page keeps its
 * UI state and its view model while another tab is shown, and loses both once it is closed.
 */
@Composable
fun NavigationState.toEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
    val entries = pages.mapValues { (tab, stack) ->
        key(tab) {
            rememberDecoratedNavEntries(
                backStack = stack,
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator()
                ),
                entryProvider = entryProvider
            )
        }
    }
    return visitedTabs.flatMap(entries::getValue)
}
