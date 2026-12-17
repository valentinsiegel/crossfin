package dev.naison.crossfin.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onPlaced
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil3.compose.AsyncImage
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.ContinueCard
import dev.naison.crossfin.ui.design.ContinueCardPlaceholder
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.ExitWindow
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TimeFormat
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastHost
import dev.naison.crossfin.ui.design.ToastState
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.focusRing
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.home_continue_watching
import dev.naison.crossfin.ui.resources.home_more
import dev.naison.crossfin.ui.resources.home_recently_added
import dev.naison.crossfin.ui.resources.play
import dev.naison.crossfin.ui.resources.runtime_hours_minutes
import dev.naison.crossfin.ui.resources.runtime_minutes
import dev.naison.crossfin.ui.resources.season_episode
import dev.naison.crossfin.ui.resources.toast_cant_play_episode
import dev.naison.crossfin.ui.resources.toast_playback_not_started
import org.jetbrains.compose.resources.stringResource

/**
 * Home (boards Main, HomeRows, HoHero, HoDots1, HoTab, ShFocusSearch, HoNoCont, HoNoCar, HoLoad,
 * ExitAsk, HoTabsMany, HoTabsManyEnd, HoClock12). Back opens "Leave the app?". Without any carousel
 * slide, the rows start under the top bar (board HoNoCar).
 */
@Composable
fun HomeScreen(state: HomeUiState, actions: HomeActions, focus: FocusMemory = rememberFocusMemory("")) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = actions::back)
    val toasts = remember { ToastState() }
    val toastTitle = stringResource(Res.string.toast_cant_play_episode)
    val toastText = stringResource(Res.string.toast_playback_not_started)
    LaunchedEffect(state.toast) {
        if (state.toast == null) return@LaunchedEffect
        toasts.show(ToastData(toastTitle, toastText))
        actions.toastShown()
    }
    Box(Modifier.fillMaxSize()) {
        val content = state.content
        when {
            state.unreachable -> ServerError(actions::retry, actions::back)
            content == null -> Loading(actions)
            else -> Loaded(content, state.slide, actions, focus)
        }
        ToastHost(toasts)
        if (state.askExit) ExitWindow(actions::leave, actions::back)
    }
    // The element to focus again: read before the TV can give the focus to the first tab, when Home
    // comes back or the window closes.
    val restore = remember { arrayOf(focus.key) }
    LaunchedEffect(state.content, state.askExit) {
        val content = state.content ?: return@LaunchedEffect
        if (state.askExit) {
            restore[0] = focus.key
            return@LaunchedEffect
        }
        val key = restore[0].ifEmpty { focus.key }
        restore[0] = ""
        // Else the first card (board Main).
        if (!focus.focus(key)) focus.focus(firstFocus(content))
    }
}

private fun firstFocus(content: HomeContent): String {
    content.continueWatching.firstOrNull()?.let { return continueKey(it) }
    content.rows.firstOrNull { it.items.isNotEmpty() }?.let { return posterKey(it, it.items.first()) }
    return if (content.slides.isNotEmpty()) PLAY else SEARCH
}

@Composable
private fun Loaded(content: HomeContent, slideIndex: Int, actions: HomeActions, focus: FocusMemory) {
    val slide = content.slides.getOrNull(slideIndex)
    val rows = homeRows(content)
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val viewport = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val rowCoordinates = remember { HashMap<String, LayoutCoordinates>() }
    val rowsTop = with(density) { ROWS_TOP.toPx() }
    val rowTops = {
        val box = viewport[0]?.takeIf { it.isAttached }
        rows.mapNotNull { row ->
            val coordinates = rowCoordinates[row.key]?.takeIf { it.isAttached }
            if (box == null || coordinates == null) null
            else RowTop(row.key, onScreen = box.localPositionOf(coordinates).y, inContent = coordinates.positionInParent().y)
        }
    }
    val spec = remember(rows.map { it.key }, slide != null) {
        RowScroll(scroll, with(density) { (if (slide != null) ROWS_TOP_WITH_HERO else ROWS_TOP).toPx() }, rowsTop, rowTops)
    }
    val nested = LocalBringIntoViewSpec.current
    Box(
        Modifier.fillMaxSize().onPlaced { viewport[0] = it }.drawWithContent {
            // Once scrolled, nothing of the rows above shows behind the top bar (board HomeRows).
            if (scroll.value == 0) drawContent() else clipRect(top = ROWS_TOP.toPx()) { this@drawWithContent.drawContent() }
        },
    ) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
                CompositionLocalProvider(LocalBringIntoViewSpec provides nested) {
                    if (slide != null) {
                        Hero(slide, content.slides.size, slideIndex, actions, focus)
                    } else {
                        Box(Modifier.height(ROWS_TOP))
                    }
                    rows.forEachIndexed { i, row ->
                        key(row.key) {
                            val above = when {
                                i > 0 -> focus.requester(rows[i - 1].key)
                                slide != null -> focus.requester(DOTS)
                                else -> null
                            }
                            Box(
                                Modifier
                                    .padding(top = if (i == 0) 0.bp else 56.bp)
                                    .onPlaced { rowCoordinates[row.key] = it }
                                    .focusRequester(focus.requester(row.key))
                                    .then(if (above != null) Modifier.focusProperties { up = above } else Modifier),
                            ) {
                                row.content(actions, focus)
                            }
                        }
                    }
                }
            }
        }
    }
    // The rows' scrolling column fills the screen behind the top bar, so it is not "below" it: Down
    // from the top bar goes to Play at the top of the page, else to the row under the top bar.
    val down = Modifier.focusProperties {
        down = when {
            slide != null && scroll.value == 0 -> focus.requester(PLAY)
            else -> rowTops().firstOrNull { it.onScreen >= rowsTop - 1 }?.let { focus.requester(it.key) } ?: FocusRequester.Default
        }
    }
    TopBar(
        TimeFormat.System,
        tabs = content.libraries.map { it.name },
        onTab = { actions.openLibrary(content.libraries[it]) },
        tabModifier = { down.focusMemory(focus, "tab:${content.libraries[it].id}") },
        onSearch = actions::openSearch,
        onSettings = actions::openSettings,
        searchModifier = down.focusMemory(focus, SEARCH),
        settingsModifier = down.focusMemory(focus, SETTINGS),
    )
}

