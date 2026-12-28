package dev.naison.crossfin.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size as CoilSize
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.design.AnHero
import dev.naison.crossfin.ui.design.AnLoad
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.Backdrop
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.ContinueCard
import dev.naison.crossfin.ui.design.ContinueCardPlaceholder
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.EpisodeActionsWindow
import dev.naison.crossfin.ui.design.EpisodeState
import dev.naison.crossfin.ui.design.EventToast
import dev.naison.crossfin.ui.design.ExitWindow
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LeaveAfter
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.LocalHoldFocus
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.Motion
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.RealTime
import dev.naison.crossfin.ui.design.ScreenMargin
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastKind
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.durationText
import dev.naison.crossfin.ui.design.ease
import dev.naison.crossfin.ui.design.episodeLine
import dev.naison.crossfin.ui.design.focusRing
import dev.naison.crossfin.ui.design.placeholderFill
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.rememberArrival
import dev.naison.crossfin.ui.design.rememberLateFade
import dev.naison.crossfin.ui.design.rememberSlide
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.slideTo
import dev.naison.crossfin.ui.design.slidingPage
import dev.naison.crossfin.ui.design.spec
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.detail.PhoneTitle
import dev.naison.crossfin.ui.detail.watchToastData
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.detail_seasons
import dev.naison.crossfin.ui.resources.home_continue_watching
import dev.naison.crossfin.ui.resources.home_more
import dev.naison.crossfin.ui.resources.home_recently_added
import dev.naison.crossfin.ui.resources.home_show_slide
import dev.naison.crossfin.ui.resources.play
import dev.naison.crossfin.ui.resources.season_episode
import dev.naison.crossfin.ui.resources.toast_cant_play_episode
import dev.naison.crossfin.ui.resources.toast_playback_not_started
import dev.naison.crossfin.ui.resources.toast_update_ready_text
import dev.naison.crossfin.ui.resources.toast_updated
import dev.naison.crossfin.ui.resources.toast_updated_text
import dev.naison.crossfin.ui.resources.update_available_title
import dev.naison.crossfin.ui.update.UpdateNews
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Home (boards Main, HomeRows, HoHero, HoDots1, HoTab, ShFocusSearch, HoNoCont, HoNoCar, HoLoad,
 * HoNoCarLoad, ExitAsk, HoTabsMany, HoTabsManyEnd, HoClock12). Back opens "Leave the app?". Without
 * any carousel slide, the rows start under the top bar (board HoNoCar). A part still loading keeps
 * its place with grey blocks (HoLoad, HoNoCarLoad). Holding OK on a "Continue watching" card opens
 * the same action window as on an episode of the show detail. On a phone or a tablet: [TouchHome].
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    actions: HomeActions,
    focus: FocusMemory = rememberFocusMemory(),
) {
    val touch = LocalTouch.current
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        // A phone or a tablet has no "Leave the app?" window (tablet rules).
        onBackCompleted = if (touch) actions::leave else actions::back,
    )
    // Whether an element of Home, not of its window, has had the focus.
    val chosen = remember { booleanArrayOf(false) }
    val toast =
        when (val shown = state.toast) {
            is HomeToast.Update ->
                when (val news = shown.news) {
                    is UpdateNews.Updated ->
                        ToastData(
                            stringResource(Res.string.toast_updated),
                            stringResource(Res.string.toast_updated_text, news.versionName),
                            ToastKind.Confirmation,
                        )
                    is UpdateNews.Ready ->
                        ToastData(
                            stringResource(Res.string.update_available_title, news.versionName),
                            stringResource(Res.string.toast_update_ready_text),
                            ToastKind.Update,
                        )
                }
            is HomeToast.Watch -> watchToastData(shown.toast)
            HomeToast.CantPlayEpisode,
            null ->
                ToastData(
                    stringResource(Res.string.toast_cant_play_episode),
                    stringResource(Res.string.toast_playback_not_started),
                )
        }
    Box(Modifier.fillMaxSize()) {
        val content = state.content
        val arrival =
            rememberArrival(
                content != null,
                content?.slides != null,
                content?.continueWatching != null,
                *content?.rows.orEmpty().map { it.items != null }.toBooleanArray(),
            )
        Box(Modifier.fillMaxSize().onFocusChanged { if (it.hasFocus) chosen[0] = true }) {
            when {
                state.unreachable -> ServerError(actions::retry, actions::back)
                content == null && LocalPhone.current -> PhoneHomeLoading(state.carousel, actions)
                content == null -> Loading(state.carousel, state.userName, actions)
                touch ->
                    TouchHome(
                        content,
                        state.slide,
                        state.carouselMoves,
                        state.slideShown,
                        state.userName,
                        actions,
                    )
                else ->
                    Loaded(
                        content,
                        state.slide,
                        state.carouselMoves,
                        state.slideShown,
                        state.userName,
                        state.holding?.id,
                        arrival,
                        actions,
                        focus,
                    )
            }
        }
        EventToast(state.toast, { toast }, actions::toastShown)
        WindowHost(state.askExit, actions::back, byKey = true) {
            ExitWindow(actions::leave, actions::back)
        }
        WindowHost(state.holding, actions::back) { entry ->
            EpisodeActionsWindow(
                episodeLine(entry.season, entry.episode, entry.episodeName) ?: entry.title,
                when {
                    entry.start > Duration.ZERO -> EpisodeState.InProgress
                    entry.watched -> EpisodeState.Watched
                    else -> EpisodeState.NotWatched
                },
                { actions.apply(entry, it) },
                resumeAt = positionText(entry.start),
            )
        }
    }
    // The element to focus again: read before the TV can give the focus to the first tab, when Home
    // comes back, the window closes or the focused card goes away in a reload.
    val restore = remember { arrayOf(focus.key) }
    val keyBeforeChange = remember(state.content) { focus.key }
    val asked = remember { booleanArrayOf(false) }
    val holdFocus = LocalHoldFocus.current
    val window = state.askExit || state.holding != null
    LaunchedEffect(state.content, window) {
        val content = state.content ?: return@LaunchedEffect
        if (window) {
            restore[0] = focus.key
            asked[0] = true
            return@LaunchedEffect
        }
        // The window closed before anything on Home had the focus: the screen keeps it, not the
        // first tab, until the first card is known.
        val hold = asked[0] && !chosen[0]
        asked[0] = false
        val key = restore[0].ifEmpty { keyBeforeChange }
        // Kept until the focus has moved: another part of a reload can arrive meanwhile and start
        // this again, when the TV has already given the focus of a card that went away to the first
        // tab.
        restore[0] = key
        // Else the first card (board Main), once it is known.
        if (!focus.focus(key)) {
            val first = firstFocus(content)
            if (first != null) focus.focus(first) else if (hold) holdFocus()
        }
        restore[0] = ""
    }
}

