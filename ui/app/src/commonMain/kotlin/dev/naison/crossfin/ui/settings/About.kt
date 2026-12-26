package dev.naison.crossfin.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.RingColors
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.design.TextWindow
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.deviceText
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.cancel
import dev.naison.crossfin.ui.resources.close
import dev.naison.crossfin.ui.resources.settings_about
import dev.naison.crossfin.ui.resources.settings_check_updates
import dev.naison.crossfin.ui.resources.settings_check_updates_text
import dev.naison.crossfin.ui.resources.settings_checking
import dev.naison.crossfin.ui.resources.settings_licences
import dev.naison.crossfin.ui.resources.settings_licences_text
import dev.naison.crossfin.ui.resources.settings_not_checked
import dev.naison.crossfin.ui.resources.settings_server
import dev.naison.crossfin.ui.resources.settings_server_version
import dev.naison.crossfin.ui.resources.settings_server_version_text
import dev.naison.crossfin.ui.resources.settings_this_app
import dev.naison.crossfin.ui.resources.settings_up_to_date
import dev.naison.crossfin.ui.resources.settings_update_automatically
import dev.naison.crossfin.ui.resources.settings_update_automatically_impossible
import dev.naison.crossfin.ui.resources.settings_update_automatically_text
import dev.naison.crossfin.ui.resources.settings_update_found_text
import dev.naison.crossfin.ui.resources.settings_version
import dev.naison.crossfin.ui.resources.settings_version_available
import dev.naison.crossfin.ui.resources.settings_version_text
import dev.naison.crossfin.ui.resources.settings_whats_new
import dev.naison.crossfin.ui.resources.settings_whats_new_text
import dev.naison.crossfin.ui.resources.toast_cant_check_updates
import dev.naison.crossfin.ui.resources.toast_cant_install_update
import dev.naison.crossfin.ui.resources.toast_update_not_installed
import dev.naison.crossfin.ui.resources.toast_update_server_no_answer
import dev.naison.crossfin.ui.resources.update_available_title
import dev.naison.crossfin.ui.resources.update_closes
import dev.naison.crossfin.ui.resources.update_downloading
import dev.naison.crossfin.ui.resources.update_later
import dev.naison.crossfin.ui.resources.update_not_now
import dev.naison.crossfin.ui.resources.update_now
import dev.naison.crossfin.ui.resources.update_open_tv_settings
import dev.naison.crossfin.ui.resources.update_permission_text
import dev.naison.crossfin.ui.resources.update_permission_title
import dev.naison.crossfin.ui.resources.update_updating
import dev.naison.crossfin.ui.resources.update_you_have
import dev.naison.crossfin.ui.resources.whats_new_version
import dev.naison.crossfin.ui.update.UpdateCheck
import dev.naison.crossfin.ui.update.UpdateFailure
import dev.naison.crossfin.ui.update.UpdateState
import dev.naison.crossfin.ui.update.UpdateWindow
import org.jetbrains.compose.resources.stringResource

/**
 * Settings › About (boards SetAbout, SetAboutChecking, SetAboutFound, SetAboutNoAuto). Without
 * updates, as in the debug build, only the versions and the licences show.
 */
@Composable
internal fun About(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) =
    Page(stringResource(Res.string.settings_about)) {
        val update = state.update
        SettingsSection(stringResource(Res.string.settings_this_app)) {
            SettingRow(
                stringResource(Res.string.settings_version),
                stringResource(deviceText(Res.string.settings_version_text)),
                {},
                Modifier.focusMemory(focus, "version"),
                value = state.version,
                divider = true,
            )
            if (update != null) {
                val check = update.check
                val found = check as? UpdateCheck.Available
                SettingRow(
                    stringResource(Res.string.settings_check_updates),
                    stringResource(
                        if (found != null) deviceText(Res.string.settings_update_found_text)
                        else Res.string.settings_check_updates_text,
                    ),
                    actions::checkForUpdates,
                    Modifier.focusMemory(focus, "check-updates"),
                    value =
                        when (check) {
                            UpdateCheck.NotChecked ->
                                stringResource(Res.string.settings_not_checked)
                            UpdateCheck.Checking -> stringResource(Res.string.settings_checking)
                            UpdateCheck.UpToDate -> stringResource(Res.string.settings_up_to_date)
                            is UpdateCheck.Available ->
                                stringResource(
                                    Res.string.settings_version_available,
                                    check.release.versionName,
                                )
                        },
                    arrow = found != null,
                    selected = update.window != null,
                    divider = true,
                    waiting = check == UpdateCheck.Checking,
                    strong = found != null,
                )
                // On a TV that asks to confirm every install: Off, dimmed, with the reason
                // (SetAboutNoAuto).
                SettingRow(
                    stringResource(Res.string.settings_update_automatically),
                    stringResource(
                        if (update.canBeAutomatic) Res.string.settings_update_automatically_text
                        else deviceText(Res.string.settings_update_automatically_impossible),
                    ),
                    actions::toggleAutomaticUpdates,
                    Modifier.focusMemory(focus, "update-automatically"),
                    value = onOff(update.automatic),
                    divider = true,
                    toggle = update.automatic,
                    enabled = update.canBeAutomatic,
                )
                SettingRow(
                    stringResource(Res.string.settings_whats_new),
                    stringResource(Res.string.settings_whats_new_text),
                    actions::openWhatsNew,
                    Modifier.focusMemory(focus, "whats-new"),
                    arrow = true,
                    selected = state.whatsNew,
                    divider = true,
                )
            }
            SettingRow(
                stringResource(Res.string.settings_licences),
                stringResource(Res.string.settings_licences_text),
                actions::openLicences,
                Modifier.focusMemory(focus, "licences"),
                arrow = true,
            )
        }
        SettingsSection(stringResource(Res.string.settings_server)) {
            SettingRow(
                stringResource(Res.string.settings_server_version),
                stringResource(Res.string.settings_server_version_text),
                {},
                Modifier.focusMemory(focus, "server-version"),
                value = state.serverVersion,
            )
        }
    }

