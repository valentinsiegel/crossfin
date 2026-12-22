package dev.naison.crossfin.ui.settings

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.AnFocus
import dev.naison.crossfin.ui.design.ChoiceWindow
import dev.naison.crossfin.ui.design.Colors
import dev.naison.crossfin.ui.design.ConfirmWindow
import dev.naison.crossfin.ui.design.Crossfade
import dev.naison.crossfin.ui.design.EventToast
import dev.naison.crossfin.ui.design.Icons
import dev.naison.crossfin.ui.design.LocalMotion
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.SettingsCategory
import dev.naison.crossfin.ui.design.ToastData
import dev.naison.crossfin.ui.design.TopBar
import dev.naison.crossfin.ui.design.Type
import dev.naison.crossfin.ui.design.WindowHost
import dev.naison.crossfin.ui.design.bp
import dev.naison.crossfin.ui.design.rememberSlide
import dev.naison.crossfin.ui.design.tabCrossing
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.settings
import dev.naison.crossfin.ui.resources.settings_about
import dev.naison.crossfin.ui.resources.settings_account
import dev.naison.crossfin.ui.resources.settings_advanced
import dev.naison.crossfin.ui.resources.settings_animations
import dev.naison.crossfin.ui.resources.settings_animations_minimal_choice
import dev.naison.crossfin.ui.resources.settings_animations_normal
import dev.naison.crossfin.ui.resources.settings_animations_window_text
import dev.naison.crossfin.ui.resources.settings_audio
import dev.naison.crossfin.ui.resources.settings_display
import dev.naison.crossfin.ui.resources.settings_home
import dev.naison.crossfin.ui.resources.settings_minutes
import dev.naison.crossfin.ui.resources.settings_off
import dev.naison.crossfin.ui.resources.settings_on
import dev.naison.crossfin.ui.resources.settings_playback
import dev.naison.crossfin.ui.resources.settings_seconds
import dev.naison.crossfin.ui.resources.settings_sign_out
import dev.naison.crossfin.ui.resources.settings_sign_out_ask
import dev.naison.crossfin.ui.resources.settings_sign_out_title
import dev.naison.crossfin.ui.resources.settings_subtitles
import dev.naison.crossfin.ui.resources.toast_cant_sign_out
import dev.naison.crossfin.ui.resources.toast_server_no_answer
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration

/**
 * Settings: Playback, Subtitles, Audio, Home screen, Display, Advanced, Account and About (boards SetNav to
 * SetAdvClear, SetAbout…). The right side follows the focused category (SetNav) and scrolls with the focus. Back
 * leaves Settings, or closes the window open. Focus starts on the category shown.
 */
