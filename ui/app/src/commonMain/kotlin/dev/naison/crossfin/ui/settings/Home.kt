package dev.naison.crossfin.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.Corners
import dev.naison.crossfin.ui.design.Icon
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalPhone
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.design.Toggle
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.Window
import dev.naison.crossfin.ui.design.WindowHeading
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.deviceText
import dev.naison.crossfin.ui.design.focusClick
import dev.naison.crossfin.ui.design.focusRing
import dev.naison.crossfin.ui.design.sized
import dev.naison.crossfin.ui.design.tdp
import dev.naison.crossfin.ui.design.toggleColor
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.home_continue_watching
import dev.naison.crossfin.ui.resources.home_recently_added
import dev.naison.crossfin.ui.resources.settings_always
import dev.naison.crossfin.ui.resources.settings_ask_leaving
import dev.naison.crossfin.ui.resources.settings_ask_leaving_text
import dev.naison.crossfin.ui.resources.settings_carousel
import dev.naison.crossfin.ui.resources.settings_carousel_text
import dev.naison.crossfin.ui.resources.settings_content
import dev.naison.crossfin.ui.resources.settings_hidden
import dev.naison.crossfin.ui.resources.settings_hide_watched
import dev.naison.crossfin.ui.resources.settings_hide_watched_text
import dev.naison.crossfin.ui.resources.settings_home
import dev.naison.crossfin.ui.resources.settings_keep_show
import dev.naison.crossfin.ui.resources.settings_keep_show_text
import dev.naison.crossfin.ui.resources.settings_layout
import dev.naison.crossfin.ui.resources.settings_leaving
import dev.naison.crossfin.ui.resources.settings_months
import dev.naison.crossfin.ui.resources.settings_move_down
import dev.naison.crossfin.ui.resources.settings_move_up
import dev.naison.crossfin.ui.resources.settings_one_year
import dev.naison.crossfin.ui.resources.settings_play_directly
import dev.naison.crossfin.ui.resources.settings_play_directly_text
import dev.naison.crossfin.ui.resources.settings_rows
import dev.naison.crossfin.ui.resources.settings_rows_count
import dev.naison.crossfin.ui.resources.settings_rows_text
import dev.naison.crossfin.ui.resources.settings_rows_window_text
import dev.naison.crossfin.ui.resources.settings_shown
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Settings › Home screen (boards SetHome, SetHomeCont, SetHomeExit). "Rows and their order" has no
 * value until the libraries arrive.
 */
@Composable
internal fun HomeScreenPage(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) =
    Page(stringResource(Res.string.settings_home)) {
        val home = state.home
        val touch = LocalTouch.current
        SettingsSection(stringResource(Res.string.settings_layout)) {
            Switch(
                Res.string.settings_carousel,
                Res.string.settings_carousel_text,
                home.carousel,
                "carousel",
                focus,
            ) {
                actions.changeHome { it.copy(carousel = !it.carousel) }
            }
            val rows = state.homeRows
            ChoiceRow(
                Res.string.settings_rows,
                Res.string.settings_rows_text,
                rows?.let {
                    pluralStringResource(Res.plurals.settings_rows_count, it.size, it.size)
                },
                SettingWindow.Rows,
                "rows",
                state.window,
                actions,
                focus,
                divider = false,
            )
        }
        SettingsSection(stringResource(Res.string.settings_content)) {
            // By touch the picture plays and the title opens the detail: no setting for it.
            if (!touch)
                Switch(
                    Res.string.settings_play_directly,
                    Res.string.settings_play_directly_text,
                    home.playContinueWatchingDirectly,
                    "play-directly",
                    focus,
                ) {
                    actions.changeHome {
                        it.copy(playContinueWatchingDirectly = !it.playContinueWatchingDirectly)
                    }
                }
            ChoiceRow(
                Res.string.settings_keep_show,
                Res.string.settings_keep_show_text,
                keepText(home.keepInContinueWatching),
                SettingWindow.KeepInContinueWatching,
                "keep-show",
                state.window,
                actions,
                focus,
            )
            Switch(
                Res.string.settings_hide_watched,
                Res.string.settings_hide_watched_text,
                home.hideWatchedInRecentlyAdded,
                "hide-watched",
                focus,
                divider = false,
            ) {
                actions.changeHome {
                    it.copy(hideWatchedInRecentlyAdded = !it.hideWatchedInRecentlyAdded)
                }
            }
        }
        // A phone or a tablet has no "Leave the app?" window (tablet rules, "Removed").
        if (!touch)
            SettingsSection(stringResource(Res.string.settings_leaving)) {
                Switch(
                    Res.string.settings_ask_leaving,
                    Res.string.settings_ask_leaving_text,
                    home.askBeforeLeaving,
                    "ask-leaving",
                    focus,
                    divider = false,
                ) {
                    actions.changeHome { it.copy(askBeforeLeaving = !it.askBeforeLeaving) }
                }
            }
    }

