package dev.pbaetz.hotspotautomation.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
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
import dev.pbaetz.hotspotautomation.ui.theme.HotspotAutomationTheme

/** The distance between the bar and the edge of the screen or the system's navigation bar. */
val FloatingNavigationBarOffset = FloatingToolbarDefaults.ScreenOffset

/** How much of the end of a page the bar covers, without the system's navigation bar. */
val FloatingNavigationBarSpace = FloatingToolbarDefaults.ContainerSize + FloatingNavigationBarOffset

/**
 * An opaque pill that floats over the content, with one icon per tab.
 *
 * Material's floating toolbar is made for actions, so the tabs bring their own semantics and the
 * pill behind the selected one.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavigationBar(tabs: List<Tab>, selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    HorizontalFloatingToolbar(
        // The bar has nothing to collapse, so it looks the same either way.
        expanded = true,
        modifier = modifier,
        expandedShadowElevation = ShadowElevation,
        collapsedShadowElevation = ShadowElevation
    ) {
        Row(modifier = Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            tabs.forEach { tab ->
                TabItem(tab = tab, selected = tab == selected, onClick = { onSelect(tab) })
            }
        }
    }
}

@Composable
private fun RowScope.TabItem(tab: Tab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val pill by animateColorAsState(
        if (selected) colors.secondaryContainer else colors.secondaryContainer.copy(alpha = 0f)
    )
    val icon by animateColorAsState(if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant)
    Box(
        modifier = modifier
            .align(Alignment.CenterVertically)
            .size(width = 72.dp, height = 48.dp)
            .clip(CircleShape)
            .background(pill)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(tab.icon), contentDescription = stringResource(tab.title), tint = icon)
    }
}

private val ShadowElevation = 3.dp

@Preview
@Composable
private fun FloatingNavigationBarPreview() {
    HotspotAutomationTheme {
        FloatingNavigationBar(tabs = Tab.entries, selected = Tab.Start, onSelect = {})
    }
}
