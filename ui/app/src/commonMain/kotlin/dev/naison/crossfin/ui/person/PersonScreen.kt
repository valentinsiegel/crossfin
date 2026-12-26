package dev.naison.crossfin.ui.person

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.ui.FocusGone
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.ItemCardRow
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.BarTitle
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.FocusRow
import dev.naison.crossfin.ui.design.FocusRows
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.LocalLeaving
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.Portrait
import dev.naison.crossfin.ui.design.PosterCardPlaceholder
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TitledRowPlaceholder
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.placeholderFill
import dev.naison.crossfin.ui.design.rememberArrival
import dev.naison.crossfin.ui.design.rememberSlide
import dev.naison.crossfin.ui.design.slideTo
import dev.naison.crossfin.ui.design.slidingPage
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.loading
import dev.naison.crossfin.ui.resources.months
import dev.naison.crossfin.ui.resources.person_born
import dev.naison.crossfin.ui.resources.person_date
import dev.naison.crossfin.ui.resources.person_day_first
import dev.naison.crossfin.ui.resources.role_director
import dev.naison.crossfin.ui.resources.role_writer
import dev.naison.crossfin.ui.resources.search_episodes
import dev.naison.crossfin.ui.resources.search_films
import dev.naison.crossfin.ui.resources.search_shows
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

/**
 * Cast detail (boards Person, PersonDown, CaDirector, CaLoad, CaLoadKnown, CaNoImg). The focus
 * starts on the first card. With the focus on a lower row, the header goes, the name moves beside
 * Back and that row comes to the top (board PersonDown). On a phone or a tablet: [TouchPerson].
 */
@Composable
fun PersonScreen(
    state: PersonUiState,
    actions: PersonActions,
    focus: FocusMemory = rememberFocusMemory(),
) {
    val touch = LocalTouch.current
    Box(Modifier.fillMaxSize()) {
        val person = state.person
        val arrival = rememberArrival(person != null)
        // What the opener knew shows at once while the page loads (board CaLoadKnown): it does not
        // fade in again.
        val known = remember { booleanArrayOf(false, false) }
        val loading = remember { arrayOf<PersonUiState?>(null) }
        if (person == null) {
            known[0] = state.name != null
            known[1] = state.image != null
            loading[0] = state
        }
        if (state.unreachable) {
            ServerError(actions::retry, actions::back)
        } else if (touch) {
            TouchPerson(state, arrival, actions)
        } else {
            Loadable(
                arrival,
                person != null,
                Modifier.fillMaxSize(),
                placeholder = { Loading(loading[0]?.name, loading[0]?.image) },
            ) {
                if (person != null) Loaded(person, arrival, known, actions, focus)
            }
            if (person == null) TopBar(Modifier.focusMemory(focus, BACK), onBack = actions::back)
        }
    }
    val person = state.person
    LaunchedEffect(person != null) {
        if (person == null || touch) return@LaunchedEffect
        val first =
            person.rows.firstOrNull()?.let { (row, cards) -> cardKey(row, cards.first().card) }
        // The element that had the focus, Back included if the user moved there while the page
        // loaded; else the first card; without any card, Back, as on the show detail.
        if (!focus.focus()) focus.focus(first ?: BACK)
    }
    val keys =
        remember(person?.rows) {
            person?.rows?.flatMap { (row, cards) -> cards.map { cardKey(row, it.card) } }?.toSet()
        }
    FocusGone(focus, keys) { focus.focus(keys?.firstOrNull() ?: BACK) }
}

@Composable
private fun Loaded(
    person: PersonDetail,
    arrival: Arrival,
    known: BooleanArray,
    actions: PersonActions,
    focus: FocusMemory,
) {
    var row by remember { mutableStateOf<Int?>(null) }
    val scrolled = (row ?: 0) > 0
    val rows =
        remember(person.rows) {
            person.rows.map { (kind, cards) ->
                FocusRow(kind) { moves -> CreditRow(kind, cards, moves, arrival, actions, focus) }
            }
        }
    // Scrolled, the header is not drawn; it slides up and down with the page (AnDown).
    val page = rememberSlide()
    val rowsTop = if (scrolled) 134 else 540
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .slidingPage(page) { if (!scrolled) drawContent() }
                .slideTo(page) { (rowsTop - 540).bp.toPx() },
        ) {
            Header(person, arrival, known)
        }
        FocusRows(rows, rowsTop, row ?: 0, null) { row = it }
        TopBar(Modifier.focusMemory(focus, BACK), onBack = actions::back)
        if (scrolled) BarTitle(person.name)
    }
}

/**
 * Photo at the left; name, "Born 22 July 1960 · Bogotá, Colombia" and the biography on 5 lines at
 * most.
 */
