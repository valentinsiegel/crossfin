package dev.naison.crossfin.ui.show

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.Backdrop
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.CardProgress
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.ItemImage
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.LocalDisplay
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.OutlinedIconButton
import dev.naison.crossfin.ui.design.Pill
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.TouchCorners
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.WATCHED_ALPHA
import dev.naison.crossfin.ui.design.WatchedBadge
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.placeholderFill
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.pressedImage
import dev.naison.crossfin.ui.design.rememberPresses
import dev.naison.crossfin.ui.design.roundedMinutes
import dev.naison.crossfin.ui.design.selectedOutline
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.touchHeaderTop
import dev.naison.crossfin.ui.design.touchMargin
import dev.naison.crossfin.ui.detail.PHONE_HEADER_TOP
import dev.naison.crossfin.ui.detail.PhoneBackdrop
import dev.naison.crossfin.ui.detail.TouchHeaderLoading
import dev.naison.crossfin.ui.detail.TouchPortraitBackdrop
import dev.naison.crossfin.ui.detail.TouchTitle
import dev.naison.crossfin.ui.detail.peopleRow
import dev.naison.crossfin.ui.detail.touchPortraitImage
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.detail_cast
import dev.naison.crossfin.ui.resources.detail_time_left
import dev.naison.crossfin.ui.resources.play
import dev.naison.crossfin.ui.resources.play_episode
import dev.naison.crossfin.ui.resources.resume_at
import dev.naison.crossfin.ui.resources.resume_episode
import dev.naison.crossfin.ui.resources.season_episode
import dev.naison.crossfin.ui.resources.start_over
import org.jetbrains.compose.resources.stringResource

/**
 * Show detail on a phone or a tablet (boards TbLShow, TbPShow). The whole page scrolls: the header,
 * the season pills, the episodes of the open season as a list, then Cast. The header describes the
 * show and names the episode to play ([ShowUiState.next]) with its buttons: "Resume S4 E10" and
 * "Start over" when it is in progress, else "Play S4 E11" alone. A tap on a line plays that
 * episode; touch and hold opens its action window. A tap on a pill opens its season.
 *
 * Left out, as they follow the focus of the TV: the header of the focused episode, the guests of
 * the focused episode, the row that starts one card before the episode to open on. On a phone
 * (PhShow1): the same in one column, smaller, "Start over" as an icon.
 */
@Composable
internal fun TouchShow(state: ShowUiState, arrival: Arrival, actions: ShowActions) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val portrait = maxHeight > maxWidth
        val width = maxWidth
        val show = state.show
        // What the opener knew shows while the show loads (board SdLoadKnown).
        val loading = remember { arrayOf<ShowUiState?>(null) }
        if (show == null) loading[0] = state
        Loadable(
            arrival,
            show != null,
            Modifier.fillMaxSize(),
            placeholder = {
                val known = loading[0]?.known
                HeaderFrame(known?.backdrop, portrait, width) {
                    TouchHeaderLoading(
                        portrait,
                        known
                            ?.takeIf { loading[0]?.titleKnown == true }
                            ?.let { { TouchTitle(it.name, it.logo, portrait) } },
                        known?.let { showFacts(it) },
                    )
                }
            },
        ) {
            if (show != null) Loaded(show, state, portrait, width, arrival, actions)
        }
        TopBar(onBack = actions::back)
    }
}

@Composable
private fun Loaded(
    show: ShowFacts,
    state: ShowUiState,
    portrait: Boolean,
    width: Dp,
    arrival: Arrival,
    actions: ShowActions,
) {
    val margin = touchMargin(portrait)
    val pills = state.seasons.size > 1
    val episodes = state.episodes
    LazyColumn(
        Modifier.fillMaxSize().arrive(arrival),
        contentPadding = PaddingValues(bottom = 24.tdp),
    ) {
        // One item down to the first line: the picture is drawn in it and goes with it.
        item("header") {
            HeaderFrame(show.backdrop, portrait, width, belowImage = !pills) {
                Header(show, state.next, portrait, actions)
            }
            if (pills) Pills(state.seasons, state.season, margin, actions)
        }
        when {
            state.seasonFailed ->
                item("failed") {
                    SeasonError(actions::retrySeason, Modifier, Modifier, margin = margin)
                }
            episodes == null -> items(4) { LinePlaceholder(margin) }
            else ->
                items(episodes, { it.id }) { episode ->
                    EpisodeLine(episode, state.holding?.id == episode.id, margin, actions)
                }
        }
        if (state.cast.isNotEmpty())
            item("cast") {
                Box(Modifier.padding(top = 10.tdp)) {
                    peopleRow(
                            "cast",
                            stringResource(Res.string.detail_cast),
                            state.cast,
                            false,
                            arrival,
                            rememberFocusMemory(),
                            actions::openPerson,
                        )
                        .content(Modifier)
                }
            }
    }
}