/**
 * The first card of the first row with cards ("Continue watching" in the default order), else Play,
 * else Search (board Main). Null while a part that decides it still loads, so that the focus lands
 * once and does not move when that part arrives.
 */
private fun firstFocus(content: HomeContent): String? {
    for (id in content.order) {
        if (id == HomeRow.CONTINUE_WATCHING) {
            val continueWatching = content.continueWatching ?: return null
            continueWatching.firstOrNull()?.let {
                return continueKey(it)
            }
            continue
        }
        val row =
            content.rows.firstOrNull { HomeRow.recentlyAdded(it.library.id) == id } ?: continue
        val items = row.items ?: return null
        items.firstOrNull()?.let {
            return posterKey(row, it)
        }
    }
    val slides = content.slides ?: return null
    return if (slides.isNotEmpty()) PLAY else SEARCH
}

@Composable
private fun Loaded(
    content: HomeContent,
    slideIndex: Int,
    moving: Boolean,
    shown: Duration,
    userName: String?,
    holding: String?,
    arrival: Arrival,
    actions: HomeActions,
    focus: FocusMemory,
) {
    val slide = content.slides?.getOrNull(slideIndex)
    // The carousel's place is kept while it loads.
    val carousel = content.slides?.isNotEmpty() ?: true
    val rows = homeRows(content, holding, arrival)
    val loadedRows = rows.filter { it.loaded }
    // How far the page is scrolled, in px.
    var pageTop by remember { mutableIntStateOf(0) }
    val pageHeight = remember { IntArray(1) }
    val page = rememberSlide()
    val density = LocalDensity.current
    val viewport = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val rowCoordinates = remember { HashMap<String, LayoutCoordinates>() }
    val rowsTop = with(density) { ROWS_TOP.toPx() }
    val rowTops = {
        val box = viewport[0]?.takeIf { it.isAttached }
        rows.mapNotNull { row ->
            val coordinates = rowCoordinates[row.key]?.takeIf { it.isAttached }
            if (box == null || coordinates == null) null
            else RowTop(row.key, onScreen = box.localPositionOf(coordinates).y)
        }
    }
    // The row the page last moved for, and its top in the page then: when the rows above it change
    // under the focus (a part arrives, or goes in a reload), the page moves for it again. None
    // while the focus is in the top bar: the page stays where it is.
    val movedFor = remember { arrayOf<String?>(null) }
    val movedAt = remember { floatArrayOf(0f) }
    val rowY = { key: String ->
        rowCoordinates[key]?.takeIf { it.isAttached }?.positionInParent()?.y
    }
    // With the focus in the hero or the first row, the page is at its top (board Main); in a lower
    // row, that row's top sits under the top bar (board HomeRows). The page jumps there, and slides
    // at Normal (AnDown), in its layer only.
    val scrollTo = { i: Int ->
        val y = rows.getOrNull(i)?.let { rowY(it.key) }
        movedFor[0] = rows.getOrNull(i)?.key
        movedAt[0] = y ?: 0f
        val top = if (i <= 0) 0f else y?.minus(rowsTop)
        // As far as the page goes: the last rows end at the bottom of the screen.
        val end = (pageHeight[0] - (viewport[0]?.size?.height ?: 0)).coerceAtLeast(0)
        if (top != null) {
            pageTop = top.roundToInt().coerceIn(0, end)
            actions.onCarouselOnScreen(pageTop == 0)
        }
    }
    // The page starts at its top, the carousel on screen, also when Home comes back.
    LaunchedEffect(Unit) { actions.onCarouselOnScreen(true) }
    PreloadSlides(content.slides.orEmpty())
    Box(
        Modifier.fillMaxSize()
            .onPlaced { viewport[0] = it }
            .slidingPage(page) {
                // Once scrolled, nothing of the rows above shows behind the top bar (board
                // HomeRows).
                if (pageTop == 0) drawContent()
                else clipRect(top = ROWS_TOP.toPx()) { this@slidingPage.drawContent() }
            },
    ) {
        Column(
            Modifier.fillMaxSize()
                .slideTo(page, unbounded = true) { -pageTop.toFloat() }
                .onGloballyPositioned { column ->
                    pageHeight[0] = column.size.height
                    val key = movedFor[0] ?: return@onGloballyPositioned
                    val i = rows.indexOfFirst { it.key == key }
                    if (i >= 0 && rowY(key).let { it != null && it != movedAt[0] }) scrollTo(i)
                },
        ) {
            if (carousel) {
                Loadable(arrival, slide != null, placeholder = { CarouselPlaceholder() }) {
                    if (slide != null) {
                        Carousel(
                            slide,
                            content.slides.size,
                            slideIndex,
                            moving,
                            shown,
                            actions,
                            focus,
                            Modifier.arrive(arrival).onFocusChanged {
                                if (it.hasFocus) scrollTo(-1)
                            },
                        )
                    }
                }
            } else {
                Box(Modifier.height(ROWS_TOP))
            }
            rows.forEachIndexed { i, row ->
                key(row.key) {
                    // Up goes to the nearest row with cards above, else the dots.
                    val above =
                        when {
                            rows.take(i).any { it.loaded } ->
                                focus.requester(rows.take(i).last { it.loaded }.key)
                            slide != null -> focus.requester(DOTS)
                            else -> null
                        }
                    // On each card: the row above is often laid out off screen, where the focus
                    // search would prefer the top bar.
                    val up =
                        remember(above) {
                            if (above != null) Modifier.focusProperties { up = above } else Modifier
                        }
                    Box(
                        Modifier.padding(top = if (i == 0) 0.bp else 56.bp)
                            .onPlaced { rowCoordinates[row.key] = it }
                            .onFocusChanged { if (it.hasFocus) scrollTo(i) }
                            .focusRequester(focus.requester(row.key)),
                    ) {
                        Loadable(arrival, row.loaded, placeholder = { row.placeholder() }) {
                            row.content(actions, focus, up)
                        }
                    }
                }
            }
        }
    }
    // The rows' scrolling column fills the screen behind the top bar, so it is not "below" it: Down
    // from the top bar goes to Play at the top of the page, else to the row under the top bar.
    val down = Modifier.focusProperties {
        down =
            when {
                slide != null && pageTop == 0 -> focus.requester(PLAY)
                else ->
                    rowTops()
                        .firstOrNull { top ->
                            top.onScreen >= rowsTop - 1 && loadedRows.any { it.key == top.key }
                        }
                        ?.let { focus.requester(it.key) } ?: FocusRequester.Default
            }
    }
    TopBar(
        Modifier.onFocusChanged { if (it.hasFocus) movedFor[0] = null },
        tabs = content.libraries.map { it.name },
        onTab = { actions.openLibrary(content.libraries[it]) },
        tabModifier = {
            down.focusMemory(focus, "tab:${content.libraries[it].id}").arrive(arrival)
        },
        onSearch = actions::openSearch,
        onSettings = actions::openSettings,
        userName = userName,
        onUser = actions::switchUser,
        searchModifier = down.focusMemory(focus, SEARCH),
        settingsModifier = down.focusMemory(focus, SETTINGS),
        userModifier = down.focusMemory(focus, USER),
    )
}

