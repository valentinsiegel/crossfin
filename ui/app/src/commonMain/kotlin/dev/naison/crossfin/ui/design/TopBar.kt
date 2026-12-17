package dev.naison.crossfin.ui.design

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.search
import dev.naison.crossfin.ui.resources.settings
import org.jetbrains.compose.resources.stringResource

/**
 * Top bar of Home, libraries, detail screens and Search: Back at the left, library tabs in the
 * centre, Search, Settings and the clock at the right. Each part shows only when given.
 * [tabsLoading]: grey blocks in place of the tabs. [selectedTab]: the library on screen, if any.
 * [tabFocus] is attached to the selected tab, or the first one, so that a screen can put the focus there.
 */
@Composable
fun TopBar(
    timeFormat: TimeFormat,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    tabs: List<String> = emptyList(),
    selectedTab: Int? = null,
    onTab: (Int) -> Unit = {},
    tabFocus: FocusRequester? = null,
    tabsLoading: Boolean = false,
    onSearch: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
) {
    Box(
        modifier.fillMaxWidth().padding(start = ScreenMargin, top = 54.bp, end = ScreenMargin).height(56.bp),
    ) {
        if (onBack != null) {
            IconButton(Icons.Back, stringResource(Res.string.back), onBack, Modifier.align(Alignment.CenterStart))
        }
        when {
            tabsLoading -> Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(8.bp)) {
                TAB_PLACEHOLDERS.forEach { Placeholder(it.bp, 18.bp, Modifier.padding(horizontal = 26.bp, vertical = 17.bp)) }
            }
            tabs.isNotEmpty() -> Tabs(tabs, selectedTab, onTab, tabFocus, Modifier.align(Alignment.Center))
        }
        Row(
            Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(12.bp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onSearch != null) IconButton(Icons.Search, stringResource(Res.string.search), onSearch)
            if (onSettings != null) IconButton(Icons.Settings, stringResource(Res.string.settings), onSettings)
            if (onSearch != null || onSettings != null) Box(Modifier.width(8.bp))
            Clock(timeFormat)
        }
    }
}

/**
 * Library tabs. When they do not fit in 1240 px they scroll with the focus, and an edge fades on the
 * side where tabs are hidden (boards HoTabsMany, HoTabsManyEnd).
 */
@Composable
private fun Tabs(tabs: List<String>, selected: Int?, onTab: (Int) -> Unit, focus: FocusRequester?, modifier: Modifier) {
    val scroll = rememberScrollState()
    Box(
        modifier
            .wrapContentHeight(unbounded = true)
            .widthIn(max = 1240.bp)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val fade = size.width * TAB_FADE
                if (scroll.value > 0) {
                    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, fade), blendMode = BlendMode.DstIn)
                }
                if (scroll.value < scroll.maxValue) {
                    drawRect(Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), size.width - fade, size.width), blendMode = BlendMode.DstIn)
                }
            },
    ) {
        Row(
            Modifier.focusRestorer().horizontalScroll(scroll).padding(horizontal = 16.bp, vertical = 24.bp),
            horizontalArrangement = Arrangement.spacedBy(8.bp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { i, name ->
                val focusHere = focus != null && i == (selected ?: 0)
                Tab(name, i == selected, { onTab(i) }, if (focusHere) Modifier.focusRequester(focus) else Modifier)
            }
        }
    }
}

/** Widths of the grey tab blocks on the loading boards (HoLoad). */
private val TAB_PLACEHOLDERS = listOf(62, 74, 88, 118)

/** Share of the tab strip that fades at a hidden edge: 9 %. */
private const val TAB_FADE = 0.09f
