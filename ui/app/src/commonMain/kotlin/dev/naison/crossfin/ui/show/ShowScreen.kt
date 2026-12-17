package dev.naison.crossfin.ui.show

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.BarTitle
import dev.naison.crossfin.ui.design.DetailBackdrop
import dev.naison.crossfin.ui.design.EpisodeActionsWindow
import dev.naison.crossfin.ui.design.EpisodeCard
import dev.naison.crossfin.ui.design.EpisodeCardPlaceholder
import dev.naison.crossfin.ui.design.EpisodeState
import dev.naison.crossfin.ui.design.PersonCard
import dev.naison.crossfin.ui.design.PersonCardPlaceholder
import dev.naison.crossfin.ui.design.Pill
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.RowStack
import dev.naison.crossfin.ui.design.SHOW_HEADER_TOP
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.ShowTitle
import dev.naison.crossfin.ui.design.TimeFormat
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastHost
import dev.naison.crossfin.ui.design.ToastState
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.detail_cast
import dev.naison.crossfin.ui.resources.detail_guests
import dev.naison.crossfin.ui.resources.detail_seasons
import dev.naison.crossfin.ui.resources.detail_time_left
import dev.naison.crossfin.ui.resources.loading
import dev.naison.crossfin.ui.resources.runtime_minutes
import dev.naison.crossfin.ui.resources.season_episode
import dev.naison.crossfin.ui.resources.toast_cant_mark_unwatched
import dev.naison.crossfin.ui.resources.toast_cant_mark_watched
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.ceil

/**
 * Show detail (boards Detail, SdEpisode, SdSeason, SdPillFocus, SdPillOpen, SdSeasonsMany,
 * SdHoldProg, SdHoldNew, SdHoldSeen, SdOneSeason, SdNoImg, SdLoad, DetailCast, DetailGuests). The
 * header shows the focused episode. With the focus on Cast or the guests, the header goes and the
 * title moves beside Back (boards DetailCast, DetailGuests).
 */
@Composable
fun ShowScreen(state: ShowUiState, actions: ShowActions, focus: FocusMemory = rememberFocusMemory("")) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = state.holding != null, onBackCompleted = actions::closeWindow)
    val toasts = remember { ToastState() }
    val watchedTitle = stringResource(Res.string.toast_cant_mark_watched)
    val unwatchedTitle = stringResource(Res.string.toast_cant_mark_unwatched)
    val toastText = stringResource(Res.string.toast_server_no_answer)
    LaunchedEffect(state.toast) {
        val toast = state.toast ?: return@LaunchedEffect
        toasts.show(ToastData(if (toast == ShowToast.CantMarkWatched) watchedTitle else unwatchedTitle, toastText))
        actions.toastShown()
    }
    Box(Modifier.fillMaxSize()) {
        val show = state.show
        when {
            state.unreachable -> ServerError(actions::retry, actions::back)
            show == null -> {
                Loading()
                TopBar(TimeFormat.System, onBack = actions::back)
            }
            else -> Loaded(show, state, actions, focus)
        }
        val holding = state.holding
        if (holding != null) {
            EpisodeActionsWindow(
                episodeLabel(holding),
                when {
                    holding.inProgress -> EpisodeState.InProgress
                    holding.played -> EpisodeState.Watched
                    else -> EpisodeState.NotWatched
                },
                { actions.apply(holding, it) },
                resumeAt = positionText(holding.position),
            )
        }
        ToastHost(toasts)
    }
}

