package dev.naison.crossfin.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.focus.focusRequester
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.ui.design.Button
import dev.naison.crossfin.ui.design.ButtonSize
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.MenuRow
import dev.naison.crossfin.ui.design.Panel
import dev.naison.crossfin.ui.design.PanelLine
import dev.naison.crossfin.ui.design.ScrollingLines
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.Window
import dev.naison.crossfin.ui.design.WindowHeading
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.library_all
import dev.naison.crossfin.ui.resources.library_all_decades
import dev.naison.crossfin.ui.resources.library_decade
import dev.naison.crossfin.ui.resources.library_decade_name
import dev.naison.crossfin.ui.resources.library_films
import dev.naison.crossfin.ui.resources.library_genre
import dev.naison.crossfin.ui.resources.library_genre_text
import dev.naison.crossfin.ui.resources.library_reset
import dev.naison.crossfin.ui.resources.library_shows
import dev.naison.crossfin.ui.resources.library_sort_added
import dev.naison.crossfin.ui.resources.library_sort_by
import dev.naison.crossfin.ui.resources.library_sort_filter
import dev.naison.crossfin.ui.resources.library_sort_name
import dev.naison.crossfin.ui.resources.library_sort_rating
import dev.naison.crossfin.ui.resources.library_sort_release
import dev.naison.crossfin.ui.resources.library_titles
import dev.naison.crossfin.ui.resources.library_watched
import dev.naison.crossfin.ui.resources.library_watched_no
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The window "Sort and filter" of a library (boards LiSortWin, LiSortBy, LiSortGenre, TbLSortWin).
 * The choices of a line take the place of the lines, which come back once one is chosen and on
 * Back, with the focus on that line; the checkboxes of Genre and Decade stay until Back. On a phone
 * it is a [Panel] over the island (PhSortOpen, PhSortBy, PhSortGenre).
 */
@Composable
internal fun SortWindows(state: LibraryUiState, actions: LibraryActions) {
    WindowHost(state.sortPage, actions::closeSort) { page ->
        var last by remember { mutableStateOf(SortPage.Sort) }
        key(page) {
            when (page) {
                SortPage.Main ->
                    SortLines(state, actions, last) {
                        last = it
                        actions.openSort(it)
                    }
                SortPage.Sort ->
                    OneChoice(
                        stringResource(Res.string.library_sort_by),
                        LibrarySort.entries,
                        state.view.sort,
                        { sortName(it) },
                        actions,
                        actions::sortBy,
                    )
                SortPage.Watched ->
                    OneChoice(
                        stringResource(Res.string.library_watched),
                        listOf(null, false, true),
                        state.view.watched,
                        { watchedName(it) },
                        actions,
                        actions::filterWatched,
                    )
                SortPage.Genre ->
                    Checkboxes(
                        stringResource(Res.string.library_genre),
                        stringResource(Res.string.library_genre_text),
                        genres(state),
                        state.view.genres,
                        { it },
                        actions,
                        actions::toggleGenre,
                    )
                SortPage.Decade ->
                    Checkboxes(
                        stringResource(Res.string.library_decade),
                        null,
                        decades(state),
                        state.view.decades,
                        { decadeName(it) },
                        actions,
                        actions::toggleDecade,
                    )
            }
        }
    }
}

/**
 * The lines with their values, then Reset and the number of titles, empty while they load. The
 * focus starts on [last], the line opened last. A line without choices, or whose choices load, is
 * dimmed.
 */
@Composable
private fun SortLines(
    state: LibraryUiState,
    actions: LibraryActions,
    last: SortPage,
    onLine: (SortPage) -> Unit,
) {
    val view = state.view
    val first = remember { FocusRequester() }
    SortWindow(stringResource(Res.string.library_sort_filter), onBack = null) {
        @Composable
        fun Line(page: SortPage, name: String, value: String, enabled: Boolean = true) =
            MenuRow(
                name,
                { onLine(page) },
                if (page == last) Modifier.focusRequester(first) else Modifier,
                detail = value,
                arrow = true,
                enabled = enabled,
                enlarge = false,
                iconSpace = false,
                detailStyle = Type.SettingValue,
                semibold = LocalPhone.current,
                wideDetail = true,
            )
        Line(SortPage.Sort, stringResource(Res.string.library_sort_by), sortName(view.sort))
        Line(
            SortPage.Watched,
            stringResource(Res.string.library_watched),
            watchedName(view.watched),
        )
        Line(
            SortPage.Genre,
            stringResource(Res.string.library_genre),
            genres(state)
                .filter { it in view.genres }
                .joinToString()
                .ifEmpty {
                    stringResource(Res.string.library_all)
                },
            enabled = state.filters != null && genres(state).isNotEmpty(),
        )
        Line(
            SortPage.Decade,
            stringResource(Res.string.library_decade),
            decades(state)
                .filter { it in view.decades }
                .map { decadeName(it) }
                .joinToString()
                .ifEmpty { stringResource(Res.string.library_all_decades) },
            enabled = state.filters != null && decades(state).isNotEmpty(),
        )
        if (LocalPhone.current) PanelLine()
        Foot(state, actions::resetView)
    }
    LaunchedEffect(Unit) { first.requestFocus() }
}