/**
 * The windows of Settings › Home screen: "Rows and their order" (SetRows1, SetRowsSwitch) and "Keep
 * a show in “Continue watching”" (SetHomeKeep).
 */
@Composable
internal fun HomeWindow(
    window: SettingWindow.Home,
    state: SettingsUiState,
    actions: SettingsActions,
) {
    when (window) {
        SettingWindow.Rows ->
            RowsWindow(state.homeRows.orEmpty(), state.libraries.orEmpty(), actions)
        SettingWindow.KeepInContinueWatching ->
            Choices(
                Res.string.settings_keep_show,
                Res.string.settings_keep_show_text,
                KEEP,
                state.home.keepInContinueWatching,
                actions,
                { keepText(it) },
            ) { days ->
                actions.changeHome { it.copy(keepInContinueWatching = days) }
            }
    }
}

/**
 * "Rows and their order" (SetRows1, SetRowsSwitch): one line per row of Home, with its place, up
 * and down arrows and its switch. OK on an arrow moves the row, on the switch shows or hides it, at
 * once; the window stays open and Back closes it (NavWin). The focus moves with the row, and starts
 * on the first line's down arrow.
 */
@Composable
private fun RowsWindow(rows: List<HomeRow>, libraries: List<Library>, actions: SettingsActions) {
    var focusedRow by remember { mutableStateOf<String?>(null) }
    // The row first when the window opens takes the focus once, wherever it moves after.
    val start = remember { rows.firstOrNull()?.id }
    Window(900) {
        WindowHeading(
            stringResource(Res.string.settings_rows),
            stringResource(deviceText(Res.string.settings_rows_window_text)),
        )
        rows.forEachIndexed { i, row ->
            key(row.id) {
                RowLine(
                    i + 1,
                    rows.size,
                    rowName(row.id, libraries),
                    row,
                    focusedRow == row.id,
                    actions,
                    first = row.id == start,
                ) { focused ->
                    if (focused) focusedRow = row.id
                    else if (focusedRow == row.id) focusedRow = null
                }
            }
        }
    }
}

/**
 * Line [place] of [count] of "Rows and their order"; [current]: the line with the focus, in
 * semibold on a light band.
 */
