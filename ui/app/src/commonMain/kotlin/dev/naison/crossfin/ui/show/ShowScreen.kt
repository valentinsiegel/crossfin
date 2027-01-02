package dev.naison.crossfin.ui.show

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.FocusGone
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.PersonEntry
import dev.naison.crossfin.ui.design.AnHead
import dev.naison.crossfin.ui.design.AnLoad
import dev.naison.crossfin.ui.design.AnMark
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.Backdrop
import dev.naison.crossfin.ui.design.BarTitle
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.EpisodeActionsWindow
import dev.naison.crossfin.ui.design.EpisodeCard
import dev.naison.crossfin.ui.design.EpisodeCardPlaceholder
import dev.naison.crossfin.ui.design.EpisodeState
import dev.naison.crossfin.ui.design.FocusRow
import dev.naison.crossfin.ui.design.FocusRows
import dev.naison.crossfin.ui.design.LeaveAfter
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.LocalKeys
import dev.naison.crossfin.ui.design.LocalLeaving
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.NoScrollToFocus
import dev.naison.crossfin.ui.design.PersonCardPlaceholder
import dev.naison.crossfin.ui.design.Pill
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.SHOW_HEADER_TOP
import dev.naison.crossfin.ui.design.ScreenMargin
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.ShowTitle
import dev.naison.crossfin.ui.design.TitledRowPlaceholder
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.edgeFade
import dev.naison.crossfin.ui.design.episodeLine
import dev.naison.crossfin.ui.design.normalCrossing
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.rememberArrival
import dev.naison.crossfin.ui.design.rememberRowScroller
import dev.naison.crossfin.ui.design.rememberSlide
import dev.naison.crossfin.ui.design.roundedMinutes
import dev.naison.crossfin.ui.design.slideTo
import dev.naison.crossfin.ui.design.slideY
import dev.naison.crossfin.ui.design.slidingPage
import dev.naison.crossfin.ui.design.tabCrossing
import dev.naison.crossfin.ui.detail.WatchToastHost
import dev.naison.crossfin.ui.detail.peopleRow
import dev.naison.crossfin.ui.detail.rowKey
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.detail_cast
import dev.naison.crossfin.ui.resources.detail_guests
import dev.naison.crossfin.ui.resources.detail_season_error_title
import dev.naison.crossfin.ui.resources.detail_seasons
import dev.naison.crossfin.ui.resources.detail_time_left
import dev.naison.crossfin.ui.resources.error_server_returned
import dev.naison.crossfin.ui.resources.loading
import dev.naison.crossfin.ui.resources.runtime_minutes
import dev.naison.crossfin.ui.resources.try_again
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Show detail (boards Detail, SdEpisode, SdSeason, SdPillFocus, SdPillOpen, SdSeasonsMany,
 * SdHoldProg, SdHoldNew, SdHoldSeen, SdOneSeason, SdNoImg, SdLoad, SdLoadKnown, SdEpisodesErr,
 * DetailCast, DetailGuests). The header shows the focused episode. With the focus on Cast or the
 * guests, the header goes and the title moves beside Back (boards DetailCast, DetailGuests). On a
 * phone or a tablet: [TouchShow].
 */
@Composable
fun ShowScreen(
    state: ShowUiState,
    actions: ShowActions,
    focus: FocusMemory = rememberFocusMemory(),
) {
    Box(Modifier.fillMaxSize()) {
        val show = state.show
        val arrival = rememberArrival(show != null, state.episodes != null)
        // What the opener knew shows at once while the show loads (board SdLoadKnown): it does not
        // fade in again.
        val known = remember { booleanArrayOf(false, false) }
        val loading = remember { arrayOf<ShowUiState?>(null) }
        if (show == null) {
            known[0] = state.known != null && state.titleKnown
            known[1] = state.known != null
            loading[0] = state
        }
        if (state.unreachable) {
            ServerError(actions::retry, actions::back)
        } else if (LocalTouch.current) {
            TouchShow(state, arrival, actions)
        } else {
            Loadable(
                arrival,
                show != null,
                Modifier.fillMaxSize(),
                placeholder = { Loading(loading[0]?.known, loading[0]?.titleKnown == true) },
            ) {
                if (show != null) Loaded(show, state, arrival, known, actions, focus)
            }
            if (show == null) TopBar(Modifier.focusMemory(focus, BACK), onBack = actions::back)
        }
        WindowHost(state.holding, actions::closeWindow) { holding ->
            EpisodeActionsWindow(
                episodeLabel(holding),
                when {
                    holding.inProgress -> EpisodeState.InProgress
                    holding.watched -> EpisodeState.Watched
                    else -> EpisodeState.NotWatched
                },
                { actions.apply(holding, it) },
                resumeAt = positionText(holding.position),
            )
        }
        WatchToastHost(state.toast, actions::toastShown)
    }
}

