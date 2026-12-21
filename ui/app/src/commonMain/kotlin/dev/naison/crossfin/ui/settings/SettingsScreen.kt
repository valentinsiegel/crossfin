package dev.naison.crossfin.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.ui.design.ChoiceWindow
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.resources.settings_animations
import dev.naison.crossfin.ui.resources.settings_animations_minimal
import dev.naison.crossfin.ui.resources.settings_animations_minimal_choice
import dev.naison.crossfin.ui.resources.settings_animations_normal
import dev.naison.crossfin.ui.resources.settings_animations_text
import dev.naison.crossfin.ui.resources.settings_animations_window_text
import dev.naison.crossfin.ui.resources.settings_display
import dev.naison.crossfin.ui.resources.settings_on_screen
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.ConfirmWindow
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.SettingsCategory
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.design.TimeFormat
import dev.naison.crossfin.ui.design.EventToast
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.tabCrossing
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings
import dev.naison.crossfin.ui.resources.settings_about
import dev.naison.crossfin.ui.resources.settings_advanced
import dev.naison.crossfin.ui.resources.settings_account
import dev.naison.crossfin.ui.resources.settings_server
import dev.naison.crossfin.ui.resources.settings_server_text
import dev.naison.crossfin.ui.resources.settings_sign_in
import dev.naison.crossfin.ui.resources.settings_sign_out
import dev.naison.crossfin.ui.resources.settings_sign_out_ask
import dev.naison.crossfin.ui.resources.settings_sign_out_text
import dev.naison.crossfin.ui.resources.settings_sign_out_title
import dev.naison.crossfin.ui.resources.settings_signed_in
import dev.naison.crossfin.ui.resources.settings_switch_user
import dev.naison.crossfin.ui.resources.settings_switch_user_text
import dev.naison.crossfin.ui.resources.settings_user
import dev.naison.crossfin.ui.resources.settings_user_text
import dev.naison.crossfin.ui.resources.toast_cant_sign_out
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import dev.naison.crossfin.ui.resources.settings_off
import dev.naison.crossfin.ui.resources.settings_on
import dev.naison.crossfin.ui.resources.settings_saver_10m
import dev.naison.crossfin.ui.resources.settings_saver_15m
import dev.naison.crossfin.ui.resources.settings_saver_1m
import dev.naison.crossfin.ui.resources.settings_saver_2m30
import dev.naison.crossfin.ui.resources.settings_saver_30m
import dev.naison.crossfin.ui.resources.settings_saver_30s
import dev.naison.crossfin.ui.resources.settings_saver_5m
import dev.naison.crossfin.ui.resources.settings_saver_age
import dev.naison.crossfin.ui.resources.settings_saver_age_text
import dev.naison.crossfin.ui.resources.settings_saver_all_ages
import dev.naison.crossfin.ui.resources.settings_saver_all_libraries
import dev.naison.crossfin.ui.resources.settings_saver_high_resolution
import dev.naison.crossfin.ui.resources.settings_saver_high_resolution_text
import dev.naison.crossfin.ui.resources.settings_saver_libraries
import dev.naison.crossfin.ui.resources.settings_saver_libraries_text
import dev.naison.crossfin.ui.resources.settings_saver_libraries_window_text
import dev.naison.crossfin.ui.resources.settings_saver_logo
import dev.naison.crossfin.ui.resources.settings_saver_logo_text
import dev.naison.crossfin.ui.resources.settings_saver_move_clock
import dev.naison.crossfin.ui.resources.settings_saver_move_clock_text
import dev.naison.crossfin.ui.resources.settings_saver_no_limit
import dev.naison.crossfin.ui.resources.settings_saver_some_libraries
import dev.naison.crossfin.ui.resources.settings_saver_start
import dev.naison.crossfin.ui.resources.settings_saver_start_text
import dev.naison.crossfin.ui.resources.settings_saver_text
import dev.naison.crossfin.ui.resources.settings_saver_up_to
import dev.naison.crossfin.ui.resources.settings_screensaver
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Settings with the categories built so far: Display, with "Animations" only, Screensaver, Advanced, with "HDR
 * formats" only, Account and About (boards SetAnim, SetAnimPick, SetSaverStart, SetDisplayLibs, SetSaverAge, SetAdvHdr,
 * SetAdvHdrPick, SetAccount, SetSignOutAsk, SetAbout…). The right side follows the focused category
 * (SetNav). Back leaves Settings, or closes the window open. Focus starts on the category shown.
 */
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory = rememberFocusMemory()) {
    val window = state.askSignOut || state.pickAnimations || state.saverWindow != null || state.whatsNew || state.update?.window != null || state.hdrWindow
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = window,
        onBackCompleted = {
            when {
                state.hdrPick != null -> actions.closeHdrPick()
                state.hdrWindow -> actions.closeHdr()
                state.pickAnimations -> actions.closeAnimations()
                state.saverWindow != null -> actions.closeSaverWindow()
                state.whatsNew -> actions.closeWhatsNew()
                state.update?.window != null -> actions.closeUpdateWindow()
                else -> actions.cancelSignOut()
            }
        },
    )
    val toast = ToastData(stringResource(Res.string.toast_cant_sign_out), stringResource(Res.string.toast_server_no_answer))
    Box(Modifier.fillMaxSize()) {
        TopBar(TimeFormat.System, onBack = actions::back)
        BasicText(stringResource(Res.string.settings), Modifier.offset(x = 96.bp, y = 134.bp), style = Type.SettingsTitle)
        Column(Modifier.offset(x = 96.bp, y = 238.bp).width(400.bp).focusRestorer()) {
            SettingsPage.entries.forEach { page ->
                val (name, icon) = when (page) {
                    SettingsPage.Display -> Res.string.settings_display to Icons.Display
                    SettingsPage.Screensaver -> Res.string.settings_screensaver to Icons.Display
                    SettingsPage.Advanced -> Res.string.settings_advanced to Icons.Advanced
                    SettingsPage.Account -> Res.string.settings_account to Icons.User
                    SettingsPage.About -> Res.string.settings_about to Icons.About
                }
                SettingsCategory(
                    stringResource(name),
                    icon,
                    selected = page == state.page,
                    onClick = { actions.showPage(page) },
                    Modifier.focusMemory(focus, categoryKey(page)).onFocusChanged { if (it.isFocused) actions.showPage(page) },
                )
            }
        }
        Box(Modifier.offset(x = 548.bp, y = 134.bp).size(1.bp, 892.bp).background(Colors.WindowBorder))
        // The right side follows the category: the old page and the new one cross (AnTab).
        Crossfade(state.page, { it }, LocalMotion.current.tabCrossing(), Modifier.fillMaxSize()) { page ->
            when (page) {
                SettingsPage.Display -> Display(state, actions, focus)
                SettingsPage.Screensaver -> Screensaver(state, actions, focus)
                SettingsPage.Advanced -> Advanced(state, actions, focus)
                SettingsPage.Account -> Account(state, actions, focus)
                SettingsPage.About -> About(state, actions, focus)
            }
        }
        EventToast(state.signOutFailed.takeIf { it }, { toast }, actions::toastShown)
        val updateToast = updateFailureToast(state)
        EventToast(state.update?.failure, { updateToast }, actions::updateToastShown)
        AboutWindows(state, actions)
        WindowHost(state.pickAnimations) {
            ChoiceWindow(
                stringResource(Res.string.settings_animations),
                stringResource(Res.string.settings_animations_window_text),
                listOf(stringResource(Res.string.settings_animations_normal), stringResource(Res.string.settings_animations_minimal_choice)),
                state.animations.ordinal,
                { actions.chooseAnimations(Animations.entries[it]) },
            )
        }
        WindowHost(state.saverWindow) { window -> SaverChoices(window, state, actions) }
        HdrWindows(state, actions)
        WindowHost(state.askSignOut) {
            ConfirmWindow(
                stringResource(Res.string.settings_sign_out_title),
                stringResource(Res.string.settings_sign_out_ask, state.userName),
                stringResource(Res.string.settings_sign_out),
                actions::confirmSignOut,
                actions::cancelSignOut,
                width = 680,
            )
        }
    }
    LaunchedEffect(window) {
        // At first, and when a window closes: the element focused last.
        if (!window && !focus.focus()) focus.focus(categoryKey(state.page))
    }
}