/**
 * A row of Home: its focus key and how it is drawn. [loaded] false: grey blocks ([placeholder]),
 * nothing to focus. [content] puts the modifier it is given on each card.
 */
private class RowOfHome(
    val key: String,
    val loaded: Boolean,
    val placeholder: @Composable () -> Unit,
    val content: @Composable (HomeActions, FocusMemory, Modifier) -> Unit,
)

/**
 * "Continue watching" and the "Recently added" rows that Settings › Home screen shows, in its
 * order; empty rows are not shown (board HoNoCont). A row still loading keeps its place with grey
 * blocks. [holding]: the id of the "Continue watching" entry whose action window is open.
 */
@Composable
private fun homeRows(content: HomeContent, holding: String?, arrival: Arrival): List<RowOfHome> {
    val latest = content.rows.associateBy { HomeRow.recentlyAdded(it.library.id) }
    return content.order.mapNotNull { id ->
        if (id == HomeRow.CONTINUE_WATCHING) continueRow(content.continueWatching, holding, arrival)
        else latest[id]?.let { latestRow(it, arrival) }
    }
}

/** "Continue watching"; null when it is empty. */
@Composable
private fun continueRow(
    continueWatching: List<ContinueEntry>?,
    holding: String?,
    arrival: Arrival,
): RowOfHome? {
    if (continueWatching == null)
        return RowOfHome(
            CONTINUE,
            false,
            { ContinueRowPlaceholder(Modifier.padding(start = CONTINUE_LEFT)) },
        ) { _, _, _ ->
        }
    if (continueWatching.isEmpty()) return null
    val continueTitle = stringResource(Res.string.home_continue_watching)
    return RowOfHome(
        CONTINUE,
        true,
        { ContinueRowPlaceholder(Modifier.padding(start = CONTINUE_LEFT)) },
    ) { actions, focus, moves ->
        // The card that has the focus, which pushes the next ones.
        var rowFocus by remember { mutableStateOf(false) }
        val focused =
            if (rowFocus) continueWatching.indexOfFirst { continueKey(it) == focus.key } else -1
        TitledRow(
            continueTitle,
            continueWatching,
            { it.id },
            Modifier.onFocusChanged { rowFocus = it.hasFocus },
            arrival = arrival,
        ) { entry ->
            ContinueCard(
                entry.title,
                continueSubtitle(entry),
                entry.image,
                entry.kind,
                entry.progress,
                { actions.play(entry) },
                moves.focusMemory(focus, continueKey(entry)),
                pushed = focused in 0 until continueWatching.indexOf(entry),
                selected = entry.id == holding,
                onLongClick = { actions.hold(entry) },
            )
        }
    }
}

