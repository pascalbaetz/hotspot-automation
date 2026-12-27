package dev.pbaetz.hotspotautomation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import dev.pbaetz.hotspotautomation.ui.navigation.FloatingNavigationBarSpace

/** A page with an app bar. Its [content] gets the padding that a [PageColumn] or [PageList] needs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = { TopAppBar(title = title, navigationIcon = navigationIcon, actions = actions) },
        content = content
    )
}

/**
 * The scrolling content of a [Page]. It scrolls underneath the navigation bar, and far enough to get
 * its end clear of it.
 *
 * Leave it out until the content has been loaded, because the scroll position is only restored if
 * the content is there from the beginning.
 */
@Composable
fun PageColumn(pagePadding: PaddingValues, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val direction = LocalLayoutDirection.current
    Column(
        modifier = modifier
            .padding(
                start = pagePadding.calculateStartPadding(direction),
                top = pagePadding.calculateTopPadding(),
                end = pagePadding.calculateEndPadding(direction)
            )
            .verticalScroll(rememberScrollState())
            // Inside the scrolling area, so that the content passes underneath the navigation bar.
            .padding(bottom = pagePadding.calculateBottomPadding() + FloatingNavigationBarSpace)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}

/** Like [PageColumn], for content that can become long. */
@Composable
fun PageList(pagePadding: PaddingValues, modifier: Modifier = Modifier, content: LazyListScope.() -> Unit) {
    val direction = LocalLayoutDirection.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(
                start = pagePadding.calculateStartPadding(direction),
                top = pagePadding.calculateTopPadding(),
                end = pagePadding.calculateEndPadding(direction)
            ),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = 16.dp,
            end = 16.dp,
            bottom = 16.dp + pagePadding.calculateBottomPadding() + FloatingNavigationBarSpace
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}