@Composable
private fun Display(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) = Page(stringResource(Res.string.settings_display)) {
    SettingsSection(stringResource(Res.string.settings_on_screen)) {
        SettingRow(
            stringResource(Res.string.settings_animations),
            stringResource(Res.string.settings_animations_text),
            actions::pickAnimations,
            Modifier.focusMemory(focus, "animations"),
            value = stringResource(
                when (state.animations) {
                    Animations.Normal -> Res.string.settings_animations_normal
                    Animations.Minimal -> Res.string.settings_animations_minimal
                },
            ),
            arrow = true,
            selected = state.pickAnimations,
        )
    }
}

@Composable
private fun Screensaver(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) = Page(stringResource(Res.string.settings_screensaver)) {
    val saver = state.saver
    SettingsSection(stringResource(Res.string.settings_screensaver)) {
        Switch(Res.string.settings_screensaver, Res.string.settings_saver_text, saver.inApp, "saver", focus) { actions.changeScreensaver { it.copy(inApp = !it.inApp) } }
        SettingRow(
            stringResource(Res.string.settings_saver_start),
            stringResource(Res.string.settings_saver_start_text),
            { actions.openSaverWindow(SaverWindow.StartAfter) },
            Modifier.focusMemory(focus, "saver-start"),
            value = stringResource(START_AFTER.firstOrNull { it.first == saver.startAfter }?.second ?: Res.string.settings_saver_5m),
            arrow = true,
            selected = state.saverWindow == SaverWindow.StartAfter,
            divider = true,
        )
        Switch(Res.string.settings_saver_high_resolution, Res.string.settings_saver_high_resolution_text, saver.highResolution, "saver-resolution", focus) {
            actions.changeScreensaver { it.copy(highResolution = !it.highResolution) }
        }
        Switch(Res.string.settings_saver_logo, Res.string.settings_saver_logo_text, saver.logo, "saver-logo", focus) { actions.changeScreensaver { it.copy(logo = !it.logo) } }
        Switch(Res.string.settings_saver_move_clock, Res.string.settings_saver_move_clock_text, saver.moveClock, "saver-clock", focus) {
            actions.changeScreensaver { it.copy(moveClock = !it.moveClock) }
        }
        val used = state.libraries?.count { it.id !in saver.excludedLibraries }
        SettingRow(
            stringResource(Res.string.settings_saver_libraries),
            stringResource(Res.string.settings_saver_libraries_text),
            { actions.openSaverWindow(SaverWindow.Libraries) },
            Modifier.focusMemory(focus, "saver-libraries"),
            value = when {
                saver.excludedLibraries.isEmpty() -> stringResource(Res.string.settings_saver_all_libraries)
                used == null -> null
                used == state.libraries?.size -> stringResource(Res.string.settings_saver_all_libraries)
                else -> pluralStringResource(Res.plurals.settings_saver_some_libraries, used, used)
            },
            arrow = true,
            selected = state.saverWindow == SaverWindow.Libraries,
            divider = true,
        )
        SettingRow(
            stringResource(Res.string.settings_saver_age),
            stringResource(Res.string.settings_saver_age_text),
            { actions.openSaverWindow(SaverWindow.Age) },
            Modifier.focusMemory(focus, "saver-age"),
            value = ageText(saver.maxAge),
            arrow = true,
            selected = state.saverWindow == SaverWindow.Age,
        )
    }
}