@Composable
private fun Loaded(
    show: ShowFacts,
    state: ShowUiState,
    arrival: Arrival,
    known: BooleanArray,
    actions: ShowActions,
    focus: FocusMemory,
) {
    // The row under the episodes (Cast, guests) that has the focus, if any.
    var lowerRow by remember { mutableStateOf<Int?>(null) }
    val lower = lowerRow != null
    val pills = state.seasons.size > 1
    // Top of the cards under the header, then with the focus on a lower row.
    val cardsUnderHeader = if (pills) CARDS_TOP else 572
    val cardsTop =
        when {
            !lower -> cardsUnderHeader
            pills -> 216
            else -> 134
        }
    // The open season: its place among the seasons can change on the server.
    val season = state.seasons.getOrNull(state.season)?.id.orEmpty()
    val selectedPill =
        state.seasons
            .getOrNull(state.season)
            ?.takeIf { pills }
            ?.let { focus.requester(seasonKey(it.id)) }
    val episodesRow = remember { FocusRequester() }
    val list = rememberLazyListState()
    val rows =
        lowerRows(state.cast, state.current?.guests.orEmpty(), !lower, arrival, actions, focus)
    // The season whose "Try again" was pressed: the button goes, so the focus goes to its cards
    // once they are there. Forgotten when it fails again or another season opens.
    val retried = remember { arrayOf<String?>(null) }
    val firstLower = rows.firstOrNull()?.let { focus.requester(rowKey(it.key)) }
    // With the focus on a lower row the header is not drawn; it slides up and down with the page
    // (AnDown).
    val page = rememberSlide()
    val headerShift = cardsTop - cardsUnderHeader
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .slidingPage(page) { if (!lower) drawContent() }
                .slideTo(page) { headerShift.bp.toPx() },
        ) {
            Backdrop(show.backdrop)
            Header(show, state.current, state.seasonFailed, arrival, known)
        }
        if (pills) {
            // Focus properties go on each element: a group's own do not apply to its children.
            val rowFocus = state.rowFocus
            val down =
                remember(rowFocus) {
                    Modifier.focusProperties {
                        if (rowFocus != null) down = focus.requester(episodeKey(rowFocus))
                    }
                }
            // The open season shows among the pills when it opens without the focus on its pill.
            val openPill = remember { BringIntoViewRequester() }
            LaunchedEffect(season) { openPill.bringIntoView() }
            val pillsTop = if (lower) 134 else PILLS_TOP
            PillStrip(
                selectedPill,
                Modifier.slideY { pillsTop.bp.toPx() }.offset(y = pillsTop.bp).arrive(arrival),
            ) {
                state.seasons.forEachIndexed { i, season ->
                    Pill(
                        season.name,
                        i == state.season,
                        { actions.openSeason(i) },
                        down
                            .then(
                                if (i == state.season) Modifier.bringIntoViewRequester(openPill)
                                else Modifier,
                            )
                            .focusMemory(focus, seasonKey(season.id)),
                    )
                }
            }
        }
        val moves =
            remember(selectedPill, firstLower) {
                Modifier.focusProperties {
                    if (selectedPill != null) up = selectedPill
                    if (firstLower != null) down = firstLower
                }
            }
        // Another season: its cards and the old ones cross (AnTab).
        Crossfade(
            SeasonCards(
                season,
                state.episodes,
                state.seasonFailed,
                list,
                state.holding?.id,
                state.rowStart,
                hasNext = state.season < state.seasons.lastIndex,
                hasPrevious = state.season > 0,
            ),
            { it.season },
            LocalMotion.current.tabCrossing(),
            Modifier.slideY { cardsTop.bp.toPx() }.offset(y = cardsTop.bp),
        ) { cards ->
            if (cards.failed) {
                SeasonError(
                    {
                        retried[0] = cards.season
                        actions.retrySeason()
                    },
                    Modifier.focusRequester(episodesRow),
                    moves.focusMemory(focus, RETRY),
                )
            } else {
                // The season going away keeps its cards where they were; the new one has the row's
                // state.
                val row =
                    if (LocalLeaving.current)
                        remember {
                            LazyListState(
                                cards.list.firstVisibleItemIndex,
                                cards.list.firstVisibleItemScrollOffset,
                            )
                        }
                    else cards.list
                Loadable(
                    arrival,
                    cards.episodes != null,
                    placeholder = {
                        EpisodePlaceholders(
                            Modifier.focusRequester(episodesRow).padding(start = ScreenMargin),
                        )
                    },
                ) {
                    if (cards.episodes != null)
                        Episodes(
                            cards.episodes,
                            cards.holding,
                            row,
                            cards.rowStart,
                            arrival,
                            actions,
                            focus,
                            Modifier.focusRequester(episodesRow),
                            moves,
                            hasNextSeason = cards.hasNext,
                            hasPreviousSeason = cards.hasPrevious,
                        )
                }
            }
        }
        if (rows.isNotEmpty()) {
            FocusRows(rows, cardsTop + if (lower) 284 else 262, lowerRow ?: 0, episodesRow) {
                lowerRow = it
            }
        }
        TopBar(Modifier.focusMemory(focus, BACK), onBack = actions::back)
        if (lower) BarTitle(show.name)
    }
    // Opening: the episode to open on, its row starting one card before it. Coming back: the
    // element that had the focus. After OK on a season: its row moves, the focus stays on the pill.
    val shownStart = rememberSaveable { mutableStateOf("") }
    val episodes = state.episodes
    // When the card to open on is not there: the first card, else the open season, else Back.
    val openingFocus: suspend () -> Unit = {
        val ok =
            state.rowFocus?.let { focus.focus(episodeKey(it)) } == true ||
                episodes?.firstOrNull()?.let { focus.focus(episodeKey(it.id)) } == true ||
                (pills &&
                    state.seasons.getOrNull(state.season)?.let { focus.focus(seasonKey(it.id)) } ==
                        true)
        if (!ok) focus.focus(BACK)
    }
    LaunchedEffect(season, state.rowStart, episodes != null, state.seasonFailed) {
        if (episodes == null) return@LaunchedEffect
        // A season that did not load: the focus goes to "Try again" (HandNew14).
        if (state.seasonFailed) {
            retried[0] = null
            return@LaunchedEffect run { focus.focus(RETRY) }
        }
        if (retried[0] == season) {
            retried[0] = null
            shownStart.value = "$season:${state.rowStart}"
            list.scrollToItem(state.rowStart)
            return@LaunchedEffect openingFocus()
        }
        retried[0] = null
        val start = "$season:${state.rowStart}"
        if (shownStart.value != start) {
            val first = shownStart.value.isEmpty()
            shownStart.value = start
            list.scrollToItem(state.rowStart)
            // A focus the user moved while the episodes loaded, Back included, stays where it is.
            if (first && focus.key.isEmpty()) return@LaunchedEffect openingFocus()
        }
        if (focus.key.isNotEmpty() && state.holding == null && !focus.focus()) openingFocus()
    }
    val keys =
        remember(episodes, state.seasons) {
            episodes?.let {
                (it.map { e -> episodeKey(e.id) } +
                        if (pills) state.seasons.map { s -> seasonKey(s.id) } else emptyList())
                    .toSet()
            }
        }
    // A season that failed gives the focus to "Try again", above.
    FocusGone(focus, keys) { if (!state.seasonFailed) openingFocus() }
    // The card under the window gets the focus back when it closes; the TV may have given it to
    // Back meanwhile.
    val beforeWindow = remember { arrayOf("") }
    LaunchedEffect(state.holding) {
        if (state.holding != null) beforeWindow[0] = focus.key
        else if (beforeWindow[0].isNotEmpty()) focus.focus(beforeWindow[0])
    }
}

