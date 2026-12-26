package dev.naison.crossfin.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.naison.crossfin.core.Animations
import dev.naison.crossfin.core.ClockSetting
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.ScreensaverSettings
import dev.naison.crossfin.core.TimeFormat
import dev.naison.crossfin.ui.FocusMemory
import dev.naison.crossfin.ui.design.ChoiceWindow
import dev.naison.crossfin.ui.design.LocalTouch
import dev.naison.crossfin.ui.design.SettingRow
import dev.naison.crossfin.ui.design.SettingsSection
import dev.naison.crossfin.ui.design.clockText
import dev.naison.crossfin.ui.focusMemory
import dev.naison.crossfin.ui.resources.Res
import dev.naison.crossfin.ui.resources.clock_am
import dev.naison.crossfin.ui.resources.clock_pm
import dev.naison.crossfin.ui.resources.settings_always
import dev.naison.crossfin.ui.resources.settings_animations
import dev.naison.crossfin.ui.resources.settings_animations_minimal
import dev.naison.crossfin.ui.resources.settings_animations_normal
import dev.naison.crossfin.ui.resources.settings_animations_text
import dev.naison.crossfin.ui.resources.settings_backgrounds
import dev.naison.crossfin.ui.resources.settings_backgrounds_text
import dev.naison.crossfin.ui.resources.settings_clock
import dev.naison.crossfin.ui.resources.settings_clock_browsing
import dev.naison.crossfin.ui.resources.settings_clock_playback
import dev.naison.crossfin.ui.resources.settings_clock_text
import dev.naison.crossfin.ui.resources.settings_display
import dev.naison.crossfin.ui.resources.settings_episode_badge
import dev.naison.crossfin.ui.resources.settings_episode_badge_text
import dev.naison.crossfin.ui.resources.settings_never
import dev.naison.crossfin.ui.resources.settings_on_screen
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
import dev.naison.crossfin.ui.resources.settings_time_12
import dev.naison.crossfin.ui.resources.settings_time_12_name
import dev.naison.crossfin.ui.resources.settings_time_24
import dev.naison.crossfin.ui.resources.settings_time_24_name
import dev.naison.crossfin.ui.resources.settings_time_format
import dev.naison.crossfin.ui.resources.settings_time_format_text
import dev.naison.crossfin.ui.resources.settings_time_format_window_text
import dev.naison.crossfin.ui.resources.settings_time_system
import dev.naison.crossfin.ui.resources.settings_watched_badges
import dev.naison.crossfin.ui.resources.settings_watched_badges_text
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Settings › Display: "On screen" (boards SetDisplay, SetClock, SetTimeFormat, SetAnim), then
 * "Screensaver" (SetDisplayEnd).
 */
@Composable
internal fun Display(state: SettingsUiState, actions: SettingsActions, focus: FocusMemory) =
    Page(stringResource(Res.string.settings_display)) {
        val display = state.display
        // A phone or a tablet has no clock and no screensaver (tablet rules, "Removed").
        val touch = LocalTouch.current
        SettingsSection(stringResource(Res.string.settings_on_screen)) {
            if (!touch) {
                ChoiceRow(
                    Res.string.settings_clock,
                    Res.string.settings_clock_text,
                    stringResource(clockName(display.clock)),
                    SettingWindow.Clock,
                    "clock",
                    state.window,
                    actions,
                    focus,
                )
                TimeFormatRow(display.timeFormat, state.window, actions, focus)
            }
            Switch(
                Res.string.settings_watched_badges,
                Res.string.settings_watched_badges_text,
                display.watchedBadges,
                "watched-badges",
                focus,
            ) {
                actions.changeDisplay { it.copy(watchedBadges = !it.watchedBadges) }
            }
            Switch(
                Res.string.settings_episode_badge,
                Res.string.settings_episode_badge_text,
                display.episodeCountBadge,
                "episode-badge",
                focus,
            ) {
                actions.changeDisplay { it.copy(episodeCountBadge = !it.episodeCountBadge) }
            }
            Switch(
                Res.string.settings_backgrounds,
                Res.string.settings_backgrounds_text,
                display.backgroundImages,
                "backgrounds",
                focus,
            ) {
                actions.changeDisplay { it.copy(backgroundImages = !it.backgroundImages) }
            }
            SettingRow(
                stringResource(Res.string.settings_animations),
                stringResource(Res.string.settings_animations_text),
                actions::pickAnimations,
                Modifier.focusMemory(focus, "animations"),
                value =
                    stringResource(
                        when (state.animations) {
                            Animations.Normal -> Res.string.settings_animations_normal
                            Animations.Minimal -> Res.string.settings_animations_minimal
                        },
                    ),
                arrow = true,
                selected = state.pickAnimations,
            )
        }
        if (!touch)
            ScreensaverSection(state.saver, state.libraries, state.saverWindow, actions, focus)
    }