/** An on/off setting: OK switches it on the row, no window (HandSettings). */
@Composable
private fun Switch(name: StringResource, description: StringResource, on: Boolean, key: String, focus: FocusMemory, onClick: () -> Unit) = SettingRow(
    stringResource(name),
    stringResource(description),
    onClick,
    Modifier.focusMemory(focus, key),
    value = stringResource(if (on) Res.string.settings_on else Res.string.settings_off),
    divider = true,
)

@Composable
private fun SaverChoices(window: SaverWindow, state: SettingsUiState, actions: SettingsActions) {
    val saver = state.saver
    when (window) {
        SaverWindow.StartAfter -> ChoiceWindow(
            stringResource(Res.string.settings_saver_start),
            stringResource(Res.string.settings_saver_start_text),
            START_AFTER.map { stringResource(it.second) },
            START_AFTER.indexOfFirst { it.first == saver.startAfter },
            { i ->
                actions.changeScreensaver { it.copy(startAfter = START_AFTER[i].first) }
                actions.closeSaverWindow()
            },
        )
        SaverWindow.Libraries -> {
            val libraries = state.libraries.orEmpty()
            ChoiceWindow(
                stringResource(Res.string.settings_saver_libraries),
                stringResource(Res.string.settings_saver_libraries_window_text),
                libraries.map { it.name },
                0,
                { actions.toggleLibrary(libraries[it].id) },
                checked = { libraries[it].id !in saver.excludedLibraries },
            )
        }
        SaverWindow.Age -> {
            // The server's ages, and the one chosen even when the server's list has changed since.
            val ages = (state.ages + listOfNotNull(saver.maxAge)).distinct().sorted() + null
            ChoiceWindow(
                stringResource(Res.string.settings_saver_age),
                stringResource(Res.string.settings_saver_age_text),
                ages.map { ageText(it) },
                ages.indexOf(saver.maxAge),
                { i ->
                    actions.changeScreensaver { it.copy(maxAge = ages[i]) }
                    actions.closeSaverWindow()
                },
            )
        }
    }
}

