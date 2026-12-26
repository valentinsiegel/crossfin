package dev.naison.crossfin.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import dev.naison.crossfin.ui.PersonEntry
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.ItemImage
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.PersonCard
import dev.naison.crossfin.ui.design.ScreenMargin
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.focusClick
import dev.naison.crossfin.ui.design.focusRing
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.pressedImage
import dev.naison.crossfin.ui.design.rememberPresses
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.tsp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.detail_cast
import dev.naison.crossfin.ui.resources.detail_guests
import dev.naison.crossfin.ui.resources.player_chapter_playing
import dev.naison.crossfin.ui.resources.player_chapters
import dev.naison.crossfin.ui.resources.player_count
import kotlin.time.Duration
import org.jetbrains.compose.resources.stringResource

/*
 * The rows under the controls of the player (boards PlayerChapters, PlGuests, PlCast, TbPlayerInfo).
 */

/** A row under the controls. [height]: from its title to the title of the next row, in board px. */
internal enum class PlayerRow(val height: Int) {
    Chapters(300),
    Guests(396),
    Cast(396),
}

/** The rows of the item that plays, in their order: those that have something to show. */
internal fun playerRows(state: PlayerUiState): List<PlayerRow> =
    listOfNotNull(
        PlayerRow.Chapters.takeIf { state.chapters.isNotEmpty() },
        PlayerRow.Guests.takeIf { state.guests.isNotEmpty() },
        PlayerRow.Cast.takeIf { state.cast.isNotEmpty() },
    )

/** Top of the title of row [index] on the page of the TV's controls at rest, in board px. */
internal fun rowTop(rows: List<PlayerRow>, index: Int): Int =
    1046 + rows.take(index).sumOf { it.height }

/**
 * How far the page of the TV's controls goes up, in board px, for row [index] with the focus: the
 * row is whole, and the next one shows by the top half of its cards.
 */
internal fun rowScroll(rows: List<PlayerRow>, index: Int): Int {
    val chapters = rows[index] == PlayerRow.Chapters
    return when {
        index < rows.lastIndex ->
            rowTop(rows, index + 1) + ROW_CARDS_TOP - if (chapters) 944 else 954
        chapters -> rowTop(rows, index) - 742
        else -> rowTop(rows, index) - 664
    }
}

/** Top of the cards of a row under the top of its title, in board px. */
private const val ROW_CARDS_TOP = 54

/**
 * The [rows] of the TV under the controls, at their places on the page. Up and Down move between
 * them, Left and Right stop at the ends of each. [requesters]: one for each row, which gives the
 * focus to its card that had it last. [onFocus] tells the row with the focus, or null.
 */
@Composable
internal fun FocusedRows(
    rows: List<PlayerRow>,
    state: PlayerUiState,
    position: () -> Duration,
    actions: PlayerActions,
    requesters: List<FocusRequester>,
    onFocus: (Int?) -> Unit,
    modifier: Modifier,
) {
    Box(modifier.fillMaxSize().onFocusChanged { if (!it.hasFocus) onFocus(null) }) {
        rows.forEachIndexed { i, row ->
            val moves = Modifier.focusProperties {
                if (i > 0) up = requesters[i - 1]
                down = if (i < rows.lastIndex) requesters[i + 1] else FocusRequester.Cancel
            }
            RowOf(
                row,
                state,
                position,
                actions,
                ScreenMargin,
                Modifier.offset(y = rowTop(rows, i).bp).onFocusChanged {
                    if (it.hasFocus) onFocus(i)
                },
                Modifier.focusRequester(requesters[i]).focusProperties {
                    onExit = {
                        if (
                            requestedFocusDirection == FocusDirection.Left ||
                                requestedFocusDirection == FocusDirection.Right
                        )
                            cancelFocusChange()
                    }
                },
                moves,
            )
        }
    }
}

/**
 * [row], its title at the side [margin]. [list]: on its row of cards; [moves]: on each of its
 * cards.
 */
@Composable
internal fun RowOf(
    row: PlayerRow,
    state: PlayerUiState,
    position: () -> Duration,
    actions: PlayerActions,
    margin: Dp,
    modifier: Modifier = Modifier,
    list: Modifier = Modifier,
    moves: Modifier = Modifier,
) {
    when (row) {
        PlayerRow.Chapters ->
            ChaptersRow(
                state.chapters,
                position,
                actions::chooseChapter,
                margin,
                modifier,
                list,
                moves,
            )
        PlayerRow.Guests ->
            PeopleRow(
                stringResource(Res.string.detail_guests),
                state.guests,
                margin,
                modifier,
                list,
                moves,
            )
        PlayerRow.Cast ->
            PeopleRow(
                stringResource(Res.string.detail_cast),
                state.cast,
                margin,
                modifier,
                list,
                moves,
            )
    }
}

/**
 * Board PlayerChapters: "Chapters" and "11 of 27", then the chapter cards. Focus comes in on the
 * chapter playing, which starts the row.
 */