@Composable
private fun TimeFormatRow(
    format: TimeFormat,
    open: SettingWindow?,
    actions: SettingsActions,
    focus: FocusMemory,
) =
    SettingRow(
        stringResource(Res.string.settings_time_format),
        stringResource(Res.string.settings_time_format_text, sampleTime(true), sampleTime(false)),
        { actions.openWindow(SettingWindow.TimeFormat) },
        Modifier.focusMemory(focus, "time-format"),
        value = timeFormatName(format, sample = false),
        arrow = true,
        selected = open == SettingWindow.TimeFormat,
        divider = true,
    )

/** The windows of "Clock" (SetClock) and "Time format" (SetTimeFormatPick). */
@Composable
internal fun DisplayWindow(
    window: SettingWindow.Display,
    state: SettingsUiState,
    actions: SettingsActions,
) {
    when (window) {
        SettingWindow.Clock ->
            Choices(
                Res.string.settings_clock,
                Res.string.settings_clock_text,
                ClockSetting.entries,
                state.display.clock,
                actions,
                { stringResource(clockName(it)) },
            ) { clock ->
                actions.changeDisplay { it.copy(clock = clock) }
            }
        SettingWindow.TimeFormat ->
            Choices(
                Res.string.settings_time_format,
                Res.string.settings_time_format_window_text,
                TimeFormat.entries,
                state.display.timeFormat,
                actions,
                { timeFormatName(it, sample = true) },
            ) { format ->
                actions.changeDisplay { it.copy(timeFormat = format) }
            }
    }
}

private fun clockName(clock: ClockSetting): StringResource =
    when (clock) {
        ClockSetting.Always -> Res.string.settings_always
        ClockSetting.WhileBrowsing -> Res.string.settings_clock_browsing
        ClockSetting.DuringPlayback -> Res.string.settings_clock_playback
        ClockSetting.Never -> Res.string.settings_never
    }

/**
 * "Same as the TV", "24-hour", "12-hour"; with [sample], the time 21:47 written that way
 * (SetTimeFormatPick).
 */
@Composable
private fun timeFormatName(format: TimeFormat, sample: Boolean): String =
    when (format) {
        TimeFormat.System -> stringResource(Res.string.settings_time_system)
        TimeFormat.Hours24 ->
            if (sample) stringResource(Res.string.settings_time_24, sampleTime(true))
            else stringResource(Res.string.settings_time_24_name)
        TimeFormat.Hours12 ->
            if (sample) stringResource(Res.string.settings_time_12, sampleTime(false))
            else stringResource(Res.string.settings_time_12_name)
    }

/** 21:47, as the boards write it: "21:47" or "9:47 PM". */
@Composable
private fun sampleTime(h24: Boolean) =
    clockText(
        SAMPLE_MINUTE,
        h24,
        stringResource(Res.string.clock_am),
        stringResource(Res.string.clock_pm),
    )

private const val SAMPLE_MINUTE = 21 * 60 + 47

/**
 * The "Screensaver" section (SetDisplay, SetSaverStart, SetDisplayLibs, SetSaverAge), with the rows
 * decided in issue #31.
 */