@Composable
private fun Header(person: PersonDetail, arrival: Arrival, known: BooleanArray) {
    val arrive = { known: Boolean -> if (known) Modifier else Modifier.arrive(arrival) }
    Portrait(person.image, Modifier.offset(x = 96.bp, y = 134.bp).then(arrive(known[1])))
    Column(Modifier.offset(x = 368.bp, y = 134.bp).width(980.bp)) {
        // No rule for a long name: two lines, then "…".
        BasicText(
            person.name,
            arrive(known[0]),
            style = Type.DetailTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val facts =
            listOfNotNull(
                    person.born?.let { stringResource(Res.string.person_born, dateText(it)) },
                    person.birthPlace,
                )
                .joinToString(" · ")
        if (facts.isNotEmpty())
            BasicText(
                facts,
                Modifier.padding(top = 14.bp).arrive(arrival),
                style = Type.DetailMeta,
                maxLines = 1,
            )
        if (person.overview != null) {
            BasicText(
                person.overview,
                Modifier.padding(top = 26.bp).arrive(arrival),
                style = Type.DetailSummary,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** A row of what the person did, with the character or the role under each title. */
@Composable
internal fun CreditRow(
    kind: CreditRow,
    credits: List<CreditCard>,
    modifier: Modifier,
    arrival: Arrival,
    actions: PersonActions,
    focus: FocusMemory,
) {
    val title =
        stringResource(
            when (kind) {
                CreditRow.Films -> Res.string.search_films
                CreditRow.Shows -> Res.string.search_shows
                CreditRow.Episodes -> Res.string.search_episodes
            },
        )
    ItemCardRow(
        title,
        credits.size,
        credits.map { it.card },
        { _, card -> cardKey(kind, card) },
        focus,
        actions::open,
        cardModifier = modifier,
        subtitle = { secondLine(credits[it]) },
        arrival = arrival,
    )
}

/** The character played, else what the person did: "Director, Writer" (board CaDirector). */
@Composable
private fun secondLine(card: CreditCard): String? {
    if (card.character != null) return card.character
    val director = stringResource(Res.string.role_director)
    val writer = stringResource(Res.string.role_writer)
    // Only the roles the boards write a text for.
    return card.roles
        .mapNotNull {
            when (it) {
                CreditType.Director -> director
                CreditType.Writer -> writer
                CreditType.Actor,
                CreditType.GuestStar,
                CreditType.Producer,
                CreditType.Composer,
                CreditType.Other -> null
            }
        }
        .joinToString(", ")
        .ifEmpty { null }
}

/** "22 July 1960". */
@Composable
internal fun dateText(date: Date): String {
    val months = stringArrayResource(Res.array.months)
    // French writes the first day "1er".
    val day =
        if (date.day == 1) stringResource(Res.string.person_day_first) else date.day.toString()
    return stringResource(
        Res.string.person_date,
        day,
        months.getOrElse(date.month - 1) { "" },
        date.year,
    )
}

/**
 * Board CaLoad: grey blocks for the photo, the texts and two rows of posters. A [name] and an
 * [image] the opener knows show at their places (board CaLoadKnown).
 */
@Composable
private fun BoxScope.Loading(name: String?, image: String?) {
    // Under the page arriving, what was known is drawn by the page itself.
    val under = LocalLeaving.current
    if (image != null) {
        if (!under) Portrait(image, Modifier.offset(x = 96.bp, y = 134.bp))
    } else {
        Box(
            Modifier.offset(x = 96.bp, y = 134.bp)
                .size(232.bp, 348.bp)
                .placeholderFill(Corners.Card),
        )
    }
    val label = stringResource(Res.string.loading)
    Column(
        Modifier.offset(x = 368.bp, y = 134.bp).width(980.bp).semantics {
            contentDescription = label
        },
    ) {
        if (name != null) {
            BasicText(
                name,
                if (under) Modifier.alpha(0f) else Modifier,
                style = Type.DetailTitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Placeholder(420.bp, 16.bp, Modifier.padding(top = 21.bp))
        } else {
            Placeholder(520.bp, 56.bp, Modifier.padding(top = 12.bp))
            Placeholder(420.bp, 16.bp, Modifier.padding(top = 30.bp))
        }
        Placeholder(960.bp, 16.bp, Modifier.padding(top = 36.bp))
        listOf(930, 960, 900, 520).forEach {
            Placeholder(it.bp, 16.bp, Modifier.padding(top = 18.bp))
        }
    }
    Column(
        Modifier.offset(x = 96.bp, y = 540.bp),
        verticalArrangement = Arrangement.spacedBy(36.bp),
    ) {
        listOf(130, 170).forEach { titleWidth ->
            TitledRowPlaceholder(titleWidth, 8) { PosterCardPlaceholder(lines = 2) }
        }
    }
}

private const val BACK = "back"

private fun cardKey(row: CreditRow, card: ItemCard) = "${row.name}:${card.id}"