@Composable
private fun Loaded(show: ShowFacts, state: ShowUiState, actions: ShowActions, focus: FocusMemory) {
    // The focus is in the rows under the episodes (Cast, guests): [lowerRow] is the one with it.
    var lower by remember { mutableStateOf(false) }
    var lowerRow by remember { mutableIntStateOf(0) }
    val pills = state.seasons.size > 1
    val cardsTop = when {
        pills -> if (lower) 216 else 644
        else -> if (lower) 134 else 572
    }
    val rowsTop = cardsTop + if (lower) 284 else 262
    val selectedPill = state.seasons.getOrNull(state.season)?.takeIf { pills }?.let { focus.requester(seasonKey(it.id)) }
    val episodesRow = remember { FocusRequester() }
    val list = rememberLazyListState()
    val lowerRows = lowerRows(state, actions, focus)
    Box(Modifier.fillMaxSize()) {
        if (!lower) {
            DetailBackdrop(show.backdrop)
            Header(show, state.current)
        }
        if (pills) {
            // Focus properties go on each element: a group's own do not apply to its children.
            val down = Modifier.focusProperties { state.rowFocus?.let { down = focus.requester(episodeKey(it)) } }
            PillStrip(Modifier.offset(y = (if (lower) 134 else 568).bp)) {
                state.seasons.forEachIndexed { i, season ->
                    Pill(season.name, i == state.season, { actions.openSeason(i) }, down.focusMemory(focus, seasonKey(season.id)))
                }
            }
        }
        Episodes(
            state,
            list,
            actions,
            focus,
            Modifier.offset(y = cardsTop.bp).focusRequester(episodesRow),
            Modifier.focusProperties {
                if (selectedPill != null) up = selectedPill
                if (lowerRows.isNotEmpty()) down = lowerRows.first().requester
            },
        )
        if (lowerRows.isNotEmpty()) {
            Box(
                Modifier.fillMaxSize().padding(top = (rowsTop - CLIP_ROOM).bp).clipToBounds().onFocusChanged { lower = it.hasFocus },
            ) {
                RowStack(if (lower) lowerRow else 0, 36.bp, Modifier.padding(top = CLIP_ROOM.bp)) {
                    lowerRows.forEachIndexed { i, row ->
                        val above = if (i == 0) episodesRow else lowerRows[i - 1].requester
                        val below = lowerRows.getOrNull(i + 1)?.requester
                        Box(Modifier.focusRequester(row.requester).onFocusChanged { if (it.hasFocus) lowerRow = i }) {
                            row.content(
                                !lower,
                                Modifier.focusProperties {
                                    up = above
                                    if (below != null) down = below
                                },
                            )
                        }
                    }
                }
            }
        }
        TopBar(TimeFormat.System, onBack = actions::back)
        if (lower) BarTitle(show.name)
    }
    // Opening: the episode to open on, its row starting one card before it. Coming back: the element
    // that had the focus. After OK on a season: its row moves, the focus stays on the pill.
    val shownStart = rememberSaveable { mutableStateOf("") }
    val episodes = state.episodes
    LaunchedEffect(state.season, state.rowStart, episodes != null) {
        if (episodes == null) return@LaunchedEffect
        val start = "${state.season}:${state.rowStart}"
        if (shownStart.value != start) {
            val first = shownStart.value.isEmpty()
            shownStart.value = start
            list.scrollToItem(state.rowStart)
            if (first && focus.key.isEmpty()) {
                state.current?.let { focus.focus(episodeKey(it.id)) }
                return@LaunchedEffect
            }
        }
        if (focus.key.isNotEmpty() && state.holding == null) focus.focus()
    }
    LaunchedEffect(state.holding) {
        if (state.holding == null && focus.key.isNotEmpty()) focus.focus()
    }
}

/** A row under the episodes, with the focus requester that brings the focus back to it. */
private class LowerRow(val requester: FocusRequester, val content: @Composable (small: Boolean, moves: Modifier) -> Unit)

@Composable
private fun lowerRows(state: ShowUiState, actions: ShowActions, focus: FocusMemory): List<LowerRow> {
    val rows = mutableListOf<LowerRow>()
    val castTitle = stringResource(Res.string.detail_cast)
    val guestsTitle = stringResource(Res.string.detail_guests)
    val cast = remember { FocusRequester() }
    val guests = remember { FocusRequester() }
    if (state.cast.isNotEmpty()) rows += LowerRow(cast) { small, moves -> People(castTitle, "cast", state.cast, small, moves, actions, focus) }
    val guestList = state.current?.guests.orEmpty()
    if (guestList.isNotEmpty()) rows += LowerRow(guests) { small, moves -> People(guestsTitle, "guest", guestList, small, moves, actions, focus) }
    return rows
}

/** "Cast" and "Guests in this episode": 28 px titles under the header, 34 px once scrolled (board DetailCast). */
@Composable
private fun People(title: String, prefix: String, people: List<PersonEntry>, small: Boolean, moves: Modifier, actions: ShowActions, focus: FocusMemory) {
    // A person can appear twice (two roles): the position makes the key.
    TitledRow(title, people.withIndex().toList(), { it.index }, small = small) { (i, person) ->
        PersonCard(person.name, person.role, person.image, { actions.openPerson(person) }, moves.focusMemory(focus, "$prefix:$i:${person.personId}"))
    }
}

@Composable
private fun Episodes(state: ShowUiState, list: LazyListState, actions: ShowActions, focus: FocusMemory, modifier: Modifier, moves: Modifier) {
    val episodes = state.episodes
    if (episodes == null) {
        Row(modifier.padding(start = 96.bp), horizontalArrangement = Arrangement.spacedBy(20.bp)) {
            repeat(6) { EpisodeCardPlaceholder() }
        }
        return
    }
    LazyRow(
        modifier.focusRestorer(),
        state = list,
        contentPadding = PaddingValues(horizontal = 96.bp),
        horizontalArrangement = Arrangement.spacedBy(20.bp),
    ) {
        items(episodes, { it.id }) { episode ->
            EpisodeCard(
                cardTitle(episode),
                episode.runtime?.let { minutesText(it.inWholeMinutes.toInt()) },
                episode.image,
                { actions.play(episode) },
                moves.focusMemory(focus, episodeKey(episode.id)).onFocusChanged { if (it.isFocused) actions.focusEpisode(episode) },
                progress = episode.progress,
                watched = episode.played,
                selected = state.holding?.id == episode.id,
                onLongClick = { actions.hold(episode) },
            )
        }
    }
}

/**
 * The header: title, show facts, then the episode: "S4 E10 · Girl Fight", its length (and what is
 * left when in progress), its summary on 3 lines at most. No button (HandNew4).
 */
