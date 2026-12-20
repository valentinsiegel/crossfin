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
import org.jetbrains.compose.resources.stringResource

/**
 * Settings with the categories built so far: Display, with "Animations" only, and Account (boards
 * SetAnim, SetAnimPick, SetAccount, SetSignOutAsk). The right side follows the focused category
 * (SetNav). Back leaves Settings, or closes the window open. Focus starts on the category shown.
 */
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory = rememberFocusMemory()) {
    val window = state.askSignOut || state.pickAnimations
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = window,
        onBackCompleted = { if (state.pickAnimations) actions.closeAnimations() else actions.cancelSignOut() },
    )
    val toast = ToastData(stringResource(Res.string.toast_cant_sign_out), stringResource(Res.string.toast_server_no_answer))
    Box(Modifier.fillMaxSize()) {
        TopBar(TimeFormat.System, onBack = actions::back)
        BasicText(stringResource(Res.string.settings), Modifier.offset(x = 96.bp, y = 134.bp), style = Type.SettingsTitle)
        Column(Modifier.offset(x = 96.bp, y = 238.bp).width(400.bp).focusRestorer()) {
            SettingsPage.entries.forEach { page ->
                val (name, icon) = when (page) {
                    SettingsPage.Display -> Res.string.settings_display to Icons.Display
                    SettingsPage.Account -> Res.string.settings_account to Icons.User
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
                SettingsPage.Account -> Account(state, actions, focus)
            }
        }
        EventToast(state.signOutFailed.takeIf { it }, { toast }, actions::toastShown)
        WindowHost(state.pickAnimations) {
            ChoiceWindow(
                stringResource(Res.string.settings_animations),
                stringResource(Res.string.settings_animations_window_text),
                listOf(stringResource(Res.string.settings_animations_normal), stringResource(Res.string.settings_animations_minimal_choice)),
                state.animations.ordinal,
                { actions.chooseAnimations(Animations.entries[it]) },
            )
        }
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
private fun Page(title: String, sections: @Composable () -> Unit) {
    BasicText(title, Modifier.offset(x = 612.bp, y = 134.bp), style = Type.SettingsCategoryTitle)
    Column(Modifier.offset(x = 612.bp, y = 226.bp).width(1212.bp), verticalArrangement = Arrangement.spacedBy(24.bp)) { sections() }
}

private fun categoryKey(page: SettingsPage) = "category:${page.name}"