/** A "Recently added" row; null when it is empty. */
@Composable
private fun latestRow(row: LatestRow, arrival: Arrival): RowOfHome? {
    val items =
        row.items ?: return RowOfHome(rowKey(row), false, { PosterRowPlaceholder() }) { _, _, _ -> }
    if (items.isEmpty()) return null
    val title = stringResource(Res.string.home_recently_added, row.library.name)
    return RowOfHome(rowKey(row), true, { PosterRowPlaceholder() }) { actions, focus, moves ->
        TitledRow(title, items, { it.id }, arrival = arrival) { entry ->
            PosterCard(
                entry.title,
                entry.image,
                entry.kind,
                { actions.open(entry) },
                moves.focusMemory(focus, posterKey(row, entry)),
                watched = entry.watched,
                remaining = entry.remaining,
            )
        }
    }
}

private fun continueKey(entry: ContinueEntry) = "continue:${entry.id}"

private fun rowKey(row: LatestRow) = "row:${row.library.id}"

private fun posterKey(row: LatestRow, entry: ItemCard) = "${rowKey(row)}:${entry.id}"

@Composable
internal fun continueSubtitle(entry: ContinueEntry): String =
    when {
        entry.season != null && entry.episode != null ->
            stringResource(Res.string.season_episode, entry.season, entry.episode)
        else -> entry.year?.toString().orEmpty()
    }