@Composable
private fun ChaptersRow(
    chapters: List<ChapterOption>,
    position: () -> Duration,
    onChoose: (Duration) -> Unit,
    margin: Dp,
    modifier: Modifier,
    list: Modifier,
    moves: Modifier,
) {
    // -1: the position is before the first chapter.
    val playing by
        remember(chapters) { derivedStateOf { chapters.indexOfLast { it.start <= position() } } }
    // The chapter playing when the row shows, else the first one: the row starts with it and the
    // focus comes in on it.
    val start = remember { playing.coerceAtLeast(0) }
    var focusedIndex by remember { mutableIntStateOf(start) }
    val first = remember { FocusRequester() }
    CardsRow(
        stringResource(Res.string.player_chapters),
        stringResource(Res.string.player_count, focusedIndex + 1, chapters.size),
        margin,
        first,
        modifier,
        list,
        rememberLazyListState(initialFirstVisibleItemIndex = start),
    ) {
        itemsIndexed(chapters, key = { i, _ -> i }) { i, chapter ->
            ChapterCard(
                chapter,
                playing = i == playing,
                onClick = { onChoose(chapter.start) },
                modifier =
                    moves
                        .then(if (i == start) Modifier.focusRequester(first) else Modifier)
                        .onFocusChanged { if (it.isFocused) focusedIndex = i },
            )
        }
    }
}

/**
 * The guests of the episode or the cast, with their count: the cards of the detail screens. They
 * take the focus and open nothing (boards PlGuests, PlCast).
 */
@Composable
private fun PeopleRow(
    title: String,
    people: List<PersonEntry>,
    margin: Dp,
    modifier: Modifier,
    list: Modifier,
    moves: Modifier,
) {
    val first = remember { FocusRequester() }
    CardsRow(title, people.size.toString(), margin, first, modifier, list) {
        // A person can appear twice (two roles): the position makes the key.
        itemsIndexed(people, key = { i, _ -> i }) { i, person ->
            PersonCard(
                person.name,
                person.role,
                person.image,
                onClick = null,
                modifier = if (i == 0) moves.focusRequester(first) else moves,
            )
        }
    }
}

/** [title] and [count], then the [cards] of the row; the focus comes in on [first]. */
@Composable
private fun CardsRow(
    title: String,
    count: String,
    margin: Dp,
    first: FocusRequester,
    modifier: Modifier,
    list: Modifier,
    state: LazyListState = rememberLazyListState(),
    cards: LazyListScope.() -> Unit,
) {
    val touch = LocalTouch.current
    Column(modifier) {
        Row(Modifier.padding(start = margin)) {
            BasicText(
                title,
                Modifier.alignByBaseline(),
                style =
                    if (touch) Type.MenuTitle.copy(fontSize = 20.tsp, lineHeight = 26.tsp)
                    else Type.MenuTitle,
            )
            BasicText(
                count,
                Modifier.alignByBaseline().padding(start = if (touch) 12.tdp else 14.bp),
                style = Type.MenuDetail.copy(color = Colors.TextSecondary),
            )
        }
        // On the TV the row starts with its first card and the ones before it stay hidden, as the
        // chapters before the one playing: only the focus ring has room. A finger scrolls the row
        // over the whole width.
        val edge = if (touch) margin else 16.bp
        LazyRow(
            list
                .focusRestorer(first)
                .focusGroup()
                .padding(start = margin - edge, top = if (touch) 11.tdp else 20.bp),
            state = state,
            contentPadding = PaddingValues(start = edge, end = margin),
            horizontalArrangement = Arrangement.spacedBy(20.bp),
            content = cards,
        )
    }
}

@Composable
private fun ChapterCard(
    chapter: ChapterOption,
    playing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val presses = rememberPresses()
    val touch = LocalTouch.current
    Column(
        modifier
            .focusClick(onClick, { focused = it }, enlarge = 1.06f, presses = presses)
            .semantics(mergeDescendants = true) { role = Role.Button }
            .width(256.bp),
        verticalArrangement = Arrangement.spacedBy(if (touch) 10.bp else 4.bp),
    ) {
        Box(
            Modifier.size(256.bp, 144.bp)
                .pressedImage(presses, Corners.Card)
                .focusRing(focused, Corners.Card, ring = 6.bp)
                .background(Colors.ImageBox, Corners.Card)
                .then(
                    // Else its box is lost in a dark scene.
                    if (chapter.image == null && !focused)
                        Modifier.border(2.bp, Colors.ChapterOutline, Corners.Card)
                    else Modifier,
                ),
        ) {
            ItemImage(
                chapter.image,
                ImageKind.Episode,
                // The ring's room, which a tablet has not.
                Modifier.fillMaxSize().padding(if (touch) 0.bp else 3.bp),
                shape = if (touch) Corners.Card else Corners.Image,
            )
        }
        Column(
            Modifier.padding(horizontal = if (touch) 0.bp else 4.bp),
            verticalArrangement = Arrangement.spacedBy(2.bp),
        ) {
            BasicText(
                chapter.name.orEmpty(),
                style = Type.ChapterName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val time = positionText(chapter.start)
            BasicText(
                if (playing) stringResource(Res.string.player_chapter_playing, time) else time,
                style = Type.ChapterTime,
                maxLines = 1,
            )
        }
    }
}

/**
 * While [scrolled], what scrolls does not show behind the titles at the top of the player: nothing
 * above [top], then it fades in over [length] (board PlCast).
 */
internal fun Modifier.fadedUnderTitles(top: Dp, length: Dp, scrolled: () -> Boolean): Modifier =
    graphicsLayer {
        compositingStrategy =
            if (scrolled()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        if (scrolled())
            drawRect(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black),
                    top.toPx(),
                    (top + length).toPx(),
                ),
                blendMode = BlendMode.DstIn,
            )
    }