@Composable
private fun ScreensaverSection(
    saver: ScreensaverSettings,
    libraries: List<Library>?,
    open: SaverWindow?,
    actions: SettingsActions,
    focus: FocusMemory,
) {
    SettingsSection(stringResource(Res.string.settings_screensaver)) {
        Switch(
            Res.string.settings_screensaver,
            Res.string.settings_saver_text,
            saver.inApp,
            "saver",
            focus,
        ) {
            actions.changeScreensaver { it.copy(inApp = !it.inApp) }
        }
        SettingRow(
            stringResource(Res.string.settings_saver_start),
            stringResource(Res.string.settings_saver_start_text),
            { actions.openSaverWindow(SaverWindow.StartAfter) },
            Modifier.focusMemory(focus, "saver-start"),
            value =
                stringResource(
                    (START_AFTER.firstOrNull { it.first == saver.startAfter }
                            ?: START_AFTER.first())
                        .second,
                ),
            arrow = true,
            selected = open == SaverWindow.StartAfter,
            divider = true,
        )
        Switch(
            Res.string.settings_saver_high_resolution,
            Res.string.settings_saver_high_resolution_text,
            saver.highResolution,
            "saver-resolution",
            focus,
        ) {
            actions.changeScreensaver { it.copy(highResolution = !it.highResolution) }
        }
        Switch(
            Res.string.settings_saver_logo,
            Res.string.settings_saver_logo_text,
            saver.logo,
            "saver-logo",
            focus,
        ) {
            actions.changeScreensaver { it.copy(logo = !it.logo) }
        }
        Switch(
            Res.string.settings_saver_move_clock,
            Res.string.settings_saver_move_clock_text,
            saver.moveClock,
            "saver-clock",
            focus,
        ) {
            actions.changeScreensaver { it.copy(moveClock = !it.moveClock) }
        }
        val used = libraries?.count { it.id !in saver.excludedLibraries }
        SettingRow(
            stringResource(Res.string.settings_saver_libraries),
            stringResource(Res.string.settings_saver_libraries_text),
            { actions.openSaverWindow(SaverWindow.Libraries) },
            Modifier.focusMemory(focus, "saver-libraries"),
            value =
                when {
                    saver.excludedLibraries.isEmpty() ->
                        stringResource(Res.string.settings_saver_all_libraries)
                    used == null -> null
                    used == libraries.size ->
                        stringResource(Res.string.settings_saver_all_libraries)
                    else ->
                        pluralStringResource(Res.plurals.settings_saver_some_libraries, used, used)
                },
            arrow = true,
            selected = open == SaverWindow.Libraries,
            divider = true,
        )
        SettingRow(
            stringResource(Res.string.settings_saver_age),
            stringResource(Res.string.settings_saver_age_text),
            { actions.openSaverWindow(SaverWindow.Age) },
            Modifier.focusMemory(focus, "saver-age"),
            value = ageText(saver.maxAge),
            arrow = true,
            selected = open == SaverWindow.Age,
        )
    }
}

@Composable
internal fun SaverChoices(window: SaverWindow, state: SettingsUiState, actions: SettingsActions) {
    val saver = state.saver
    when (window) {
        SaverWindow.StartAfter ->
            ChoiceWindow(
                stringResource(Res.string.settings_saver_start),
                stringResource(Res.string.settings_saver_start_text),
                START_AFTER.map { stringResource(it.second) },
                // A time that is not a choice counts as the first one, as on the row.
                START_AFTER.indexOfFirst { it.first == saver.startAfter }.coerceAtLeast(0),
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
private fun ageText(age: Int?): String =
    when (age) {
        null -> stringResource(Res.string.settings_saver_no_limit)
        0 -> stringResource(Res.string.settings_saver_all_ages)
        else -> stringResource(Res.string.settings_saver_up_to, age)
    }

/** The choices of "Start after" (board SetSaverStart). */
private val START_AFTER =
    listOf(
        30.seconds to Res.string.settings_saver_30s,
        1.minutes to Res.string.settings_saver_1m,
        150.seconds to Res.string.settings_saver_2m30,
        5.minutes to Res.string.settings_saver_5m,
        10.minutes to Res.string.settings_saver_10m,
        15.minutes to Res.string.settings_saver_15m,
        30.minutes to Res.string.settings_saver_30m,
    )