/**
 * The carousel: picture at the top right, title, film facts, summary, Play, More and the dots. Each
 * part has a fixed box, kept when the slide has nothing for it, so nothing moves between slides
 * (HandNew5, board HoBoxes). A slide change crossfades ([CarouselMotion]); [moving]: the carousel
 * moves on by itself, the current dot fills as its timer and the picture grows (AnHeroNorm);
 * paused, they stay where they are. [shown]: the time the slide has shown already.
 */
@Composable
private fun Carousel(
    slide: Slide,
    count: Int,
    index: Int,
    moving: Boolean,
    shown: Duration,
    actions: HomeActions,
    focus: FocusMemory,
    modifier: Modifier,
) {
    val motion = LocalMotion.current
    val scope = rememberCoroutineScope()
    val carousel = remember(scope) { CarouselMotion(slide, scope) }
    val changes = carousel.show(slide, motion)
    LaunchedEffect(changes) { carousel.play() }
    LaunchedEffect(changes, motion, moving, shown) { carousel.zoom(motion, moving, shown) }
    val layered = motion != Motion.None
    Box(
        modifier.fillMaxWidth().height(ROWS_TOP_WITH_CAROUSEL).onFocusChanged {
            actions.onCarouselFocus(it.hasFocus)
        },
    ) {
        Backdrop(CAROUSEL_FADE) {
            carousel.images.forEach { layer -> key(layer) { CarouselImage(layer, layered) } }
        }
        Column(Modifier.padding(start = ScreenMargin, top = 161.bp).width(CAROUSEL_TEXT_WIDTH)) {
            Box {
                carousel.texts.forEach { layer -> key(layer) { CarouselTexts(layer, layered) } }
            }
            Row(
                Modifier.padding(top = 28.bp).focusProperties { down = focus.requester(DOTS) },
                horizontalArrangement = Arrangement.spacedBy(16.bp),
            ) {
                // Nothing at the left of Play or the right of More: the focus stays (no move to the
                // rows).
                Button(
                    stringResource(Res.string.play),
                    { actions.play(slide) },
                    Modifier.focusProperties { left = FocusRequester.Cancel }
                        .focusMemory(focus, PLAY),
                    icon = Icons.Play,
                    size = ButtonSize.Carousel,
                )
                Button(
                    stringResource(Res.string.home_more),
                    { actions.more(slide) },
                    Modifier.focusProperties { right = FocusRequester.Cancel }
                        .focusMemory(focus, MORE),
                    size = ButtonSize.Carousel,
                )
            }
            Dots(
                count,
                index,
                moving,
                shown,
                actions,
                Modifier.padding(top = 24.bp).focusMemory(focus, DOTS),
            )
        }
    }
}

/** The picture of one slide, as [layer] draws it now. */
@Composable
internal fun CarouselImage(layer: CarouselLayer, layered: Boolean) {
    val image = layer.slide.image ?: return
    val fade = rememberLateFade(image)
    AsyncImage(
        backdropRequest(image),
        null,
        Modifier.fillMaxSize()
            .then(fade.modifier)
            .then(
                if (layered)
                    Modifier.graphicsLayer {
                        alpha = layer.alpha
                        scaleX = layer.zoom
                        scaleY = layer.zoom
                    }
                else Modifier,
            ),
        contentScale = ContentScale.Crop,
        onSuccess = fade::arrived,
    )
}

/**
 * The title, the facts and the summary of one slide, as [layer] draws them now; smaller on a phone
 * (PhNavA).
 */