/**
 * The picture and, on it, the header's [content]. Landscape: the TV's backdrop, 853 × 480 dp at the
 * top right, and the texts 507 dp wide from 96 dp; the season pills start at 392 dp, or the list at
 * 450 dp when there is no pill ([belowImage]). Portrait: the picture over the width, the texts from
 * 120 dp above its bottom.
 */
@Composable
private fun HeaderFrame(
    backdrop: String?,
    portrait: Boolean,
    width: Dp,
    belowImage: Boolean = false,
    content: @Composable () -> Unit,
) {
    val margin = touchMargin(portrait)
    if (LocalPhone.current) {
        Box(Modifier.fillMaxWidth()) {
            PhoneBackdrop(backdrop)
            Box(
                Modifier.padding(
                    start = margin,
                    top = PHONE_HEADER_TOP,
                    end = margin,
                    bottom = 18.tdp,
                ),
            ) {
                content()
            }
        }
    } else if (portrait) {
        Box(Modifier.fillMaxWidth()) {
            TouchPortraitBackdrop(backdrop, width)
            Box(
                Modifier.padding(
                        start = margin,
                        top = touchPortraitImage(width) - 120.tdp,
                        end = margin,
                        bottom = 24.tdp,
                    )
                    .widthIn(max = 640.tdp),
            ) {
                content()
            }
        }
    } else {
        val top = touchHeaderTop(portrait)
        Box(Modifier.fillMaxWidth().heightIn(min = top + if (belowImage) 354.tdp else 296.tdp)) {
            // The TV's picture is higher than the header: it is drawn under the pills and the top
            // of the list.
            Box(Modifier.matchParentSize()) { Backdrop(backdrop) }
            Box(
                Modifier.padding(start = margin, top = top, end = margin, bottom = 24.tdp)
                    .widthIn(max = 507.tdp),
            ) {
                content()
            }
        }
    }
}

/**
 * Title, show facts, the show's summary (2 lines, 3 in [portrait]), then the episode to play: "S4
 * E10 · Girl Fight · 13 min left" and its buttons.
 */
@Composable
private fun Header(
    show: ShowFacts,
    next: EpisodeEntry?,
    portrait: Boolean,
    actions: ShowActions,
) {
    val phone = LocalPhone.current
    val meta = if (phone) Type.DetailMeta.sized(13, 20) else Type.DetailMeta
    Column {
        TouchTitle(show.name, show.logo, portrait)
        BasicText(
            showFacts(show),
            Modifier.padding(top = 10.tdp),
            style = meta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (show.overview != null)
            BasicText(
                show.overview,
                Modifier.padding(top = if (phone) 10.tdp else 12.tdp),
                style = if (phone) Type.DetailSummary.sized(14, 20) else Type.DetailSummary,
                maxLines = if (portrait) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )
        if (next == null) return@Column
        val label = episodeLabel(next)
        val after = nextLine(next)
        BasicText(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Colors.Text, fontWeight = FontWeight.SemiBold)) {
                    append(label)
                }
                if (after.isNotEmpty()) append(" · $after")
            },
            Modifier.padding(top = if (phone) 12.tdp else 14.tdp),
            style = meta,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // "S4 E10"; an episode without numbers has the plain "Play" and "Resume at 9:14".
        val code =
            if (next.season != null && next.number != null)
                stringResource(Res.string.season_episode, next.season, next.number)
            else null
        Row(
            Modifier.padding(top = if (phone) 12.tdp else 16.tdp),
            horizontalArrangement = Arrangement.spacedBy(if (phone) 10.tdp else 12.tdp),
        ) {
            Button(
                when {
                    next.inProgress && code != null ->
                        stringResource(Res.string.resume_episode, code)
                    next.inProgress ->
                        stringResource(Res.string.resume_at, positionText(next.position))
                    code != null -> stringResource(Res.string.play_episode, code)
                    else -> stringResource(Res.string.play)
                },
                { actions.play(next) },
                if (phone) Modifier.weight(1f) else Modifier,
                icon = Icons.Play,
                size = ButtonSize.TouchDetail,
                primary = true,
            )
            val startOver = { actions.apply(next, EpisodeAction.StartOver) }
            if (next.inProgress && phone)
                OutlinedIconButton(
                    Icons.StartOver,
                    stringResource(Res.string.start_over),
                    startOver,
                )
            else if (next.inProgress)
                Button(
                    stringResource(Res.string.start_over),
                    startOver,
                    icon = Icons.StartOver,
                    size = ButtonSize.TouchDetail,
                )
        }
    }
}