/** A row of Home: its focus key and how it is drawn. */
private class HomeRow(val key: String, val content: @Composable (HomeActions, FocusMemory) -> Unit)

/** "Continue watching", then the "Recently added" rows; empty rows are not shown (board HoNoCont). */
@Composable
private fun homeRows(content: HomeContent): List<HomeRow> {
    val continueTitle = stringResource(Res.string.home_continue_watching)
    val rows = mutableListOf<HomeRow>()
    if (content.continueWatching.isNotEmpty()) {
        rows += HomeRow(CONTINUE) { actions, focus ->
            TitledRow(continueTitle, content.continueWatching, { it.id }) { entry ->
                ContinueCard(
                    entry.title,
                    continueSubtitle(entry),
                    entry.image,
                    entry.kind,
                    entry.progress,
                    { actions.play(entry) },
                    Modifier.focusMemory(focus, continueKey(entry)),
                )
            }
        }
    }
    content.rows.filter { it.items.isNotEmpty() }.forEach { row ->
        val title = stringResource(Res.string.home_recently_added, row.library.name)
        rows += HomeRow("row:${row.library.id}") { actions, focus ->
            TitledRow(title, row.items, { it.id }) { entry ->
                PosterCard(
                    entry.title,
                    entry.image,
                    entry.kind,
                    { actions.open(entry) },
                    Modifier.focusMemory(focus, posterKey(row, entry)),
                    watched = entry.watched,
                    remaining = entry.remaining,
                )
            }
        }
    }
    return rows
}

private fun continueKey(entry: ContinueEntry) = "continue:${entry.id}"

private fun posterKey(row: LatestRow, entry: PosterEntry) = "row:${row.library.id}:${entry.id}"

@Composable
private fun continueSubtitle(entry: ContinueEntry): String = when {
    entry.season != null && entry.episode != null -> stringResource(Res.string.season_episode, entry.season, entry.episode)
    else -> entry.year?.toString().orEmpty()
}

/** The carousel: picture at the top right, title, film facts, summary, Play, More and the dots. */
@Composable
private fun Hero(slide: Slide, count: Int, index: Int, actions: HomeActions, focus: FocusMemory) {
    Box(Modifier.fillMaxWidth().height(ROWS_TOP_WITH_HERO).onFocusChanged { actions.onHeroFocus(it.hasFocus) }) {
        HeroPicture(slide.image)
        Column(Modifier.offset(x = 96.bp, y = 204.bp).width(780.bp), verticalArrangement = Arrangement.spacedBy(16.bp)) {
            BasicText(slide.title, style = Type.HeroTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val facts = slide.film?.let { filmFacts(it) }.orEmpty()
            if (facts.isNotEmpty()) BasicText(facts, style = Type.HeroMeta, maxLines = 1)
            if (slide.overview != null) BasicText(slide.overview, style = Type.HeroSummary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(
                Modifier.padding(top = 12.bp).focusProperties { down = focus.requester(DOTS) },
                horizontalArrangement = Arrangement.spacedBy(16.bp),
            ) {
                Button(stringResource(Res.string.play), { actions.play(slide) }, Modifier.focusMemory(focus, PLAY), icon = Icons.Play, size = ButtonSize.Hero)
                Button(stringResource(Res.string.home_more), { actions.more(slide) }, Modifier.focusMemory(focus, MORE), size = ButtonSize.Hero)
            }
            Dots(count, index, actions, Modifier.padding(top = 8.bp).focusMemory(focus, DOTS))
        }
    }
}

/** "2026 · 2 h 52 min · Adventure", with the parts the server gave. */
@Composable
private fun filmFacts(facts: FilmFacts): String {
    val runtime = facts.runtime?.inWholeMinutes?.toInt()?.let {
        if (it >= 60) stringResource(Res.string.runtime_hours_minutes, it / 60, it % 60) else stringResource(Res.string.runtime_minutes, it)
    }
    return listOfNotNull(facts.year?.toString(), runtime, facts.genre).joinToString(" · ")
}

/**
 * The carousel dots: one focus stop. Left and Right change the slide (board HoDots1); focused, the
 * current dot takes the ring.
 */
@Composable
private fun Dots(count: Int, index: Int, actions: HomeActions, modifier: Modifier) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (it.key) {
                    Key.DirectionLeft -> actions.previousSlide()
                    Key.DirectionRight -> actions.nextSlide()
                    else -> return@onPreviewKeyEvent false
                }
                true
            }
            .focusable()
            .height(44.bp),
        horizontalArrangement = Arrangement.spacedBy(10.bp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            when {
                i == index && focused -> Box(
                    Modifier.padding(horizontal = 5.bp).size(66.bp, 18.bp).focusRing(true, Corners.Full, ring = 5.bp).background(Colors.Text, Corners.Full),
                )
                i == index -> Box(Modifier.size(56.bp, 8.bp).background(Colors.Text, Corners.Full))
                else -> Box(Modifier.size(20.bp, 8.bp).background(DOT, Corners.Full))
            }
        }
    }
}

