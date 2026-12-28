package dev.naison.crossfin.ui.film

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.AnLoad
import dev.naison.crossfin.ui.design.Arrival
import dev.naison.crossfin.ui.design.Backdrop
import dev.naison.crossfin.ui.design.BarTitle
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.FILM_TITLE_TOP
import dev.naison.crossfin.ui.design.FilmTitle
import dev.naison.crossfin.ui.design.FocusRow
import dev.naison.crossfin.ui.design.FocusRows
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LeaveAfter
import dev.naison.crossfin.ui.design.Loadable
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.PersonCardPlaceholder
import dev.naison.crossfin.ui.design.Placeholder
import dev.naison.crossfin.ui.design.QualityBadge
import dev.naison.crossfin.ui.design.RatingBadge
import dev.naison.crossfin.ui.design.ScreenMargin
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.arrive
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.durationText
import dev.naison.crossfin.ui.design.positionText
import dev.naison.crossfin.ui.design.rememberArrival
import dev.naison.crossfin.ui.design.rememberSlide
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.slideTo
import dev.naison.crossfin.ui.design.slidingPage
import dev.naison.crossfin.ui.design.timeAfter
import dev.naison.crossfin.ui.detail.WatchToastHost
import dev.naison.crossfin.ui.detail.peopleRow
import dev.naison.crossfin.ui.detail.rowKey
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.detail_cast
import dev.naison.crossfin.ui.resources.detail_directed_by
import dev.naison.crossfin.ui.resources.detail_ends_at
import dev.naison.crossfin.ui.resources.loading
import dev.naison.crossfin.ui.resources.mark_unwatched
import dev.naison.crossfin.ui.resources.mark_watched
import dev.naison.crossfin.ui.resources.play
import dev.naison.crossfin.ui.resources.resume_at
import dev.naison.crossfin.ui.resources.start_over
import kotlin.time.Duration
import org.jetbrains.compose.resources.stringResource

/**
 * Film detail (boards Film, FiMain1, FiNew, FiLoad, FiLoadKnown, FiLogoBox). Every part has a fixed
 * place (HandNew7); while the film loads, the parts the opener did not know keep their
 * placeholders. Buttons: in progress, Resume, Start over and Mark as watched; not started, Play and
 * Mark as watched; watched, Play and Mark as unwatched. The focus starts on the first button. With
 * the focus on Cast, the header goes, the title moves beside Back and the row comes under the top
 * bar, as on the show detail (board DetailCast). On a phone or a tablet: [TouchFilm].
 */
@Composable
fun FilmScreen(
    state: FilmUiState,
    actions: FilmActions,
    focus: FocusMemory = rememberFocusMemory(),
) {
    val touch = LocalTouch.current
    Box(Modifier.fillMaxSize()) {
        val film = state.film
        val arrival =
            rememberArrival(film != null, film?.complete == true, film?.watchKnown == true)
        if (state.unreachable) {
            ServerError(actions::retry, actions::back)
        } else if (touch) {
            TouchFilm(film, arrival, actions)
        } else {
            Loadable(arrival, film != null, Modifier.fillMaxSize(), placeholder = { Loading() }) {
                if (film != null) Loaded(film, arrival, actions, focus)
            }
            if (film == null) TopBar(Modifier.focusMemory(focus, BACK), onBack = actions::back)
        }
        WatchToastHost(state.toast, actions::toastShown)
    }
    val film = state.film
    // On opening, coming back, and when the buttons change with the watched mark: the element that
    // had the focus (Back included, if the user moved there while the film loaded), else the first
    // button.
    LaunchedEffect(film != null, film?.watchKnown, film?.watched, film?.inProgress) {
        if (film != null && !touch && !focus.focus()) focus.focus(FIRST)
    }
}

@Composable
private fun Loaded(film: FilmDetail, arrival: Arrival, actions: FilmActions, focus: FocusMemory) {
    var castFocused by remember { mutableStateOf<Int?>(null) }
    val lower = castFocused != null
    val castTop = if (lower) 134 else CAST_TOP
    val buttons = remember { FocusRequester() }
    val rows = castRows(film, arrival, actions, focus)
    val down = rows.firstOrNull()?.let { focus.requester(rowKey(it.key)) }
    // With the focus on Cast the header is not drawn; it slides up and down with the page (AnDown).
    val page = rememberSlide()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize()
                .slidingPage(page) { if (!lower) drawContent() }
                .slideTo(page) { (castTop - CAST_TOP).bp.toPx() },
        ) {
            Header(film, arrival, actions, focus, buttons, down)
        }
        Loadable(arrival, film.complete, placeholder = { CastPlaceholder() }) {
            if (rows.isNotEmpty()) FocusRows(rows, castTop, 0, buttons) { castFocused = it }
        }
        TopBar(Modifier.focusMemory(focus, BACK), onBack = actions::back)
        if (lower) BarTitle(film.name)
    }
}

