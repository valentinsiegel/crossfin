package dev.naison.crossfin.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AutoSignIn
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.design.deviceText
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings_account
import dev.naison.crossfin.ui.resources.settings_always_ask_password
import dev.naison.crossfin.ui.resources.settings_always_ask_password_text
import dev.naison.crossfin.ui.resources.settings_auto_sign_in
import dev.naison.crossfin.ui.resources.settings_auto_sign_in_text
import dev.naison.crossfin.ui.resources.settings_auto_sign_in_window_text
import dev.naison.crossfin.ui.resources.settings_last_account
import dev.naison.crossfin.ui.resources.settings_off
import dev.naison.crossfin.ui.resources.settings_server
import dev.naison.crossfin.ui.resources.settings_server_text
import dev.naison.crossfin.ui.resources.settings_sign_in
import dev.naison.crossfin.ui.resources.settings_sign_out
import dev.naison.crossfin.ui.resources.settings_sign_out_text
import dev.naison.crossfin.ui.resources.settings_signed_in
import dev.naison.crossfin.ui.resources.settings_switch_user
import dev.naison.crossfin.ui.resources.settings_switch_user_text
import dev.naison.crossfin.ui.resources.settings_user
import dev.naison.crossfin.ui.resources.settings_user_text
import org.jetbrains.compose.resources.stringResource

/** Settings › Account (boards SetAccount, SetAutoSign, SetSignOutAsk). */
@Composable
internal fun Account(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) =
    Page(stringResource(Res.string.settings_account)) {
        SettingsSection(stringResource(Res.string.settings_signed_in)) {
            SettingRow(
                stringResource(Res.string.settings_user),
                stringResource(deviceText(Res.string.settings_user_text)),
                {},
                Modifier.focusMemory(focus, "user"),
                value = state.userName,
                divider = true,
            )
            SettingRow(
                stringResource(Res.string.settings_server),
                stringResource(deviceText(Res.string.settings_server_text)),
                {},
                Modifier.focusMemory(focus, "server"),
                value = state.serverName,
            )
        }
        SettingsSection(stringResource(Res.string.settings_sign_in)) {
            ChoiceRow(
                Res.string.settings_auto_sign_in,
                Res.string.settings_auto_sign_in_text,
                autoSignInName(state.signIn.autoSignIn, state.accounts),
                SettingWindow.AutoSignIn,
                "auto-sign-in",
                state.window,
                actions,
                focus,
            )
            Switch(
                Res.string.settings_always_ask_password,
                Res.string.settings_always_ask_password_text,
                state.signIn.alwaysAskPassword,
                "always-ask-password",
                focus,
            ) {
                actions.changeSignIn { it.copy(alwaysAskPassword = !it.alwaysAskPassword) }
            }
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
                stringResource(deviceText(Res.string.settings_sign_out_text)),
                actions::signOut,
                Modifier.focusMemory(focus, "sign-out"),
                selected = state.askSignOut,
            )
        }
    }

/**
 * "Sign in automatically" (SetAutoSign): "Last used account", one line per account saved on this
 * TV, "Off".
 */
@Composable
internal fun AutoSignInWindow(state: SettingsUiState, actions: SettingsActions) {
    val choices =
        listOf(AutoSignIn.LastUsed) +
            state.accounts.map { AutoSignIn.Account(it.server.id, it.user.id) } +
            AutoSignIn.Off
    // An account no longer saved on this TV counts as the last one used, as its row says.
    Choices(
        Res.string.settings_auto_sign_in,
        Res.string.settings_auto_sign_in_window_text,
        choices,
        state.signIn.autoSignIn,
        actions,
        { autoSignInName(it, state.accounts) },
    ) { choice ->
        actions.changeSignIn { it.copy(autoSignIn = choice) }
    }
}

/** The account's user name; "Last used account" for an account no longer saved on this TV. */
@Composable
private fun autoSignInName(choice: AutoSignIn, accounts: List<Account>): String =
    when (choice) {
        AutoSignIn.LastUsed -> stringResource(Res.string.settings_last_account)
        AutoSignIn.Off -> stringResource(Res.string.settings_off)
        is AutoSignIn.Account ->
            accounts
                .firstOrNull { it.server.id == choice.serverId && it.user.id == choice.userId }
                ?.user
                ?.name ?: stringResource(Res.string.settings_last_account)
    }