/**
 * Cast, then the current episode's guests; a row with nobody is left out. Titles of 28 px under the
 * header, 34 px once scrolled ([small] false, board DetailCast). Each row answers to the focus
 * requester "row:<key>" of [focus], for Down from the episodes.
 */
@Composable
private fun lowerRows(
    cast: List<PersonEntry>,
    guests: List<PersonEntry>,
    small: Boolean,
    arrival: Arrival,
    actions: ShowActions,
    focus: FocusMemory,
): List<FocusRow> {
    val castTitle = stringResource(Res.string.detail_cast)
    val guestsTitle = stringResource(Res.string.detail_guests)
    // Each row is kept while its people do not change, so that a focus move in the episodes does
    // not redraw it.
    val castRow =
        remember(cast, small, castTitle) {
            cast
                .takeIf { it.isNotEmpty() }
                ?.let {
                    peopleRow("cast", castTitle, it, small, arrival, focus, actions::openPerson)
                }
        }
    val guestRow =
        remember(guests, small, guestsTitle) {
            guests
                .takeIf { it.isNotEmpty() }
                ?.let {
                    peopleRow("guest", guestsTitle, it, small, arrival, focus, actions::openPerson)
                }
        }
    return remember(castRow, guestRow) { listOfNotNull(castRow, guestRow) }
}