/** The windows of Settings › About: SetAboutAsk, SetAboutDownload, SetAboutPerm, SetAboutNew. */
@Composable
internal fun AboutWindows(state: SettingsUiState, actions: SettingsActions) {
    val update = state.update
    val release = (update?.check as? UpdateCheck.Available)?.release
    WindowHost(
        update?.window,
        actions::closeUpdateWindow,
        // A tap beside the window would stop the download.
        closeOnVeil = update?.window != UpdateWindow.Download,
    ) { window ->
        val name = release?.versionName.orEmpty()
        val progress = update?.progress ?: 0
        when (window) {
            UpdateWindow.Ask ->
                AboutWindow(
                    stringResource(Res.string.update_available_title, name),
                    stringResource(Res.string.update_you_have, state.version),
                    listOf(
                        stringResource(Res.string.update_later) to actions::closeUpdateWindow,
                        stringResource(Res.string.update_now) to actions::updateNow,
                    ),
                ) {
                    Notes(release?.notes.orEmpty())
                }
            UpdateWindow.Download ->
                AboutWindow(
                    stringResource(Res.string.update_updating),
                    stringResource(Res.string.update_downloading, name, progress),
                    listOf(stringResource(Res.string.cancel) to actions::closeUpdateWindow),
                    textBottom = 6,
                ) {
                    Box(
                        Modifier.padding(start = 20.bp, top = 6.bp, end = 20.bp)
                            .fillMaxWidth()
                            .height(8.bp)
                            .background(Colors.BarTrack, BAR_SHAPE),
                    ) {
                        Box(
                            Modifier.fillMaxWidth(progress / 100f)
                                .fillMaxHeight()
                                .background(Brush.horizontalGradient(RingColors), BAR_SHAPE),
                        )
                    }
                    BasicText(
                        stringResource(Res.string.update_closes),
                        Modifier.padding(start = 20.bp, top = 14.bp, end = 20.bp),
                        style = Type.FormNote.copy(color = Colors.TextSecondary),
                    )
                }
            UpdateWindow.Permission ->
                AboutWindow(
                    stringResource(Res.string.update_permission_title),
                    stringResource(deviceText(Res.string.update_permission_text)),
                    listOf(
                        stringResource(Res.string.update_not_now) to actions::closeUpdateWindow,
                        stringResource(deviceText(Res.string.update_open_tv_settings)) to
                            actions::openInstallSettings,
                    ),
                    textBottom = 0,
                )
        }
    }
    WindowHost(state.whatsNew, actions::closeWhatsNew) {
        AboutWindow(
            stringResource(Res.string.settings_whats_new),
            stringResource(Res.string.whats_new_version, state.version),
            listOf(stringResource(Res.string.close) to actions::closeWhatsNew),
        ) {
            Notes(update?.notes.orEmpty())
        }
    }
}

/** The toasts of an update that failed (ToastErrors, SetAboutFail). */
@Composable
internal fun updateFailureToast(update: UpdateState?): ToastData? {
    if (update == null) return null
    return when (update.failure) {
        UpdateFailure.Check ->
            ToastData(
                stringResource(Res.string.toast_cant_check_updates),
                stringResource(Res.string.toast_update_server_no_answer),
            )
        UpdateFailure.Install ->
            ToastData(
                stringResource(Res.string.toast_cant_install_update),
                stringResource(
                    Res.string.toast_update_not_installed,
                    (update.check as? UpdateCheck.Available)?.release?.versionName.orEmpty(),
                ),
            )
        null -> null
    }
}

/** The windows of Settings › About are 820 px wide, with more space over their buttons. */
@Composable
private fun AboutWindow(
    title: String,
    text: String,
    buttons: List<Pair<String, () -> Unit>>,
    textBottom: Int = 18,
    content: @Composable ColumnScope.() -> Unit = {},
) =
    TextWindow(
        title,
        text,
        buttons,
        820,
        textBottom = textBottom,
        buttonsTop = 22,
        content = content,
    )

/** The changes of a version, one line each after a grey bullet. */
@Composable
private fun Notes(notes: List<String>) = notes.forEach { note ->
    Row(Modifier.padding(horizontal = 20.bp), horizontalArrangement = Arrangement.spacedBy(14.bp)) {
        BasicText("•", style = Type.WindowLine.copy(color = Colors.TextSecondary))
        BasicText(note, style = Type.WindowLine)
    }
}

private val BAR_SHAPE = RoundedCornerShape(4.bp)