/** "All ages" for 0, "Up to 12", "No limit" for null (HandSettings). */
@Composable
private fun ageText(age: Int?): String = when (age) {
    null -> stringResource(Res.string.settings_saver_no_limit)
    0 -> stringResource(Res.string.settings_saver_all_ages)
    else -> stringResource(Res.string.settings_saver_up_to, age)
}

/** The choices of "Start after" (board SetSaverStart). */
private val START_AFTER = listOf(
    30.seconds to Res.string.settings_saver_30s,
    1.minutes to Res.string.settings_saver_1m,
    150.seconds to Res.string.settings_saver_2m30,
    5.minutes to Res.string.settings_saver_5m,
    10.minutes to Res.string.settings_saver_10m,
    15.minutes to Res.string.settings_saver_15m,
    30.minutes to Res.string.settings_saver_30m,
)

@Composable
private fun Account(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) = Page(stringResource(Res.string.settings_account)) {
    SettingsSection(stringResource(Res.string.settings_signed_in)) {
        SettingRow(
            stringResource(Res.string.settings_user),
            stringResource(Res.string.settings_user_text),
            {},
            Modifier.focusMemory(focus, "user"),
            value = state.userName,
            divider = true,
        )
        SettingRow(
            stringResource(Res.string.settings_server),
            stringResource(Res.string.settings_server_text),
            {},
            Modifier.focusMemory(focus, "server"),
            value = state.serverName,
        )
    }
    SettingsSection(stringResource(Res.string.settings_sign_in)) {
        SettingRow(
            stringResource(Res.string.settings_switch_user),
            stringResource(Res.string.settings_switch_user_text),
            actions::switchUser,
            Modifier.focusMemory(focus, "switch-user"),
            arrow = true,
            divider = true,
        )
        SettingRow(
            stringResource(Res.string.settings_sign_out),
            stringResource(Res.string.settings_sign_out_text),
            actions::signOut,
            Modifier.focusMemory(focus, "sign-out"),
            selected = state.askSignOut,
        )
    }
}

/** The right side: the category's name and its sections. */
@Composable
// Include the offsets in the crossfade layer bounds so fading does not clip the page.
internal fun Page(title: String, sections: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) {
    BasicText(title, Modifier.offset(x = 612.bp, y = 134.bp), style = Type.SettingsCategoryTitle)
    Column(Modifier.offset(x = 612.bp, y = 226.bp).width(1212.bp), verticalArrangement = Arrangement.spacedBy(24.bp)) { sections() }
}

private fun categoryKey(page: SettingsPage) = "category:${page.name}"