@Composable
internal fun CarouselTexts(layer: CarouselLayer, layered: Boolean) {
    val slide = layer.slide
    val title =
        if (layered)
            Modifier.graphicsLayer {
                alpha = layer.alpha
                translationY = layer.rise * 1.bp.toPx()
            }
        else Modifier
    val meta =
        if (layered)
            Modifier.graphicsLayer {
                alpha = layer.metaAlpha
                translationY = layer.metaRise * 1.bp.toPx()
            }
        else Modifier
    val phone = LocalPhone.current
    Column {
        Box(
            title.height(if (phone) 68.tdp else 176.bp),
            contentAlignment = Alignment.BottomStart,
        ) {
            CarouselTitle(slide)
        }
        Box(
            Modifier.padding(top = if (phone) 8.tdp else 16.bp)
                .then(meta)
                .height(if (phone) 20.tdp else 36.bp),
        ) {
            val facts =
                slide.film?.let { filmFacts(it) } ?: slide.show?.let { showFacts(it) }.orEmpty()
            BasicText(
                facts,
                style = if (phone) Type.CarouselMeta.sized(13, 20) else Type.CarouselMeta,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // Two lines take 81.2 px: the box is 81 px, as on the board.
        Box(
            Modifier.padding(top = if (phone) 6.tdp else 16.bp)
                .then(meta)
                .height(if (phone) 40.tdp else 81.bp)
                .wrapContentHeight(Alignment.Top, unbounded = true),
        ) {
            if (slide.overview != null)
                BasicText(
                    slide.overview,
                    style = if (phone) Type.CarouselSummary.sized(14, 20) else Type.CarouselSummary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
        }
    }
}

/**
 * The slide's logo, 720 × 160 px at most, 32 px above the facts; else, or when it does not load,
 * the title in text: 88 px on one line, else 64 px on two, else 52 px on three then "…" (HandNew5).
 * On a phone: 220 × 60 dp at most (PhNavA), or the text on two lines.
 */
@Composable
private fun CarouselTitle(slide: Slide) {
    var logoFailed by remember(slide.logo) { mutableStateOf(false) }
    val phone = LocalPhone.current
    if (slide.logo != null && !logoFailed) {
        val boxWidth = if (phone) PHONE_LOGO_WIDTH else LOGO_BOX_WIDTH
        val boxHeight = if (phone) PHONE_LOGO_HEIGHT else LOGO_BOX_HEIGHT
        // Sized as the boards' <img>: one board px per picture px, fitted into the box.
        var size by remember(slide.logo) { mutableStateOf(DpSize.Zero) }
        val fade = rememberLateFade(slide.logo)
        AsyncImage(
            logoRequest(slide.logo),
            slide.title,
            Modifier.padding(bottom = if (phone) 0.bp else 16.bp).size(size).then(fade.modifier),
            onSuccess = {
                fade.arrived(it)
                val w = it.painter.intrinsicSize.width
                val h = it.painter.intrinsicSize.height
                if (!(w > 0f && h > 0f)) {
                    logoFailed = true
                    return@AsyncImage
                }
                val scale = minOf(1f, boxWidth / w, boxHeight / h)
                size = DpSize((w * scale).roundToInt().bp, (h * scale).roundToInt().bp)
            },
            onError = { logoFailed = true },
            contentScale = ContentScale.Fit,
        )
        return
    }
    if (phone) return PhoneTitle(slide.title)
    val measurer = rememberTextMeasurer()
    val width = with(LocalDensity.current) { CAROUSEL_TEXT_WIDTH.roundToPx() }
    val styles = listOf(Type.CarouselTitle to 1, Type.CarouselTitleMedium to 2)
    val small = Type.CarouselTitleSmall
    val (style, lines) =
        remember(slide.title, measurer, width, small) {
            styles.firstOrNull { (style, lines) ->
                !measurer
                    .measure(
                        slide.title,
                        style,
                        maxLines = lines,
                        constraints = Constraints(maxWidth = width),
                    )
                    .hasVisualOverflow
            } ?: (small to 3)
        }
    BasicText(slide.title, style = style, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

/** The logo at its own size; the same request preloads it. */
@Composable
private fun logoRequest(url: String) =
    ImageRequest.Builder(LocalPlatformContext.current).data(url).size(CoilSize.ORIGINAL).build()

/**
 * The backdrop at the size drawn; the same request preloads it, so a slide change shows it at once.
 */
@Composable
private fun backdropRequest(url: String): ImageRequest {
    val size = with(LocalDensity.current) { CoilSize(1280.bp.roundToPx(), 720.bp.roundToPx()) }
    return ImageRequest.Builder(LocalPlatformContext.current).data(url).size(size).build()
}

/** Loads every slide's backdrop and logo into the memory cache. */
@Composable
internal fun PreloadSlides(slides: List<Slide>) {
    val context = LocalPlatformContext.current
    val requests = slides.flatMap {
        listOfNotNull(
            it.image?.let { url -> backdropRequest(url) },
            it.logo?.let { url -> logoRequest(url) },
        )
    }
    // The pictures only: the slides also change when a number of seasons arrives.
    LaunchedEffect(slides.map { it.image to it.logo }) {
        val loader = SingletonImageLoader.get(context)
        requests.forEach { loader.enqueue(it) }
    }
}

/** "2026 · 2 h 52 min · Adventure", with the parts the server gave. */
@Composable
private fun filmFacts(facts: FilmFacts): String {
    val runtime = facts.runtime?.let { durationText(it) }
    return listOfNotNull(facts.year?.toString(), runtime, facts.genre).joinToString(" · ")
}

/** "2011–2018 · 7 seasons · Comedy"; a show still running, "2019–" (HandNew13). */
@Composable
private fun showFacts(facts: ShowSlideFacts): String {
    val start = facts.startYear
    val years =
        when {
            start == null -> null
            facts.running -> "$start–"
            facts.endYear == null || facts.endYear == start -> start.toString()
            else -> "$start–${facts.endYear}"
        }
    val seasons =
        facts.seasons
            ?.takeIf { it > 0 }
            ?.let { pluralStringResource(Res.plurals.detail_seasons, it, it) }
    return listOfNotNull(years, seasons, facts.genre).joinToString(" · ")
}

/**
 * The carousel dots: one focus stop. Left and Right change the slide (board HoDots1); focused, the
 * current dot takes the ring. At Normal the dots take their widths in [AnHero.NORMAL_DOT] and the
 * current one fills from left to right in the slide's time (AnHeroNorm), on the clock of the
 * slide's timer: real time, from [shown], while the carousel [moving]. Paused, the fill stays where
 * it is.
 */
@Composable
private fun Dots(
    count: Int,
    index: Int,
    moving: Boolean,
    shown: Duration,
    actions: HomeActions,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val motion = LocalMotion.current
    val label = stringResource(Res.string.home_show_slide, index + 1)
    val fill = remember(index) { Animatable(0f) }
    val timer = motion == Motion.Normal && count > 1
    LaunchedEffect(fill, timer, moving, shown) {
        if (!timer || !moving) return@LaunchedEffect
        fill.snapTo((shown / SLIDE_TIME).toFloat().coerceIn(0f, 1f))
        val millis = (SLIDE_TIME - shown).inWholeMilliseconds.toInt().coerceAtLeast(0)
        withContext(RealTime) { fill.animateTo(1f, tween(millis, easing = LinearEasing)) }
    }
    Row(
        modifier
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = label }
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
            val width =
                animateDpAsState(
                    if (i == index) 56.bp else 20.bp,
                    motion.spec(ease(AnHero.NORMAL_DOT)),
                )
            // The width is read when the dot is measured: no recomposition while it changes.
            val size = Modifier.layout { measurable, _ ->
                val dot =
                    measurable.measure(
                        Constraints.fixed(width.value.roundToPx(), 8.bp.roundToPx()),
                    )
                layout(dot.width, dot.height) { dot.place(0, 0) }
            }
            when {
                i == index && focused ->
                    Box(
                        Modifier.padding(horizontal = 5.bp)
                            .size(66.bp, 18.bp)
                            .focusRing(true, Corners.Full, ring = 5.bp)
                            .background(Colors.Text, Corners.Full),
                    )
                i == index && timer ->
                    Box(size.clip(Corners.Full).background(Colors.CarouselDot)) {
                        Box(
                            Modifier.fillMaxSize()
                                .graphicsLayer {
                                    scaleX = fill.value
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .background(Colors.Text),
                        )
                    }
                i == index -> Box(size.background(Colors.Text, Corners.Full))
                else -> Box(size.background(Colors.CarouselDot, Corners.Full))
            }
        }
    }
}

/**
 * Board HoLoad: grey blocks for the tabs, the hero and the first row. Search, Settings and the user
 * button work. Without the [carousel], the row starts under the top bar, as in HoNoCarLoad.
 */
@Composable
private fun Loading(carousel: Boolean, userName: String?, actions: HomeActions) {
    Box(Modifier.fillMaxSize()) {
        if (carousel) CarouselPlaceholder()
        ContinueRowPlaceholder(
            Modifier.offset(
                x = CONTINUE_LEFT,
                y = if (carousel) ROWS_TOP_WITH_CAROUSEL else ROWS_TOP,
            ),
        )
        TopBar(
            tabsLoading = true,
            onSearch = actions::openSearch,
            onSettings = actions::openSettings,
            userName = userName,
            onUser = actions::switchUser,
        )
    }
}

/** The carousel while it loads (board HoLoad). */
@Composable
private fun CarouselPlaceholder() {
    Box(Modifier.fillMaxWidth().height(ROWS_TOP_WITH_CAROUSEL)) {
        Backdrop(null, CAROUSEL_FADE)
        Column(Modifier.offset(x = ScreenMargin, y = 240.bp)) {
            Placeholder(560.bp, 72.bp, Modifier.padding(top = 12.bp))
            Placeholder(360.bp, 18.bp, Modifier.padding(top = 34.bp))
            Placeholder(740.bp, 18.bp, Modifier.padding(top = 30.bp))
            Placeholder(600.bp, 18.bp, Modifier.padding(top = 22.bp))
            Row(
                Modifier.padding(top = 38.bp),
                horizontalArrangement = Arrangement.spacedBy(16.bp),
            ) {
                Placeholder(170.bp, 68.bp)
                Placeholder(150.bp, 68.bp)
            }
        }
    }
}

/** "Continue watching" while it loads (boards HoLoad, HoNoCarLoad). */
@Composable
private fun ContinueRowPlaceholder(modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.bp)) {
        LeaveAfter(AnLoad.cardDelay(0)) {
            Placeholder(280.bp, 26.bp, Modifier.padding(start = 4.bp, top = 8.bp, bottom = 9.bp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) {
            repeat(5) { LeaveAfter(AnLoad.cardDelay(it)) { ContinueCardPlaceholder() } }
        }
    }
}

/** A "Recently added" row while it loads (board HoNoCarLoad). */
@Composable
private fun PosterRowPlaceholder() {
    Column(
        Modifier.padding(start = ScreenMargin),
        verticalArrangement = Arrangement.spacedBy(16.bp),
    ) {
        LeaveAfter(AnLoad.cardDelay(0)) {
            Placeholder(340.bp, 26.bp, Modifier.padding(top = 9.bp, bottom = 8.bp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) {
            POSTER_LINES.forEachIndexed { i, line ->
                LeaveAfter(AnLoad.cardDelay(i)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.bp)) {
                        Box(Modifier.size(208.bp, 312.bp).placeholderFill(Corners.Card))
                        Placeholder(line.bp, 14.bp, Modifier.padding(vertical = 8.bp))
                    }
                }
            }
        }
    }
}

/** Top of the row [key] on screen as last laid out, in px. */
private class RowTop(val key: String, val onScreen: Float)

/**
 * Top of the first row: under the hero (board Main), or under the top bar (boards HoNoCar,
 * HomeRows).
 */
private val ROWS_TOP_WITH_CAROUSEL = 700.bp
private val ROWS_TOP = 150.bp

/** Left edge of the "Continue watching" placeholders (boards HoLoad, HoNoCarLoad). */
private val CONTINUE_LEFT = 92.bp

/** Width of the carousel's texts; the title is measured in it. */
internal val CAROUSEL_TEXT_WIDTH = 780.bp

private const val CONTINUE = "continue"

/** Widths of the grey title lines under the posters of a loading row (board HoNoCarLoad). */
private val POSTER_LINES = listOf(150, 180, 120, 160, 100, 140, 170, 130)
private const val PLAY = "play"
private const val MORE = "more"
private const val DOTS = "dots"
private const val SEARCH = "search"
private const val SETTINGS = "settings"
private const val USER = "user"

/** Height of the fade at the bottom of the carousel picture (board Main). */
private const val CAROUSEL_FADE = 260

/** Box of the carousel logo, in board px (HandNew5). */
private const val LOGO_BOX_WIDTH = 720f
private const val LOGO_BOX_HEIGHT = 160f

/** The same on a phone: 220 × 60 dp, in board px. */
private const val PHONE_LOGO_WIDTH = 330f
private const val PHONE_LOGO_HEIGHT = 90f