@Composable
private fun RowLine(
    place: Int,
    count: Int,
    name: String,
    row: HomeRow,
    current: Boolean,
    actions: SettingsActions,
    first: Boolean,
    onFocus: (Boolean) -> Unit,
) {
    val upArrow = remember { FocusRequester() }
    val downArrow = remember { FocusRequester() }
    val switch = remember { FocusRequester() }
    val up = place > 1
    val down = place < count
    // An arrow that cannot be used once its row has moved (the row is now first or last) hands the
    // focus to the other one.
    var refocus by remember { mutableStateOf<FocusRequester?>(null) }
    LaunchedEffect(refocus, place) {
        val target = refocus ?: return@LaunchedEffect
        withFrameNanos {}
        target.requestFocus()
        refocus = null
    }
    if (first) {
        LaunchedEffect(Unit) { (if (down) downArrow else switch).requestFocus() }
    }
    val phone = LocalPhone.current
    Row(
        Modifier.fillMaxWidth()
            .height(if (phone) 52.tdp else 72.bp)
            .background(if (current) Colors.RowCurrent else Color.Transparent, Corners.Card)
            .onFocusChanged { onFocus(it.hasFocus) }
            .padding(start = 20.bp, end = 14.bp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (phone) 8.tdp else 16.bp),
    ) {
        BasicText(
            "$place",
            Modifier.width(28.bp),
            style =
                Type.MenuRowFocused.copy(
                    color = Colors.TextSecondary,
                    fontSize = Type.SettingValue.fontSize,
                    textAlign = TextAlign.Center,
                ),
        )
        BasicText(
            name,
            Modifier.weight(1f),
            style =
                (if (phone) Type.MenuRow.sized(14, 18)
                    else if (current) Type.MenuRowFocused else Type.MenuRow)
                    .copy(color = Colors.Text),
            maxLines = if (phone) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        RoundButton(Icons.ArrowUp, stringResource(Res.string.settings_move_up), up, upArrow) {
            actions.moveRow(row.id, -1)
            if (place == 2) refocus = downArrow
        }
        RoundButton(
            Icons.ArrowDown,
            stringResource(Res.string.settings_move_down),
            down,
            downArrow,
        ) {
            actions.moveRow(row.id, 1)
            if (place == count - 1) refocus = upArrow
        }
        // A phone has no room for it beside the name: the switch says it.
        if (!phone)
            BasicText(
                stringResource(
                    if (row.shown) Res.string.settings_shown else Res.string.settings_hidden,
                ),
                // The board's 96 px box; a longer word ("Masquée") stays on one line, past the
                // start of
                // the box.
                Modifier.width(96.bp).wrapContentWidth(Alignment.End, unbounded = true),
                style =
                    Type.SettingValue.copy(color = Colors.TextSecondary, textAlign = TextAlign.End),
                softWrap = false,
                maxLines = 1,
            )
        RowSwitch(row.shown, switch) { actions.toggleRow(row.id) }
    }
}

/**
 * An up or down arrow of "Rows and their order": a 48 px circle; [enabled] false at the end of the
 * list, faded and skipped by the focus.
 */
@Composable
private fun RoundButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    focus: FocusRequester,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.focusRequester(focus)
            .focusClick(onClick, { focused = it }, enabled, enlarge = 1.06f)
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .size(48.bp)
            .focusRing(focused, Corners.Full, ring = 5.bp)
            .background(if (focused) Colors.Text else Colors.ButtonGrey, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            24.bp,
            if (focused) Color.Black else if (enabled) Colors.Text else Colors.ArrowUnusable,
        )
    }
}

/** The switch of a row: the setting rows' switch in an 82 × 48 px pill that takes the focus. */
@Composable
private fun RowSwitch(on: Boolean, focus: FocusRequester, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.focusRequester(focus)
            .focusClick(onClick, { focused = it }, enlarge = 1.06f)
            .semantics { role = Role.Switch }
            .size(82.bp, 48.bp)
            .focusRing(focused, Corners.Full, ring = 5.bp)
            .background(if (focused) Colors.Text else Color.Transparent, Corners.Full),
        contentAlignment = Alignment.Center,
    ) {
        Toggle(on, toggleColor(true, focused), toggleColor(false, focused))
    }
}

@Composable
private fun rowName(id: String, libraries: List<Library>): String {
    if (id == HomeRow.CONTINUE_WATCHING) return stringResource(Res.string.home_continue_watching)
    val library = libraries.firstOrNull { HomeRow.recentlyAdded(it.id) == id }
    return stringResource(Res.string.home_recently_added, library?.name.orEmpty())
}

/** "1 month", "1 year", "Always" (SetHomeKeep). */
@Composable
private fun keepText(days: Int?): String =
    when {
        days == null -> stringResource(Res.string.settings_always)
        days >= 365 -> stringResource(Res.string.settings_one_year)
        else -> (days / 30).let { pluralStringResource(Res.plurals.settings_months, it, it) }
    }

/** The choices of SetHomeKeep, in days. */
private val KEEP = listOf(30, 90, 180, 365, null)