/** After the name of the episode to play: "13 min left" when in progress, else its length. */
@Composable
private fun nextLine(episode: EpisodeEntry): String {
    val runtime = episode.runtime ?: return ""
    if (!episode.inProgress || runtime <= episode.position)
        return minutesText(runtime.roundedMinutes())
    return stringResource(
        Res.string.detail_time_left,
        minutesText((runtime - episode.position).roundedMinutes()),
    )
}

/**
 * Season pills, 44 dp high: the open one has the selected outline; they scroll sideways when they
 * do not fit.
 */
@Composable
private fun Pills(seasons: List<SeasonPill>, open: Int, margin: Dp, actions: ShowActions) {
    val phone = LocalPhone.current
    LazyRow(
        Modifier.fillMaxWidth().padding(bottom = if (phone) 10.tdp else 14.tdp),
        // When they do not all fit, the row starts at the open one.
        state = rememberLazyListState(open),
        contentPadding = PaddingValues(horizontal = margin - 4.tdp),
        horizontalArrangement = Arrangement.spacedBy(if (phone) 2.tdp else 4.tdp),
    ) {
        itemsIndexed(seasons, { _, it -> it.id }) { i, season ->
            Pill(season.name, i == open, { actions.openSeason(i) })
        }
    }
}

/**
 * One episode of the list: its picture of 160 × 90 dp (dimmed with the check mark when watched,
 * with its bar when in progress), then "10 · Girl Fight", "22 min · 13 min left" and its summary on
 * 2 lines. [held]: its action window is open; the picture has the selected outline, as on the TV.
 * On a phone the picture is 128 × 72 dp and the texts start at its top.
 */
@Composable
private fun EpisodeLine(
    episode: EpisodeEntry,
    held: Boolean,
    margin: Dp,
    actions: ShowActions,
) {
    val presses = rememberPresses()
    val phone = LocalPhone.current
    Row(
        // The line starts at its picture, which shows the ripple.
        Modifier.padding(horizontal = margin)
            .tap(presses = presses, onLongClick = { actions.hold(episode) }) {
                actions.play(episode)
            }
            .semantics(mergeDescendants = true) { role = Role.Button }
            .fillMaxWidth()
            .padding(bottom = if (phone) 14.tdp else 18.tdp),
        horizontalArrangement = Arrangement.spacedBy(if (phone) 12.tdp else 16.tdp),
        verticalAlignment = if (phone) Alignment.Top else Alignment.CenterVertically,
    ) {
        Box(
            Modifier.lineImage()
                .pressedImage(presses, TouchCorners.Card)
                .selectedOutline(held, TouchCorners.Card),
        ) {
            ItemImage(
                episode.image,
                ImageKind.Episode,
                Modifier.fillMaxSize(),
                alpha = if (episode.watched) WATCHED_ALPHA else 1f,
                shape = TouchCorners.Card,
            )
            val progress = episode.progress
            if (progress != null)
                CardProgress(
                    progress,
                    Modifier.align(Alignment.BottomCenter).padding(8.tdp),
                    track = Colors.EpisodeTrack,
                    roundFill = false,
                )
            if (episode.watched && LocalDisplay.current.watchedBadges)
                WatchedBadge(Modifier.align(Alignment.TopEnd))
        }
        val meta = if (phone) Type.DetailMeta.sized(13, 18) else Type.DetailMeta
        Column(Modifier.weight(1f)) {
            BasicText(
                cardTitle(episode),
                style = if (phone) Type.CardTitleLarge.sized(15, 20) else Type.CardTitleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val length = episodeLength(episode)
            if (length.isNotEmpty()) BasicText(length, style = meta, maxLines = 1)
            if (episode.overview != null)
                BasicText(
                    episode.overview,
                    Modifier.padding(top = if (phone) 0.tdp else 4.tdp),
                    style = meta,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
        }
    }
}

/** The box of the picture of an episode line. */
@Composable
private fun Modifier.lineImage() =
    if (LocalPhone.current) size(128.tdp, 72.tdp) else size(160.tdp, 90.tdp)

/** Grey blocks in place of an episode line while its season loads. */
@Composable
private fun LinePlaceholder(margin: Dp) {
    Row(
        Modifier.padding(start = margin, end = margin, bottom = 18.tdp),
        horizontalArrangement = Arrangement.spacedBy(16.tdp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.lineImage().placeholderFill(TouchCorners.Card))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.tdp)) {
            Placeholder(if (LocalPhone.current) 140.tdp else 200.tdp, 12.tdp)
            Placeholder(60.tdp, 10.tdp)
            Placeholder(420.tdp, 10.tdp)
        }
    }
}
