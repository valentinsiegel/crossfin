package dev.naison.crossfin.ui.design

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.offset
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.back
import dev.naison.crossfin.ui.resources.search
import dev.naison.crossfin.ui.resources.settings
import dev.naison.crossfin.ui.resources.user_button
import org.jetbrains.compose.resources.stringResource

/**
 * Top bar of Home, libraries, detail screens and Search: Back at the left, library tabs in the
 * centre, Search, Settings, the button of the user [userName] and the clock at the right. Each part
 * shows only when given; the clock as the setting "Clock" says. [tabsLoading]: grey blocks in place
 * of the tabs. [selectedTab]: the library on screen, if any. [tabFocus] is attached to the selected
 * tab, or the first one, so that a screen can put the focus there. [tabModifier], [searchModifier],
 * [settingsModifier], [userModifier] and [filterModifier] are added to those elements, to follow
 * their focus. [onFilter], [filterCount]: the [FilterButton] of a library, before Search.
 *
 * Dark pills behind the tabs and the clock, and a dark fill on the buttons, keep them readable on a
 * light picture (board HoLight). The tabs are centred; when there are more than fit, their strip
 * starts [TAB_STRIP_START] from the margin and takes the room up to the buttons (HandNew6).
 *
 * On a phone or a tablet (TbLHome): no clock, 48 dp high, under the status bar; without a Back
 * button, tabs that do not fit start at the margin.
 */
@Composable
fun TopBar(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    tabs: List<String> = emptyList(),
    selectedTab: Int? = null,
    onTab: (Int) -> Unit = {},
    tabFocus: FocusRequester? = null,
    tabModifier: (Int) -> Modifier = { Modifier },
    tabsLoading: Boolean = false,
    onSearch: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
    userName: String? = null,
    onUser: () -> Unit = {},
    searchModifier: Modifier = Modifier,
    settingsModifier: Modifier = Modifier,
    userModifier: Modifier = Modifier,
    onFilter: (() -> Unit)? = null,
    filterCount: Int = 0,
    filterModifier: Modifier = Modifier,
) {
    val touch = LocalTouch.current
    val margin = screenMargin()
    Layout(
        content = {
            Box {
                if (onBack != null)
                    IconButton(
                        Icons.Back,
                        stringResource(Res.string.back),
                        onBack,
                        NO_UP,
                        fill = Colors.TopBarButton,
                    )
            }
            Box {
                when {
                    tabsLoading ->
                        Row(
                            Modifier.background(Colors.TopBarBacking, Corners.Full)
                                .padding(horizontal = 6.bp),
                            horizontalArrangement = Arrangement.spacedBy(8.bp),
                        ) {
                            TAB_PLACEHOLDERS.forEach {
                                Placeholder(
                                    it.bp,
                                    18.bp,
                                    Modifier.padding(horizontal = 26.bp, vertical = 17.bp),
                                    band = false,
                                )
                            }
                        }
                    tabs.isNotEmpty() -> Tabs(tabs, selectedTab, onTab, tabFocus, tabModifier)
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(if (touch) 18.bp else 12.bp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onFilter != null)
                    FilterButton(filterCount, onFilter, NO_UP.then(filterModifier))
                if (onSearch != null)
                    IconButton(
                        Icons.Search,
                        stringResource(Res.string.search),
                        onSearch,
                        NO_UP.then(searchModifier),
                        Colors.TopBarButton,
                    )
                if (onSettings != null)
                    IconButton(
                        Icons.Settings,
                        stringResource(Res.string.settings),
                        onSettings,
                        NO_UP.then(settingsModifier),
                        Colors.TopBarButton,
                    )
                if (userName != null)
                    LetterButton(
                        initial(userName),
                        stringResource(Res.string.user_button, userName),
                        onUser,
                        NO_UP.then(userModifier),
                        Colors.TopBarButton,
                    )
                if (!touch && LocalDisplay.current.clock.whileBrowsing) {
                    if (onSearch != null || onSettings != null || userName != null)
                        Box(Modifier.width(8.bp))
                    // A fixed width, so that the bar does not move when the digits change
                    // (HandNew14).
                    val width = if (uses24Hour()) CLOCK_24H else CLOCK_12H
                    Box(
                        Modifier.size(width, 56.bp).background(Colors.TopBarBacking, Corners.Full),
                        contentAlignment = Alignment.Center,
                    ) {
                        Clock()
                    }
                }
            }
        },
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = margin, top = if (touch) touchTop() else 54.bp, end = margin)
                .height(if (touch) 72.bp else 56.bp),
    ) { (back, tabStrip, right), constraints ->
        val loose = Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
        val backPlaced = back.measure(loose)
        val rightPlaced = right.measure(loose)
        val stripStart = if (touch && onBack == null) 0 else TAB_STRIP_START.roundToPx()
        val stripEnd = constraints.maxWidth - rightPlaced.width
        val strip =
            tabStrip.measure(Constraints(maxWidth = (stripEnd - stripStart).coerceAtLeast(0)))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val centre = { height: Int -> (constraints.maxHeight - height) / 2 }
            backPlaced.place(0, centre(backPlaced.height))
            val x =
                ((constraints.maxWidth - strip.width) / 2).coerceIn(
                    stripStart,
                    (stripEnd - strip.width).coerceAtLeast(stripStart),
                )
            strip.place(x, centre(strip.height))
            rightPlaced.place(stripEnd, centre(rightPlaced.height))
        }
    }
}