@Composable
private fun Episodes(
    episodes: List<EpisodeEntry>,
    holding: String?,
    list: LazyListState,
    start: Int,
    arrival: Arrival,
    actions: ShowActions,
    focus: FocusMemory,
    modifier: Modifier,
    moves: Modifier,
    hasNextSeason: Boolean,
    hasPreviousSeason: Boolean,
) {
    val scroller = rememberRowScroller(list)
    CompositionLocalProvider(LocalBringIntoViewSpec provides NoScrollToFocus) {
        LazyRow(
            modifier.focusRestorer(),
            state = list,
            contentPadding = PaddingValues(horizontal = ScreenMargin),
            horizontalArrangement = Arrangement.spacedBy(20.bp),
        ) {
            itemsIndexed(episodes, { _, it -> it.id }) { i, episode ->
                EpisodeCard(
                    cardTitle(episode),
                    episode.runtime?.let { minutesText(it.roundedMinutes()) },
                    episode.image,
                    { actions.play(episode) },
                    moves
                        .then(
                            if (hasNextSeason && i == episodes.lastIndex)
                                Modifier.onArrow(Key.DirectionRight) {
                                    actions.openNextSeason(episode)
                                }
                            else Modifier,
                        )
                        .then(
                            if (hasPreviousSeason && i == 0)
                                Modifier.onArrow(Key.DirectionLeft) {
                                    actions.openPreviousSeason(episode)
                                }
                            else Modifier,
                        )
                        .arrive(arrival, AnLoad.cardDelay(i - start))
                        .focusMemory(focus, episodeKey(episode.id))
                        .onFocusChanged {
                            if (it.isFocused) {
                                scroller.focus(i)
                                actions.focusEpisode(episode)
                            }
                        }
                        // Nothing shows left of the margin (board Detail): a card that starts there
                        // is not drawn.
                        .drawWithContent {
                            if (
                                (list.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.index == i }
                                    ?.offset ?: 0) >= 0
                            )
                                drawContent()
                        },
                    progress = episode.progress,
                    watched = episode.watched,
                    selected = holding == episode.id,
                    onLongClick = { actions.hold(episode) },
                )
            }
        }
    }
}

/**
 * In place of the episodes of a season that did not load (board SdEpisodesErr): a message and "Try
 * again", in the 180 px of the cards.
 */
@Composable
internal fun SeasonError(
    onRetry: () -> Unit,
    modifier: Modifier,
    buttonModifier: Modifier,
    margin: Dp = ScreenMargin,
) {
    Column(
        modifier.padding(start = margin).height(180.bp),
        verticalArrangement = Arrangement.Center,
    ) {
        BasicText(
            stringResource(Res.string.detail_season_error_title),
            style = Type.CardTitleLarge,
            maxLines = 1,
        )
        BasicText(
            stringResource(Res.string.error_server_returned),
            Modifier.padding(top = 4.bp),
            style = Type.CardLine.copy(color = Colors.TextSecondary),
            maxLines = 1,
        )
        Button(
            stringResource(Res.string.try_again),
            onRetry,
            buttonModifier.padding(top = 22.bp),
            size = ButtonSize.Inline,
        )
    }
}

/**
 * The header: title, show facts, then the episode: "S4 E10 · Girl Fight", its length (and what is
 * left when in progress), its summary on 3 lines at most. No button (HandNew4). When the season did
 * not load ([seasonFailed]), the show's summary in place of the episode (board SdEpisodesErr).
 */
