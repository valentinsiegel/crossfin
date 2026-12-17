package dev.naison.crossfin.ui.person

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.BarTitle
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.EpisodeCard
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.Portrait
import dev.naison.crossfin.ui.design.PosterCard
import dev.naison.crossfin.ui.design.PosterCardPlaceholder
import dev.naison.crossfin.ui.design.RowStack
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TimeFormat
import dev.naison.crossfin.ui.design.TitledRow
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.loading
import dev.naison.crossfin.ui.resources.months
import dev.naison.crossfin.ui.resources.person_born
import dev.naison.crossfin.ui.resources.person_date
import dev.naison.crossfin.ui.resources.role_director
import dev.naison.crossfin.ui.resources.role_writer
import dev.naison.crossfin.ui.resources.search_episodes
import dev.naison.crossfin.ui.resources.search_films
import dev.naison.crossfin.ui.resources.search_shows
import dev.naison.crossfin.ui.resources.season_episode
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/**
 * Cast detail (boards Person, PersonDown, CaDirector, CaLoad, CaNoImg). The focus starts on the
 * first card. With the focus on a lower row, the header goes, the name moves beside Back and that
 * row comes to the top (board PersonDown).
 */
@Composable
fun PersonScreen(state: PersonUiState, actions: PersonActions, focus: FocusMemory = rememberFocusMemory("")) {
    Box(Modifier.fillMaxSize()) {
        val person = state.person
        when {
            state.unreachable -> ServerError(actions::retry, actions::back)
            person == null -> {
                Loading()
                TopBar(TimeFormat.System, onBack = actions::back)
            }
            else -> Loaded(person, actions, focus)
        }
    }
    val person = state.person
    LaunchedEffect(person != null) {
        if (person == null) return@LaunchedEffect
        val first = person.rows.firstOrNull()?.let { (row, cards) -> cardKey(row, 0, cards.first()) }
        if (!focus.focus() && first != null) focus.focus(first)
    }
}

@Composable
private fun Loaded(person: PersonDetail, actions: PersonActions, focus: FocusMemory) {
    var rowsFocused by remember { mutableStateOf(false) }
    var row by remember { mutableIntStateOf(0) }
    val scrolled = rowsFocused && row > 0
    val requesters = remember(person.rows.size) { List(person.rows.size) { FocusRequester() } }
    Box(Modifier.fillMaxSize()) {
        if (!scrolled) Header(person)
        val top = if (scrolled) 134 else 540
        Box(Modifier.fillMaxSize().padding(top = (top - CLIP_ROOM).bp).clipToBounds().onFocusChanged { rowsFocused = it.hasFocus }) {
            RowStack(if (scrolled) row else 0, 36.bp, Modifier.padding(top = CLIP_ROOM.bp)) {
                person.rows.forEachIndexed { i, (kind, cards) ->
                    // Focus properties go on each card: a group's own do not apply to its children.
                    val moves = Modifier.focusProperties {
                        if (i > 0) up = requesters[i - 1]
                        requesters.getOrNull(i + 1)?.let { down = it }
                    }
                    Box(Modifier.focusRequester(requesters[i]).onFocusChanged { if (it.hasFocus) row = i }) {
                        CreditRow(kind, cards, moves, actions, focus)
                    }
                }
            }
        }
        TopBar(TimeFormat.System, onBack = actions::back)
        if (scrolled) BarTitle(person.name)
    }
}