/** 1280×720 at the top right, faded to black at its left and bottom. Grey while it loads. */
@Composable
private fun BoxScope.HeroPicture(image: String?) {
    Box(Modifier.align(Alignment.TopEnd).wrapContentHeight(Alignment.Top, unbounded = true).size(1280.bp, 720.bp).background(HERO)) {
        if (image != null) AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(0f to Color.Black, 0.25f to Color(0xD9000000), 0.65f to Color.Transparent)))
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(260.bp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black))))
    }
}

/** Board HoLoad: grey blocks for the tabs, the hero and the first row. Search and Settings work. */
@Composable
private fun Loading(actions: HomeActions) {
    Box(Modifier.fillMaxSize()) {
        HeroPicture(null)
        Column(Modifier.offset(x = 96.bp, y = 204.bp)) {
            Placeholder(560.bp, 72.bp, Modifier.padding(top = 12.bp))
            Placeholder(360.bp, 18.bp, Modifier.padding(top = 34.bp))
            Placeholder(740.bp, 18.bp, Modifier.padding(top = 30.bp))
            Placeholder(600.bp, 18.bp, Modifier.padding(top = 22.bp))
            Row(Modifier.padding(top = 38.bp), horizontalArrangement = Arrangement.spacedBy(16.bp)) {
                Placeholder(170.bp, 68.bp)
                Placeholder(150.bp, 68.bp)
            }
        }
        Column(Modifier.offset(x = 92.bp, y = 700.bp), verticalArrangement = Arrangement.spacedBy(16.bp)) {
            Placeholder(280.bp, 26.bp, Modifier.padding(start = 4.bp, top = 8.bp, bottom = 9.bp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) { repeat(5) { ContinueCardPlaceholder() } }
        }
        TopBar(TimeFormat.System, tabsLoading = true, onSearch = actions::openSearch, onSettings = actions::openSettings)
    }
}

/** Top of the row [key] in px: on screen as last laid out, and in the scrolled content. */
private class RowTop(val key: String, val onScreen: Float, val inContent: Float)

/**
 * Vertical scrolling of Home: with the focus in the hero or the first row, the page is at its top
 * (board Main); in a lower row, that row's top sits under the top bar (board HomeRows). The rows
 * themselves scroll sideways as the library does by itself.
 *
 * The row is found from the focused element's position on screen, which comes from the last
 * layout; the distance is counted from [scroll]'s own value, which may be newer.
 */
private class RowScroll(
    private val scroll: ScrollState,
    private val firstRowTop: Float,
    private val rowsTop: Float,
    private val rowTops: () -> List<RowTop>,
) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val tops = rowTops()
        if (tops.isEmpty()) return 0f
        val row = tops.indexOfLast { it.onScreen <= offset }
        val target = if (row <= 0) tops.first().inContent - firstRowTop else tops[row].inContent - rowsTop
        return target - scroll.value
    }
}

/** Top of the first row: under the hero (board Main), or under the top bar (boards HoNoCar, HomeRows). */
private val ROWS_TOP_WITH_HERO = 700.bp
private val ROWS_TOP = 150.bp

private const val CONTINUE = "continue"
private const val PLAY = "play"
private const val MORE = "more"
private const val DOTS = "dots"
private const val SEARCH = "search"
private const val SETTINGS = "settings"

private val HERO = Color(0xFF141414)
private val DOT = Color(0x66FFFFFF)