@Composable
private fun Header(
    show: ShowFacts,
    episode: EpisodeEntry?,
    seasonFailed: Boolean,
    arrival: Arrival,
    known: BooleanArray,
) {
    Column(Modifier.offset(x = ScreenMargin, y = SHOW_HEADER_TOP.bp).width(760.bp)) {
        Box(if (known[0]) Modifier else Modifier.arrive(arrival)) {
            ShowTitle(show.name, show.logo)
        }
        BasicText(
            showFacts(show),
            Modifier.padding(top = 10.bp)
                .then(if (known[1]) Modifier else Modifier.arrive(arrival)),
            style = Type.DetailMeta,
            maxLines = 1,
        )
        // The focused episode's text crossfades when an arrow key moves the focus (AnHeadNorm), and
        // when it is marked as watched (AnMarkNorm). Any other change (progress, a reload,
        // unmarked) shows at once.
        val shown = HeaderText(episode, seasonFailed, show.overview)
        val before = remember { arrayOf(shown) }
        val motion = LocalMotion.current
        val keys = LocalKeys.current
        val was = before[0]
        val crossing =
            when {
                was.episode?.id == episode?.id && was.failed == seasonFailed ->
                    if (was.episode?.watched == false && episode?.watched == true)
                        motion.normalCrossing(AnMark.NORMAL_REST)
                    else null
                keys.arrowMove() -> motion.normalCrossing(AnHead.NORMAL)
                else -> null
            }
        before[0] = shown
        Crossfade(shown, { it }, crossing, Modifier.arrive(arrival)) { text -> EpisodeText(text) }
    }
}

/**
 * What the lower part of the header shows: the show's summary ([overview]) when the season failed,
 * else the focused episode.
 */
private data class HeaderText(
    val episode: EpisodeEntry?,
    val failed: Boolean,
    val overview: String?,
)

