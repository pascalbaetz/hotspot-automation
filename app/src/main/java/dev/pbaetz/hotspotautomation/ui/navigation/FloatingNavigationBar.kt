package dev.pbaetz.hotspotautomation.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.R
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme
import dev.pbaetz.hotspotautomation.ui.theme.Red

private val BarHeight = 52.dp
private val BarPadding = 4.dp

/** The distance between the bar and the edge of the screen or the system's navigation bar. */
val FloatingNavigationBarOffset = FloatingToolbarDefaults.ScreenOffset

/** How much of the end of a page the bar covers, without the system's navigation bar. */
val FloatingNavigationBarSpace = BarHeight + FloatingNavigationBarOffset

/**
 * An opaque pill that floats over the content, with one icon per tab.
 *
 * Material's floating toolbar is made for actions, so the tabs bring their own semantics and the
 * pill behind the selected one. The toolbar is also higher than the bar this one is modelled on,
 * Instagram's, so the height is set here.
 *
 * @param dueTabs the tabs with a red dot
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavigationBar(
    tabs: List<Tab>,
    selected: Tab,
    dueTabs: Set<Tab>,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier
) {
    HorizontalFloatingToolbar(
        // The bar has nothing to collapse, so it looks the same either way.
        expanded = true,
        modifier = modifier.height(BarHeight),
        contentPadding = PaddingValues(BarPadding),
        expandedShadowElevation = ShadowElevation,
        collapsedShadowElevation = ShadowElevation
    ) {
        Row(modifier = Modifier.selectableGroup()) {
            tabs.forEach { tab ->
                TabItem(tab = tab, selected = tab == selected, due = tab in dueTabs, onClick = { onSelect(tab) })
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(
    tab: Tab,
    selected: Boolean,
    due: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = stringResource(tab.title)
    val color = MaterialTheme.colorScheme.onSurface
    val pill by animateColorAsState(color.copy(alpha = if (selected) PILL_ALPHA else 0f))
    Box(
        modifier = modifier
            .align(Alignment.CenterVertically)
            .size(width = 68.dp, height = BarHeight - BarPadding * 2)
            .clip(CircleShape)
            .background(pill)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        BadgedBox(badge = { if (due) Badge(containerColor = Red) }) {
            Icon(
                painterResource(if (selected) tab.selectedIcon else tab.icon),
                contentDescription = if (due) stringResource(R.string.tab_due, title) else title,
                tint = color
            )
        }
    }
}

private val ShadowElevation = 3.dp
private const val PILL_ALPHA = 0.12f

@Preview
@Composable
private fun FloatingNavigationBarPreview() {
    HotspotAutomationTheme {
        FloatingNavigationBar(tabs = Tab.entries, selected = Tab.Start, dueTabs = setOf(Tab.Reminders), onSelect = {})
    }
}
