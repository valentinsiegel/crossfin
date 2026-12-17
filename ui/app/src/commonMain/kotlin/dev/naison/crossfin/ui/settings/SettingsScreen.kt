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
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.ToastHost
import dev.naison.crossfin.ui.design.ToastState
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.bp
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
 * Settings with its one category built, Account (boards SetAccount, SetSignOutAsk). Back leaves
 * Settings, or closes the "Sign out?" window. Focus starts on the category.
 */
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, onBack: () -> Unit, focus: FocusMemory = rememberFocusMemory(CATEGORY)) {
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), isBackEnabled = state.askSignOut, onBackCompleted = actions::cancelSignOut)
    val toasts = remember { ToastState() }
    val toastTitle = stringResource(Res.string.toast_cant_sign_out)
    val toastText = stringResource(Res.string.toast_server_no_answer)
    LaunchedEffect(state.signOutFailed) {
        if (!state.signOutFailed) return@LaunchedEffect
        toasts.show(ToastData(toastTitle, toastText))
        actions.toastShown()
    }
    Box(Modifier.fillMaxSize()) {
        TopBar(TimeFormat.System, onBack = onBack)
        BasicText(stringResource(Res.string.settings), Modifier.offset(x = 96.bp, y = 134.bp), style = Type.SettingsTitle)
        Column(Modifier.offset(x = 96.bp, y = 238.bp).width(400.bp)) {
            SettingsCategory(stringResource(Res.string.settings_account), Icons.User, selected = true, onClick = {}, Modifier.focusMemory(focus, CATEGORY))
        }
        Box(Modifier.offset(x = 548.bp, y = 134.bp).size(1.bp, 892.bp).background(Colors.WindowBorder))
        BasicText(stringResource(Res.string.settings_account), Modifier.offset(x = 612.bp, y = 134.bp), style = Type.SettingsCategoryTitle)
        Column(Modifier.offset(x = 612.bp, y = 226.bp).width(1212.bp), verticalArrangement = Arrangement.spacedBy(24.bp)) {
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
        ToastHost(toasts)
        if (state.askSignOut) {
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
    LaunchedEffect(state.askSignOut) {
        // At first, and when the window closes: the element focused last.
        if (!state.askSignOut) focus.focus()
    }
}

private const val CATEGORY = "category"