@Composable
fun SettingsScreen(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory = rememberFocusMemory()) {
    val window = state.askSignOut || state.pickAnimations || state.saverWindow != null || state.whatsNew || state.update?.window != null ||
        state.hdrWindow || state.window != null
    NavigationBackHandler(
        rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = window,
        onBackCompleted = {
            when {
                state.hdrPick != null -> actions.closeHdrPick()
                state.hdrWindow -> actions.closeHdr()
                state.window != null -> actions.closeWindow()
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
        TopBar(onBack = actions::back)
        BasicText(stringResource(Res.string.settings), Modifier.offset(x = 96.bp, y = 134.bp), style = Type.SettingsTitle)
        // Left from the page and Down from the top bar go to the category shown, not to the nearest one (SetNav).
        val shown = focus.requester(categoryKey(state.page))
        Column(
            Modifier.offset(x = 96.bp, y = 238.bp).width(400.bp)
                .focusProperties {
                    onEnter = { if (requestedFocusDirection == FocusDirection.Left || requestedFocusDirection == FocusDirection.Down) shown.requestFocus() }
                }
                .focusGroup(),
        ) {
            SettingsPage.entries.forEach { page ->
                val (name, icon) = when (page) {
                    SettingsPage.Playback -> Res.string.settings_playback to Icons.Playback
                    SettingsPage.Subtitles -> Res.string.settings_subtitles to Icons.Subtitles
                    SettingsPage.Audio -> Res.string.settings_audio to Icons.Audio
                    SettingsPage.Home -> Res.string.settings_home to Icons.Home
                    SettingsPage.Display -> Res.string.settings_display to Icons.Display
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
        // The right side follows the category: the old page and the new one cross (AnTab). The old page keeps the
        // state it had, so it is not composed again at each category change.
        Crossfade(state, { it.page }, LocalMotion.current.tabCrossing(), Modifier.fillMaxSize()) { shown ->
            when (shown.page) {
                SettingsPage.Playback -> Playback(shown, actions, focus)
                SettingsPage.Subtitles -> Subtitles(shown, actions, focus)
                SettingsPage.Audio -> Audio(shown, actions, focus)
                SettingsPage.Home -> HomeScreenPage(shown, actions, focus)
                SettingsPage.Display -> Display(shown, actions, focus)
                SettingsPage.Advanced -> Advanced(shown, actions, focus)
                SettingsPage.Account -> Account(shown, actions, focus)
                SettingsPage.About -> About(shown, actions, focus)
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
        WindowHost(state.window) { window -> SettingWindows(window, state, actions) }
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

/** The window of [window], open over its setting. */
@Composable
private fun SettingWindows(window: SettingWindow, state: SettingsUiState, actions: SettingsActions) {
    when (window) {
        SettingWindow.StillWatching, is SettingWindow.Segment, SettingWindow.SkipButtonTime, SettingWindow.VideoQuality,
        SettingWindow.PictureFit, SettingWindow.JumpLength, SettingWindow.ResumeEarlier,
        -> PlaybackWindow(window, state, actions)
        SettingWindow.SubtitleLanguage, SettingWindow.TextSize, SettingWindow.TextColour, SettingWindow.Background, SettingWindow.Position,
        SettingWindow.AudioLanguage, SettingWindow.SoundOutput,
        -> LanguageWindow(window, state, actions)
        SettingWindow.Rows, SettingWindow.KeepInContinueWatching -> HomeWindow(window, state, actions)
        SettingWindow.Clock, SettingWindow.TimeFormat -> DisplayWindow(window, state, actions)
        SettingWindow.AutoSignIn -> AutoSignInWindow(state, actions)
        SettingWindow.H264Level, SettingWindow.HevcLevel, is SettingWindow.PassthroughChoice, SettingWindow.ImageCacheSize, SettingWindow.ClearImageCache,
        -> AdvancedWindow(window, state, actions)
    }
}

/**
 * The right side: the category's name and its sections. The sections scroll so that the focused line shows with
 * its section's title (SetPlayEnd); their end stops 54 px above the bottom of the screen. The scroll position
 * jumps and only the drawing slides from where it was, in [AnFocus.NORMAL] with the focus ring, at Normal after
 * an arrow key (owner's rule: snappier than HandNew9); a held key jumps. A dark fade covers the top when lines are
 * hidden above, the bottom when lines are hidden below.
 */
@Composable
// Include the offsets in the crossfade layer bounds so fading does not clip the page.
internal fun Page(title: String, sections: @Composable () -> Unit) = Box(Modifier.fillMaxSize()) {
    BasicText(title, Modifier.offset(x = 612.bp, y = 134.bp), style = Type.SettingsCategoryTitle)
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val spec = remember(density) { PageScroll(with(density) { FOCUS_TOP.toPx() }, with(density) { FOCUS_BOTTOM.toPx() }) }
    val slide = rememberSlide(AnFocus.NORMAL)
    Box(Modifier.offset(x = 572.bp, y = 210.bp).size(1292.bp, 870.bp)) {
        CompositionLocalProvider(LocalBringIntoViewSpec provides spec) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll)
                    // Drawn, not laid out, where it was: the next focus move measures from the real place.
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints)
                        layout(placeable.width, placeable.height) {
                            slide.moveTo(-scroll.value.toFloat())
                            placeable.place(0, 0)
                        }
                    }
                    .drawWithContent { translate(top = slide.offset) { this@drawWithContent.drawContent() } }
                    .padding(start = 40.bp, top = 16.bp, end = 40.bp, bottom = 54.bp),
                verticalArrangement = Arrangement.spacedBy(24.bp),
            ) { sections() }
        }
        if (scroll.value > 0) Box(Modifier.fillMaxWidth().height(56.bp).background(Brush.verticalGradient(listOf(Color.Black, Color.Transparent))))
        if (scroll.canScrollForward) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(88.bp).background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black))))
        }
    }
}

