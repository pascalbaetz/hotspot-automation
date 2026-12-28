package dev.pbaetz.hotspotautomation.ui.navigation

import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class NavigatorTest {
    private val state = NavigationState(
        startTab = Start,
        visitedTabs = NavBackStack(Start),
        pages = listOf(Start, Reminders, Settings).associateWith { NavBackStack(it) }
    )
    private val navigator = Navigator(state)

    @Test
    fun `a tab's key switches to that tab`() {
        navigator.navigate(Settings)

        assertAt(tab = Settings, page = Settings)
    }

    @Test
    fun `any other key opens a page in the current tab`() {
        navigator.navigate(Settings)
        navigator.navigate(Details)

        assertAt(tab = Settings, page = Details)
    }

    @Test
    fun `the active tab's key returns to its first page`() {
        navigator.navigate(History)
        navigator.navigate(Details)

        navigator.navigate(Start)

        assertAt(tab = Start, page = Start)
    }

    @Test
    fun `back closes the page`() {
        navigator.navigate(History)
        navigator.navigate(Details)

        navigator.goBack()

        assertAt(tab = Start, page = History)
    }

    @Test
    fun `back on a tab's first page returns to the previously visited tab, where the user left it`() {
        navigator.navigate(History)
        navigator.navigate(Reminders)
        navigator.navigate(Settings)

        navigator.goBack()
        assertAt(tab = Reminders, page = Reminders)

        navigator.goBack()
        assertAt(tab = Start, page = History)
    }

    @Test
    fun `back visits every tab only once`() {
        navigator.navigate(Reminders)
        navigator.navigate(Settings)
        navigator.navigate(Reminders)

        navigator.goBack()
        assertAt(tab = Settings, page = Settings)

        navigator.goBack()
        assertAt(tab = Start, page = Start)
    }

    @Test
    fun `no tab comes before Start, so back on its first page leaves the app`() {
        navigator.navigate(Settings)
        navigator.navigate(Start)

        assertEquals(listOf(Start), state.visitedTabs)
    }

    @Test
    fun `back on Start's first page is left to Android`() {
        navigator.goBack()

        assertAt(tab = Start, page = Start)
    }

    @Test
    fun `a page that is already open is not opened twice`() {
        navigator.navigate(History)
        navigator.navigate(History)

        navigator.goBack()

        assertAt(tab = Start, page = Start)
    }

    private fun assertAt(tab: NavKey, page: NavKey) {
        assertEquals(tab, state.currentTab)
        assertEquals(page, state.currentPage)
    }
}

private data object Start : NavKey

private data object Reminders : NavKey

private data object Settings : NavKey

private data object History : NavKey

private data object Details : NavKey