@Composable
private fun EpisodeText(text: HeaderText) {
    Column {
        if (text.failed) {
            if (text.overview != null) {
                BasicText(
                    text.overview,
                    Modifier.padding(top = 26.bp),
                    style = Type.DetailSummary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            return@Column
        }
        val episode = text.episode ?: return@Column
        BasicText(
            episodeLabel(episode),
            Modifier.padding(top = 26.bp),
            style = Type.DetailEpisode,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val length = episodeLength(episode)
        if (length.isNotEmpty())
            BasicText(length, Modifier.padding(top = 4.bp), style = Type.DetailMeta, maxLines = 1)
        if (episode.overview != null) {
            BasicText(
                episode.overview,
                Modifier.padding(top = 12.bp),
                style = Type.DetailSummary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The cards of one season and the row's state. [holding]: the id of the episode whose action window
 * is open. [rowStart]: the card the row starts at. [hasNext], [hasPrevious]: there is a season
 * after, before.
 */
private data class SeasonCards(
    val season: String,
    val episodes: List<EpisodeEntry>?,
    val failed: Boolean,
    val list: LazyListState,
    val holding: String?,
    val rowStart: Int,
    val hasNext: Boolean,
    val hasPrevious: Boolean,
)

@Composable
internal fun showFacts(show: ShowFacts): String {
    val years =
        when {
            show.startYear == null -> null
            show.endYear == null || show.endYear == show.startYear -> show.startYear.toString()
            else -> "${show.startYear}–${show.endYear}"
        }
    val seasons =
        show.seasonCount
            .takeIf { it > 0 }
            ?.let { pluralStringResource(Res.plurals.detail_seasons, it, it) }
    return listOfNotNull(years, seasons, show.genre, show.rating).joinToString(" · ")
}

/** "22 min", or "22 min · 13 min left" for an episode in progress. */
@Composable
internal fun episodeLength(episode: EpisodeEntry): String {
    val runtime = episode.runtime ?: return ""
    val length = minutesText(runtime.roundedMinutes())
    if (!episode.inProgress || runtime <= episode.position) return length
    val left = minutesText((runtime - episode.position).roundedMinutes())
    return "$length · ${stringResource(Res.string.detail_time_left, left)}"
}

/** Episode lengths are in minutes only: "64 min", "97 min" (boards SdOneSeason, SdNoImg). */
@Composable
internal fun minutesText(minutes: Int) = stringResource(Res.string.runtime_minutes, minutes)

/** "S4 E10 · Girl Fight"; the name alone without numbers (board SdNoImg). */
@Composable
internal fun episodeLabel(episode: EpisodeEntry): String =
    episodeLine(episode.season, episode.number, episode.name).orEmpty()

/** "10 · Girl Fight"; the name alone without a number. */
internal fun cardTitle(episode: EpisodeEntry) =
    episode.number?.let { "$it · ${episode.name}" } ?: episode.name

/**
 * Season pills: they scroll with the focus when they do not fit, and the side where pills are
 * hidden fades (board SdSeasonsMany, HandNew6), as the library tabs do. The focus enters on the
 * [open] season.
 */
@Composable
private fun PillStrip(
    open: FocusRequester?,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val scroll = rememberScrollState()
    Box(
        modifier.offset(y = (-24).bp).padding(start = 76.bp).fillMaxWidth().edgeFade(scroll),
    ) {
        Row(
            Modifier.focusProperties {
                    onEnter = {
                        if (requestedFocusDirection != FocusDirection.Enter) open?.requestFocus()
                    }
                }
                .focusGroup()
                .horizontalScroll(scroll)
                .padding(horizontal = 16.bp, vertical = 24.bp),
            horizontalArrangement = Arrangement.spacedBy(8.bp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
    }
}

/**
 * Board SdLoad: grey blocks for the header, the pills, the episodes and the cast. What the opener
 * knows ([known]: backdrop, title, facts) shows at its place instead (board SdLoadKnown); the title
 * only when [titleKnown].
 */
@Composable
private fun BoxScope.Loading(known: ShowFacts?, titleKnown: Boolean) {
    // Under the show arriving, what was known is drawn by the show itself.
    val under = LocalLeaving.current
    if (!under) Backdrop(known?.backdrop)
    val label = stringResource(Res.string.loading)
    Column(
        Modifier.offset(x = ScreenMargin, y = SHOW_HEADER_TOP.bp).semantics {
            contentDescription = label
        },
    ) {
        val facts = known?.let { showFacts(it) }.orEmpty()
        val title = known?.takeIf { titleKnown }
        if (title != null) {
            Box(if (under) Modifier.alpha(0f) else Modifier) { ShowTitle(title.name, title.logo) }
        } else {
            Placeholder(440.bp, 56.bp, Modifier.padding(top = 44.bp))
        }
        if (facts.isEmpty()) {
            Placeholder(380.bp, 16.bp, Modifier.padding(top = if (title == null) 39.bp else 17.bp))
            Placeholder(300.bp, 24.bp, Modifier.padding(top = 41.bp))
        } else {
            BasicText(
                facts,
                Modifier.padding(top = if (title == null) 32.bp else 10.bp)
                    .then(if (under) Modifier.alpha(0f) else Modifier),
                style = Type.DetailMeta,
                maxLines = 1,
            )
            Placeholder(300.bp, 24.bp, Modifier.padding(top = 34.bp))
        }
        Placeholder(90.bp, 16.bp, Modifier.padding(top = 20.bp))
        Placeholder(720.bp, 16.bp, Modifier.padding(top = 28.bp))
        Placeholder(540.bp, 16.bp, Modifier.padding(top = 18.bp))
        Placeholder(620.bp, 16.bp, Modifier.padding(top = 18.bp))
    }
    Row(
        Modifier.offset(x = 112.bp, y = PILLS_TOP.bp).height(52.bp),
        horizontalArrangement = Arrangement.spacedBy(36.bp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(5) { Placeholder(104.bp, 18.bp) }
    }
    EpisodePlaceholders(Modifier.offset(x = ScreenMargin, y = CARDS_TOP.bp))
    TitledRowPlaceholder(90, 10, Modifier.offset(x = ScreenMargin, y = 906.bp), small = true) {
        PersonCardPlaceholder()
    }
}

/**
 * Six grey episode cards; under the arriving cards, each stays until the card at its place has
 * faded in.
 */
@Composable
private fun EpisodePlaceholders(modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(20.bp)) {
        repeat(6) { LeaveAfter(AnLoad.cardDelay(it)) { EpisodeCardPlaceholder() } }
    }
}

/** [arrow] on a card at an end of a season, in place of the focus move. */
private fun Modifier.onArrow(arrow: Key, action: () -> Unit): Modifier = onKeyEvent {
    val pressed = it.type == KeyEventType.KeyDown && it.key == arrow
    if (pressed) action()
    pressed
}

private fun seasonKey(id: String) = "season:$id"

private fun episodeKey(id: String) = "episode:$id"

private const val BACK = "back"
private const val RETRY = "retrySeason"

/** Tops of the season pills and of the episode cards under them (boards Detail, SdLoad). */
private const val PILLS_TOP = 568
private const val CARDS_TOP = 644