@Composable
private fun Foot(state: LibraryUiState, onReset: () -> Unit) {
    val phone = LocalPhone.current
    Row(
        Modifier.fillMaxWidth()
            .padding(
                start = if (phone) 8.tdp else 20.bp,
                top = if (phone) 8.tdp else 16.bp,
                end = if (phone) 16.tdp else 20.bp,
                bottom = if (phone) 0.tdp else 8.bp,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            stringResource(Res.string.library_reset),
            onReset,
            size = ButtonSize.Window,
            grey = true,
        )
        state.posters?.size?.let { count ->
            val name =
                when (state.library?.kind) {
                    LibraryKind.Films -> Res.plurals.library_films
                    LibraryKind.Shows -> Res.plurals.library_shows
                    LibraryKind.Mixed,
                    null -> Res.plurals.library_titles
                }
            BasicText(
                pluralStringResource(name, count, count),
                style = Type.SettingValue.copy(color = Colors.TextSecondary),
                maxLines = 1,
            )
        }
    }
}

/** The choices of a line where one is on, with a tick; the focus starts on it. */
@Composable
private fun <T> OneChoice(
    title: String,
    choices: List<T>,
    current: T,
    name: @Composable (T) -> String,
    actions: LibraryActions,
    onChoose: (T) -> Unit,
) {
    val focus = remember { FocusRequester() }
    SortWindow(title, actions::closeSort) {
        choices.forEach { choice ->
            MenuRow(
                name(choice),
                { onChoose(choice) },
                if (choice == current) Modifier.focusRequester(focus) else Modifier,
                icon = Icons.Check.takeIf { choice == current },
                selected = choice == current,
                enlarge = false,
                semibold = LocalPhone.current,
            )
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

/**
 * The choices of a line where several can be on, one checkbox each; the focus starts on the first
 * one that is on, else on the first line.
 */
@Composable
private fun <T> Checkboxes(
    title: String,
    text: String?,
    choices: List<T>,
    chosen: Set<T>,
    name: @Composable (T) -> String,
    actions: LibraryActions,
    onToggle: (T) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val start = remember { choices.firstOrNull { it in chosen } ?: choices.firstOrNull() }
    SortWindow(title, actions::closeSort, text) {
        ScrollingLines(if (LocalPhone.current) Colors.IslandOpen else Colors.Window) {
            choices.forEach { choice ->
                MenuRow(
                    name(choice),
                    { onToggle(choice) },
                    if (choice == start) Modifier.focusRequester(focus) else Modifier,
                    enlarge = false,
                    iconSpace = false,
                    semibold = LocalPhone.current,
                    checked = choice in chosen,
                )
            }
        }
    }
    LaunchedEffect(Unit) { if (start != null) focus.requestFocus() }
}

/**
 * A page of "Sort and filter": a [Window], or on a phone a [Panel] with a Back arrow when [onBack]
 * is given, and without the grey [text], which PhSortGenre does not draw.
 */
@Composable
private fun SortWindow(
    title: String,
    onBack: (() -> Unit)?,
    text: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalPhone.current) Panel(title, onBack, content)
    else
        Window(680) {
            WindowHeading(title, text)
            content()
        }
}

/** The genres offered: those of the library, and those chosen that it has no more. */
private fun genres(state: LibraryUiState): List<String> =
    (state.filters?.genres.orEmpty() + state.view.genres).distinct().sortedBy { it.lowercase() }

private fun decades(state: LibraryUiState): List<Int> =
    (state.filters?.decades.orEmpty() + state.view.decades).distinct().sortedDescending()

@Composable
private fun sortName(sort: LibrarySort) =
    stringResource(
        when (sort) {
            LibrarySort.Name -> Res.string.library_sort_name
            LibrarySort.RecentlyAdded -> Res.string.library_sort_added
            LibrarySort.ReleaseDate -> Res.string.library_sort_release
            LibrarySort.Rating -> Res.string.library_sort_rating
        },
    )

@Composable
private fun watchedName(watched: Boolean?) =
    stringResource(
        when (watched) {
            null -> Res.string.library_all
            false -> Res.string.library_watched_no
            true -> Res.string.library_watched
        },
    )

@Composable
private fun decadeName(decade: Int) = stringResource(Res.string.library_decade_name, decade)