/**
 * The cast row, if anybody plays; it answers to the focus requester "row:cast" of [focus], for Down
 * from the buttons.
 */
@Composable
internal fun castRows(
    film: FilmDetail,
    arrival: Arrival,
    actions: FilmActions,
    focus: FocusMemory,
): List<FocusRow> {
    val title = stringResource(Res.string.detail_cast)
    val cast = film.cast
    return remember(cast, title) {
        if (cast.isEmpty()) emptyList()
        else listOf(peopleRow(CAST, title, cast, false, arrival, focus, actions::openPerson))
    }
}

/** Backdrop, title, facts, summary, director and buttons. */
@Composable
private fun BoxScope.Header(
    film: FilmDetail,
    arrival: Arrival,
    actions: FilmActions,
    focus: FocusMemory,
    buttons: FocusRequester,
    down: FocusRequester?,
) {
    Backdrop(film.backdrop)
    Box(Modifier.offset(x = ScreenMargin, y = FILM_TITLE_TOP.bp).arrive(arrival)) {
        FilmTitle(film.name, film.logo)
    }
    Facts(film, arrival, Modifier.offset(x = ScreenMargin, y = 436.bp).arrive(arrival))
    // Each part the opener did not know keeps its placeholders until it has faded in.
    Loadable(
        arrival,
        film.overview != null || film.complete,
        placeholder = {
            Column(
                Modifier.offset(x = ScreenMargin, y = 505.bp),
                verticalArrangement = Arrangement.spacedBy(18.bp),
            ) {
                listOf(720, 700, 480).forEach { Placeholder(it.bp, 16.bp) }
            }
        },
    ) {
        if (film.overview != null) {
            BasicText(
                film.overview,
                Modifier.offset(x = ScreenMargin, y = 496.bp).width(760.bp).arrive(arrival),
                style = Type.DetailSummary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Loadable(
        arrival,
        film.complete,
        placeholder = { Placeholder(300.bp, 16.bp, Modifier.offset(x = ScreenMargin, y = 627.bp)) },
    ) {
        Director(
            film,
            Modifier.offset(x = ScreenMargin, y = 620.bp).width(760.bp).arrive(arrival),
        )
    }
    Loadable(
        arrival,
        film.watchKnown,
        placeholder = {
            ButtonsPlaceholder(
                Modifier.offset(x = ScreenMargin, y = BUTTONS_TOP).focusRequester(buttons),
            )
        },
    ) {
        Buttons(film, arrival, actions, focus, Modifier.focusRequester(buttons), down)
    }
}

/**
 * In progress: Resume, Start over, Mark as watched; else Play and Mark as (un)watched. Up from Cast
 * comes back to the button that had the focus; Down goes to [down].
 */
@Composable
private fun Buttons(
    film: FilmDetail,
    arrival: Arrival,
    actions: FilmActions,
    focus: FocusMemory,
    modifier: Modifier,
    down: FocusRequester?,
) {
    val moves = remember(down) { Modifier.focusProperties { if (down != null) this.down = down } }
    // The first button keeps 5 px of room for its ring on the boards: the next one starts 17 px
    // after it. focusRestorer needs the focusGroup: without it, Up from Cast goes to the first
    // button.
    Row(
        Modifier.offset(x = ScreenMargin, y = BUTTONS_TOP)
            .arrive(arrival)
            .then(modifier)
            .focusRestorer()
            .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(12.bp),
    ) {
        FilmButtons(film, actions) {
            if (it == FIRST) moves.padding(end = 5.bp).focusMemory(focus, FIRST)
            else moves.focusMemory(focus, it)
        }
    }
}

/**
 * The buttons of a film: Resume and Start over when it is in progress, else Play; then Mark as
 * (un)watched. [modifier]: added to each, by its focus key. On a phone or a tablet (TbLFilm) the
 * first one has the white fill; on a phone ([PhoneFilmButtons]) the others are icons.
 */
@Composable
internal fun FilmButtons(
    film: FilmDetail,
    actions: FilmActions,
    modifier: @Composable (String) -> Modifier,
) {
    val touch = LocalTouch.current
    val main = if (touch) ButtonSize.TouchDetail else ButtonSize.Detail
    val second = if (touch) ButtonSize.TouchDetail else ButtonSize.DetailSecondary
    if (film.inProgress) {
        Button(
            stringResource(Res.string.resume_at, positionText(film.position)),
            actions::resume,
            modifier(FIRST),
            Icons.Play,
            main,
            primary = true,
        )
        Button(
            stringResource(Res.string.start_over),
            actions::startOver,
            modifier(START_OVER),
            Icons.StartOver,
            second,
        )
    } else {
        Button(
            stringResource(Res.string.play),
            actions::play,
            modifier(FIRST),
            Icons.Play,
            main,
            primary = true,
        )
    }
    key(MARK) {
        val mark = stringResource(Res.string.mark_watched)
        val unmark = stringResource(Res.string.mark_unwatched)
        Button(
            if (film.marksWatched) mark else unmark,
            actions::toggleWatched,
            modifier(MARK),
            Icons.CheckButton,
            second,
            otherText = if (film.marksWatched) unmark else mark,
        )
    }
}

/** "Directed by ..."; nothing when the server gives no director. */
@Composable
internal fun Director(film: FilmDetail, modifier: Modifier) {
    if (film.directors.isEmpty()) return
    val label = stringResource(Res.string.detail_directed_by)
    BasicText(
        buildAnnotatedString {
            append("$label ")
            withStyle(SpanStyle(color = Colors.Text)) { append(film.directors.joinToString(", ")) }
        },
        modifier,
        style = if (LocalPhone.current) Type.DetailMeta.sized(13, 20) else Type.DetailMeta,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/**
 * "2026 · [12] · 2 h 52 min · Ends at 23:45", then the badges, on a line 30 px high (board Film).
 */
@Composable
internal fun Facts(film: FilmDetail, arrival: Arrival, modifier: Modifier) {
    val after = lengthAndEnd(film)
    Row(
        modifier.height(30.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.bp),
    ) {
        FactsLine(film, after, Modifier.padding(end = 8.bp))
        Loadable(arrival, film.complete, placeholder = { Placeholder(230.bp, 16.bp) }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.bp)) {
                film.badges.forEach { QualityBadge(it, Modifier.arrive(arrival)) }
            }
        }
    }
}

/** "2 h 52 min · Ends at 23:45"; empty without a length. */
@Composable
internal fun lengthAndEnd(film: FilmDetail): String {
    val runtime = film.runtime
    return listOfNotNull(
            runtime?.let { durationText(it) },
            runtime?.let {
                val left = if (film.inProgress) it - film.position else it
                stringResource(
                    Res.string.detail_ends_at,
                    timeAfter(left.coerceAtLeast(Duration.ZERO)),
                )
            },
        )
        .joinToString(" · ")
}

/** "2026 · [12] · [after]": the year, the age rating in its outline, the length and the end. */
@Composable
internal fun FactsLine(film: FilmDetail, after: String, modifier: Modifier = Modifier) {
    val style = if (LocalPhone.current) Type.DetailMeta.sized(13) else Type.DetailMeta
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        val year = film.year?.toString()
        when {
            film.rating != null -> {
                if (year != null) BasicText("$year · ", style = style)
                RatingBadge(film.rating)
                if (after.isNotEmpty()) BasicText(" · $after", style = style)
            }
            else ->
                BasicText(
                    listOfNotNull(year, after.ifEmpty { null }).joinToString(" · "),
                    style = style,
                )
        }
    }
}

/** Board FiLoad: grey blocks in the places of the film detail. */
@Composable
private fun BoxScope.Loading() {
    Backdrop(null)
    val label = stringResource(Res.string.loading)
    Column(
        Modifier.offset(x = ScreenMargin, y = FILM_TITLE_TOP.bp).semantics {
            contentDescription = label
        },
    ) {
        Placeholder(420.bp, 56.bp, Modifier.padding(top = 135.bp))
        Placeholder(560.bp, 16.bp, Modifier.padding(top = 142.bp))
        Placeholder(720.bp, 16.bp, Modifier.padding(top = 46.bp))
        Placeholder(700.bp, 16.bp, Modifier.padding(top = 18.bp))
        Placeholder(480.bp, 16.bp, Modifier.padding(top = 18.bp))
        Placeholder(300.bp, 16.bp, Modifier.padding(top = 38.bp))
        ButtonsPlaceholder(Modifier.padding(top = 39.bp))
    }
    CastPlaceholder()
}

@Composable
private fun ButtonsPlaceholder(modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(17.bp)) {
        Placeholder(150.bp, 68.bp)
        Placeholder(250.bp, 68.bp)
    }
}

@Composable
private fun CastPlaceholder() {
    Column(
        Modifier.offset(x = ScreenMargin, y = CAST_TOP.bp),
        verticalArrangement = Arrangement.spacedBy(16.bp),
    ) {
        LeaveAfter(AnLoad.cardDelay(0)) {
            Box(Modifier.height(42.bp), contentAlignment = Alignment.CenterStart) {
                Placeholder(90.bp, 24.bp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(20.bp)) {
            repeat(10) { LeaveAfter(AnLoad.cardDelay(it)) { PersonCardPlaceholder() } }
        }
    }
}

private const val FIRST = "first"
private const val BACK = "back"
private const val START_OVER = "startOver"
private const val MARK = "mark"
private const val CAST = "cast"

/** Top of the buttons and of their placeholders (boards Film, FiLoad). */
private val BUTTONS_TOP = 682.bp

/** Where the cast row starts under the header (board Film), in board px. */
private const val CAST_TOP = 896