/** Photo at the left; name, "Born 22 July 1960 · Bogotá, Colombia" and the biography on 5 lines at most. */
@Composable
private fun Header(person: PersonDetail) {
    Portrait(person.image, Modifier.offset(x = 96.bp, y = 134.bp))
    Column(Modifier.offset(x = 368.bp, y = 134.bp).width(980.bp)) {
        // No rule for a long name: two lines, then "…".
        BasicText(person.name, style = Type.DetailTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
        val facts = listOfNotNull(person.born?.let { stringResource(Res.string.person_born, dateText(it)) }, person.birthPlace).joinToString(" · ")
        if (facts.isNotEmpty()) BasicText(facts, Modifier.padding(top = 14.bp), style = Type.DetailMeta, maxLines = 1)
        if (person.overview != null) {
            BasicText(person.overview, Modifier.padding(top = 26.bp), style = Type.DetailSummary, maxLines = 5, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CreditRow(kind: CreditRow, cards: List<CreditCard>, moves: Modifier, actions: PersonActions, focus: FocusMemory) {
    val title = stringResource(
        when (kind) {
            CreditRow.Films -> Res.string.search_films
            CreditRow.Shows -> Res.string.search_shows
            CreditRow.Episodes -> Res.string.search_episodes
        },
    )
    TitledRow(title, cards.withIndex().toList(), { it.index }, count = cards.size) { (i, card) ->
        val modifier = moves.focusMemory(focus, cardKey(kind, i, card))
        if (kind == CreditRow.Episodes) {
            val number = if (card.season != null && card.episode != null) stringResource(Res.string.season_episode, card.season, card.episode) else null
            EpisodeCard(
                listOfNotNull(number, card.title).joinToString(" · "),
                card.showName,
                card.image,
                { actions.open(card) },
                modifier,
                watched = card.watched,
            )
        } else {
            PosterCard(
                card.title,
                card.image,
                if (kind == CreditRow.Films) ImageKind.Film else ImageKind.Show,
                { actions.open(card) },
                modifier,
                subtitle = secondLine(card),
                watched = card.watched,
                remaining = card.remaining,
                padded = true,
            )
        }
    }
}

/** The character played, else what the person did: "Director, Writer" (board CaDirector). */
@Composable
private fun secondLine(card: CreditCard): String? {
    if (card.character != null) return card.character
    val director = stringResource(Res.string.role_director)
    val writer = stringResource(Res.string.role_writer)
    // Only the roles the boards write; the others have no text yet.
    return card.roles.mapNotNull {
        when (it) {
            CreditType.Director -> director
            CreditType.Writer -> writer
            else -> null
        }
    }.joinToString(", ").ifEmpty { null }
}

/** "22 July 1960". */
@Composable
private fun dateText(date: Date): String {
    val months = stringArrayResource(Res.array.months)
    return stringResource(Res.string.person_date, date.day, months.getOrElse(date.month - 1) { "" }, date.year)
}

/** Board CaLoad: grey blocks for the photo, the texts and two rows of posters. */
@Composable
private fun BoxScope.Loading() {
    Box(Modifier.offset(x = 96.bp, y = 134.bp).size(232.bp, 348.bp).background(Colors.Placeholder, Corners.Card))
    val label = stringResource(Res.string.loading)
    Column(Modifier.offset(x = 368.bp, y = 134.bp).semantics { contentDescription = label }) {
        Placeholder(520.bp, 56.bp, Modifier.padding(top = 12.bp))
        Placeholder(420.bp, 16.bp, Modifier.padding(top = 30.bp))
        Placeholder(960.bp, 16.bp, Modifier.padding(top = 36.bp))
        listOf(930, 960, 900, 520).forEach { Placeholder(it.bp, 16.bp, Modifier.padding(top = 18.bp)) }
    }
    Column(Modifier.offset(x = 96.bp, y = 540.bp), verticalArrangement = Arrangement.spacedBy(36.bp)) {
        listOf(130, 170).forEach { titleWidth ->
            Column(verticalArrangement = Arrangement.spacedBy(16.bp)) {
                Box(Modifier.height(42.bp), contentAlignment = Alignment.CenterStart) { Placeholder(titleWidth.bp, 24.bp) }
                Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) { repeat(8) { PosterCardPlaceholder(lines = 2) } }
            }
        }
    }
}

private fun cardKey(row: CreditRow, index: Int, card: CreditCard) = "${row.name}:$index:${card.id}"

/** Room above the rows for the focus ring of their cards; the glow is cut. */
private const val CLIP_ROOM = 24