@Composable
private fun Header(show: ShowFacts, episode: EpisodeEntry?) {
    Column(Modifier.offset(x = 96.bp, y = SHOW_HEADER_TOP.bp).width(760.bp)) {
        ShowTitle(show.name, show.logo)
        BasicText(showFacts(show), Modifier.padding(top = 10.bp), style = Type.DetailMeta, maxLines = 1)
        if (episode == null) return@Column
        BasicText(episodeLabel(episode), Modifier.padding(top = 26.bp), style = Type.DetailEpisode, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val length = episodeLength(episode)
        if (length.isNotEmpty()) BasicText(length, Modifier.padding(top = 4.bp), style = Type.DetailMeta, maxLines = 1)
        if (episode.overview != null) {
            BasicText(episode.overview, Modifier.padding(top = 12.bp), style = Type.DetailSummary, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun showFacts(show: ShowFacts): String {
    val years = when {
        show.startYear == null -> null
        show.endYear == null || show.endYear == show.startYear -> show.startYear.toString()
        else -> "${show.startYear}–${show.endYear}"
    }
    val seasons = show.seasonCount.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.detail_seasons, it, it) }
    return listOfNotNull(years, seasons, show.genre, show.rating).joinToString(" · ")
}

/** "22 min", or "22 min · 13 min left" for an episode in progress. */
@Composable
private fun episodeLength(episode: EpisodeEntry): String {
    val runtime = episode.runtime ?: return ""
    val length = minutesText(runtime.inWholeMinutes.toInt())
    if (!episode.inProgress || runtime <= episode.position) return length
    val left = minutesText(ceil((runtime - episode.position).inWholeSeconds / 60.0).toInt())
    return "$length · ${stringResource(Res.string.detail_time_left, left)}"
}

/** Episode lengths are in minutes only: "64 min", "97 min" (boards SdOneSeason, SdNoImg). */
@Composable
private fun minutesText(minutes: Int) = stringResource(Res.string.runtime_minutes, minutes)

/** "S4 E10 · Girl Fight"; the name alone without numbers (board SdNoImg). */
@Composable
private fun episodeLabel(episode: EpisodeEntry): String {
    if (episode.season == null || episode.number == null) return episode.name
    return "${stringResource(Res.string.season_episode, episode.season, episode.number)} · ${episode.name}"
}

/** "10 · Girl Fight"; the name alone without a number. */
private fun cardTitle(episode: EpisodeEntry) = episode.number?.let { "$it · ${episode.name}" } ?: episode.name

/**
 * Season pills: they scroll with the focus when they do not fit, and the side where pills are
 * hidden fades (board SdSeasonsMany, HandNew6), as the library tabs do.
 */
@Composable
private fun PillStrip(modifier: Modifier, content: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    Box(
        modifier
            .offset(x = 76.bp, y = (-24).bp)
            .fillMaxWidth()
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                val fade = size.width * PILL_FADE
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
            content()
        }
    }
}

/** Board SdLoad: grey blocks for the header, the pills, the episodes and the cast. */
@Composable
private fun BoxScope.Loading() {
    DetailBackdrop(null)
    val label = stringResource(Res.string.loading)
    Column(Modifier.offset(x = 96.bp, y = SHOW_HEADER_TOP.bp).semantics { contentDescription = label }) {
        Placeholder(440.bp, 56.bp, Modifier.padding(top = 12.bp))
        Placeholder(380.bp, 16.bp, Modifier.padding(top = 28.bp))
        Placeholder(300.bp, 24.bp, Modifier.padding(top = 36.bp))
        Placeholder(90.bp, 16.bp, Modifier.padding(top = 16.bp))
        Placeholder(720.bp, 16.bp, Modifier.padding(top = 24.bp))
        Placeholder(540.bp, 16.bp, Modifier.padding(top = 18.bp))
        Placeholder(620.bp, 16.bp, Modifier.padding(top = 18.bp))
    }
    Row(
        Modifier.offset(x = 112.bp, y = 568.bp).height(52.bp),
        horizontalArrangement = Arrangement.spacedBy(36.bp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(5) { Placeholder(104.bp, 18.bp) }
    }
    Row(Modifier.offset(x = 96.bp, y = 644.bp), horizontalArrangement = Arrangement.spacedBy(20.bp)) {
        repeat(6) { EpisodeCardPlaceholder() }
    }
    Column(Modifier.offset(x = 96.bp, y = 906.bp), verticalArrangement = Arrangement.spacedBy(12.bp)) {
        Box(Modifier.height(36.bp), contentAlignment = Alignment.CenterStart) { Placeholder(90.bp, 22.bp) }
        Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) { repeat(10) { PersonCardPlaceholder() } }
    }
}

private fun seasonKey(id: String) = "season:$id"

private fun episodeKey(id: String) = "episode:$id"

/** Room above the rows under the episodes for the focus ring of their cards; the glow is cut. */
private const val CLIP_ROOM = 30

/** Share of the pill strip that fades at a hidden edge: 9 % (board SdSeasonsMany). */
private const val PILL_FADE = 0.09f