/**
 * Library tabs on their dark pill. When they do not fit they scroll with the focus, and an edge
 * fades, pill included, on the side where tabs are hidden (boards HoTabsMany, HoTabsManyEnd); the
 * strip then cuts the focus glow at its edges, as drawn. When they fit, the strip reaches
 * [GLOW_ROOM] further on each side, so that it does not cut the glow (board HoTab).
 */
@Composable
private fun Tabs(
    tabs: List<String>,
    selected: Int?,
    onTab: (Int) -> Unit,
    focus: FocusRequester?,
    tabModifier: (Int) -> Modifier,
) {
    // An arrow key into the strip goes to its tab focused last; a screen that asks for a tab gets
    // that
    // one, which focusRestorer would not give.
    val group = remember { FocusRequester() }
    val scroll = rememberScrollState()
    // The scroll range does not depend on the room: the strip and its content grow by the same
    // width.
    // Composed again when the tabs start or stop fitting, not at each change of the range.
    val scrolls by remember(scroll) { derivedStateOf { scroll.maxValue > 0 } }
    // By touch no tab glows: the strip is as high as its pill and leaves the page around it free.
    val touch = LocalTouch.current
    val room = if (scrolls || touch) 0.bp else GLOW_ROOM
    Box(
        Modifier.layout { measurable, constraints ->
                val roomPx = room.roundToPx()
                val placeable =
                    measurable.measure(
                        constraints.offset(horizontal = 2 * roomPx, vertical = 2 * roomPx),
                    )
                layout(placeable.width - 2 * roomPx, placeable.height - 2 * roomPx) {
                    placeable.place(-roomPx, -roomPx)
                }
            }
            // Only the strip's padding and the pill's end hidden on a side: no tab is hidden there.
            .edgeFade(scroll, hiddenAtLeast = 22.bp),
    ) {
        Row(
            Modifier.focusRequester(group)
                .focusProperties {
                    onExit = { group.saveFocusedChild() }
                    onEnter = {
                        if (requestedFocusDirection != FocusDirection.Enter)
                            group.restoreFocusedChild()
                    }
                }
                .horizontalScroll(scroll)
                .padding(
                    horizontal = if (touch) 0.bp else 16.bp + room,
                    vertical = if (touch) 0.bp else 24.bp + room,
                ),
        ) {
            Row(
                Modifier.background(Colors.TopBarBacking, Corners.Full)
                    .padding(horizontal = 6.bp, vertical = if (touch) 3.bp else 0.bp),
                horizontalArrangement = Arrangement.spacedBy(8.bp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { i, name ->
                    val focusHere = focus != null && i == (selected ?: 0)
                    Tab(
                        name,
                        i == selected,
                        { onTab(i) },
                        NO_UP.then(tabModifier(i))
                            .then(if (focusHere) Modifier.focusRequester(focus) else Modifier),
                    )
                }
            }
        }
    }
}

/**
 * Fades the sides of a strip scrolled by [scroll] where content is hidden, over 9 % of its width
 * (HandNew6): a side fades once more than [hiddenAtLeast] is hidden there.
 */
fun Modifier.edgeFade(scroll: ScrollState, hiddenAtLeast: Dp = 0.bp): Modifier =
    // In a layer of its own: the fades erase the strip (DstIn), not what is drawn behind it.
    graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen) then
        EdgeFadeElement(scroll, hiddenAtLeast)

private data class EdgeFadeElement(val scroll: ScrollState, val hiddenAtLeast: Dp) :
    ModifierNodeElement<EdgeFadeNode>() {
    override fun create() = EdgeFadeNode(scroll, hiddenAtLeast)

    override fun update(node: EdgeFadeNode) {
        node.scroll = scroll
        node.hiddenAtLeast = hiddenAtLeast
    }
}

private class EdgeFadeNode(var scroll: ScrollState, var hiddenAtLeast: Dp) :
    Modifier.Node(), DrawModifierNode {
    /** The fades of a strip [width] px wide, built once for that width. */
    private var width = Float.NaN
    private lateinit var start: Brush
    private lateinit var end: Brush

    override fun ContentDrawScope.draw() {
        drawContent()
        if (size.width != width) {
            width = size.width
            val fade = width * EDGE_FADE
            start = Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), 0f, fade)
            end =
                Brush.horizontalGradient(
                    listOf(Color.Black, Color.Transparent),
                    width - fade,
                    width,
                )
        }
        val edge = hiddenAtLeast.toPx()
        if (scroll.value > edge) drawRect(start, blendMode = BlendMode.DstIn)
        if (scroll.maxValue - scroll.value > edge) drawRect(end, blendMode = BlendMode.DstIn)
    }
}

/**
 * Nothing is above the top bar. A page that scrolls keeps its rows above the screen laid out, where
 * the focus search would find them.
 */
private val NO_UP = Modifier.focusProperties { up = FocusRequester.Cancel }

/** Width of the clock's pill: 110 px in 24-hour format, 150 px in 12-hour (HandNew14, HandNew5). */
private val CLOCK_24H = 110.bp
private val CLOCK_12H = 150.bp

/** Widths of the grey tab blocks on the loading boards (HoLoad). */
private val TAB_PLACEHOLDERS = listOf(62, 74, 88, 118)

/** Room for the focus glow of a tab (36 px blur, 5 px ring). */
private val GLOW_ROOM = 44.bp

/**
 * Where the tab strip starts when the tabs do not fit: 340 px from the screen's edge (HandNew6).
 */
private val TAB_STRIP_START = 244.bp

/** Share of a strip that fades at a hidden edge: 9 % (boards HoTabsMany, SdSeasonsMany). */
private const val EDGE_FADE = 0.09f

/** Upper-case first letter of a name, for the avatars and the user button. */
internal fun initial(name: String): String = name.trim().take(1).uppercase()
