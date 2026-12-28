package dev.pbaetz.hotspotautomation.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey

/** Changes the [state] when the user moves through the app. */
class Navigator(private val state: NavigationState) {
    /**
     * Whether the last move was to another tab. Going back does not count, even if it leads to another
     * tab.
     */
    var switchedTab by mutableStateOf(false)
        private set

    /**
     * A tab's key switches to that tab, or back to its first page if it is the current one. Any other
     * key opens a page in the current tab.
     */
    fun navigate(key: NavKey) {
        switchedTab = key != state.currentTab && key in state.pages
        when (key) {
            state.currentTab -> state.currentPages.run { subList(1, size).clear() }

            in state.pages -> switchTo(key)

            else -> state.currentPages.run {
                remove(key)
                add(key)
            }
        }
    }

    /**
     * Closes the page, or returns to the previously visited tab. On the first page of the start tab it
     * does nothing, because there Android handles back and leaves the app.
     */
    fun goBack() {
        switchedTab = false
        if (state.currentPages.size > 1) {
            state.currentPages.removeAt(state.currentPages.lastIndex)
        } else if (state.visitedTabs.size > 1) {
            state.visitedTabs.removeAt(state.visitedTabs.lastIndex)
        }
    }

    /** Nothing comes before the start tab, so switching to it forgets the other visits. */
    private fun switchTo(tab: NavKey) {
        if (tab == state.startTab) state.visitedTabs.clear() else state.visitedTabs.remove(tab)
        state.visitedTabs.add(tab)
    }
}