/**
 * How a settings page scrolls to the focused line: at once, as little as it takes to show it [top] px under the
 * page's top (with its section's title above the first line) and [bottom] px over its end (with the end of the
 * last section). An animated spec would not keep its time: the scroll restarts it at each frame from where it is.
 */
private class PageScroll(private val top: Float, private val bottom: Float) : BringIntoViewSpec {
    @Suppress("OVERRIDE_DEPRECATION")
    override val scrollAnimationSpec: AnimationSpec<Float> = snap()

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = when {
        offset < top -> offset - top
        offset + size > containerSize - bottom -> offset + size - (containerSize - bottom)
        else -> 0f
    }
}

/** Room kept above a focused line: the page's top space, its section's title and the space under it. */
private val FOCUS_TOP = (16 + 77).bp

/** Room kept under a focused line: the end of its section and the page's bottom space. */
private val FOCUS_BOTTOM = (17 + 54).bp

/** An on/off setting: OK switches it on the row, no window (HandSettings). */
@Composable
internal fun Switch(name: StringResource, description: StringResource, on: Boolean, key: String, focus: FocusMemory, divider: Boolean = true, onClick: () -> Unit) =
    SettingRow(
        stringResource(name),
        stringResource(description),
        onClick,
        Modifier.focusMemory(focus, key),
        value = stringResource(if (on) Res.string.settings_on else Res.string.settings_off),
        divider = divider,
        toggle = on,
    )

/** A setting with choices: OK opens its [window] (HandSettings); outlined while it is open. [value] null until known. */
@Composable
internal fun ChoiceRow(
    name: StringResource,
    description: StringResource,
    value: String?,
    window: SettingWindow,
    key: String,
    state: SettingsUiState,
    actions: SettingsActions,
    focus: FocusMemory,
    divider: Boolean = true,
) = SettingRow(
    stringResource(name),
    stringResource(description),
    { actions.openWindow(window) },
    Modifier.focusMemory(focus, key),
    value = value,
    arrow = true,
    selected = state.window == window,
    divider = divider,
)

/**
 * The choices window of a setting: one line per value of [values], [label] its text; OK on one calls [choose] and
 * closes the window (NavWin). A [current] value not in [values] counts as the first one. The other parameters are
 * those of [ChoiceWindow].
 */
@Composable
internal fun <T> Choices(
    title: StringResource,
    text: StringResource,
    values: List<T>,
    current: T,
    actions: SettingsActions,
    label: @Composable (T) -> String,
    details: List<String?> = emptyList(),
    swatches: List<Color> = emptyList(),
    preview: (@Composable (Int) -> Unit)? = null,
    choose: (T) -> Unit,
) = ChoiceWindow(
    stringResource(title),
    stringResource(text),
    values.map { label(it) },
    values.indexOf(current).coerceAtLeast(0),
    { i ->
        choose(values[i])
        actions.closeWindow()
    },
    details = details,
    swatches = swatches,
    preview = preview,
)

/** "On" or "Off". */
@Composable
internal fun onOff(on: Boolean) = stringResource(if (on) Res.string.settings_on else Res.string.settings_off)

/** "5 seconds", "1 minute", "2 minutes"; [zero] for no time. */
@Composable
internal fun durationText(duration: Duration, zero: StringResource = Res.string.settings_off): String {
    val seconds = duration.inWholeSeconds.toInt()
    return when {
        seconds == 0 -> stringResource(zero)
        seconds % 60 == 0 -> pluralStringResource(Res.plurals.settings_minutes, seconds / 60, seconds / 60)
        else -> pluralStringResource(Res.plurals.settings_seconds, seconds, seconds)
    }
}

private fun categoryKey(page: SettingsPage) = "category:${page.name}"
