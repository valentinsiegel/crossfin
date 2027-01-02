package dev.naison.crossfin.core

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

/** "Animations" in Settings › Display (HandNew8). */
enum class Animations {
    Normal,
    Minimal,
}

/**
 * Settings › Screensaver (boards SetSaverStart, SetSaverAge, HandSettings); the defaults are the
 * values drawn. [inApp] and [startAfter] are for the app's own screensaver only; the rest is for
 * both screensavers. [highResolution]: only backdrops at least as large as the TV's screen mode.
 * [excludedLibraries]: the libraries turned off, so that a library added later is used. [maxAge]:
 * titles up to this age rating; null for no limit.
 */
data class ScreensaverSettings(
    val inApp: Boolean = true,
    val startAfter: Duration = 5.minutes,
    val highResolution: Boolean = true,
    val logo: Boolean = false,
    val moveClock: Boolean = true,
    val excludedLibraries: Set<String> = emptySet(),
    val maxAge: Int? = 12,
)

/** The lines of Settings › Advanced › "HDR formats" (board SetAdvHdr), in their order. */
enum class HdrSetting {
    Hdr10,
    Hdr10Plus,
    DolbyVision5,
    DolbyVision7,
    DolbyVision8,
}

/**
 * The choices of one HDR format (board SetAdvHdrPick) and of one passthrough format (SetAdvPass):
 * [Auto] uses what the TV reports, [On] and [Off] force it.
 */
enum class HdrChoice {
    Auto,
    On,
    Off,
}

/** Choices of "Intro", "Recap", "Preview", "Credits" and "Ads" (SetPlaySeg). */
enum class SegmentAction {
    ShowSkipButton,
    SkipByItself,
    DoNothing,
}

/** Choices of "Picture fit" (SetFit). */
enum class PictureFit {
    Fit,
    AutoCrop,
    Stretch,
}

/**
 * Settings › Playback (boards SetLay2, SetPlayEnd, SetPlaySeg, SetStill, SetSkipTime, SetQuality,
 * SetFit, SetJump, SetResume). The defaults are the values drawn, but [skipButtonTime] (10 seconds,
 * owner's rule; the board draws 8). [skipButtonTime] is the time of the Skip button and of the "Up
 * next" card (owner's rule: one setting); null: until the segment ends, or the episode for the
 * card. [stillWatchingAfter]: episodes in a row; null: never. [maxBitrate]: bits per second; null:
 * Auto.
 */
@Serializable
data class PlaybackSettings(
    val playNextByItself: Boolean = true,
    val stillWatchingAfter: Int? = 3,
    val segments: Map<SegmentKind, SegmentAction> =
        SegmentKind.entries.associateWith { SegmentAction.ShowSkipButton },
    val skipButtonTime: Duration? = SKIP_BUTTON_TIME,
    val maxBitrate: Int? = null,
    val pictureFit: PictureFit = PictureFit.Fit,
    val jumpLength: Duration = 10.seconds,
    val resumeEarlier: Duration = Duration.ZERO,
) {
    companion object {
        /**
         * The default of [skipButtonTime]: also the time of the full "Up next" card, which is shown
         * after the end, when the setting is "Until the end".
         */
        val SKIP_BUTTON_TIME = 10.seconds
    }
}

/** Choices of the subtitle look (SetSubsSize, SetSubsColour, SetSubsBg, SetSubsPos). */
enum class SubtitleSize {
    Small,
    Medium,
    Large,
    ExtraLarge,
}

enum class SubtitleColour {
    White,
    LightGrey,
    Yellow,
    Green,
    Cyan,
    Pink,
}

enum class SubtitleBackground {
    None,
    Light,
    Dark,
}

enum class SubtitlePosition {
    Low,
    Middle,
    High,
}

/**
 * Settings › Subtitles kept on this device (boards SetSubs, SetSubsLook); the language ones are the
 * server's ([LanguageSettings]).
 */
@Serializable
data class SubtitleSettings(
    val preferExternal: Boolean = true,
    val size: SubtitleSize = SubtitleSize.Medium,
    val colour: SubtitleColour = SubtitleColour.White,
    val background: SubtitleBackground = SubtitleBackground.None,
    val position: SubtitlePosition = SubtitlePosition.Low,
)

/** Choices of "Sound output" (SetAudioOut). */
enum class SoundOutput {
    Passthrough,
    Stereo,
}

/** Settings › Audio › Sound (boards SetAudio, SetAudioOut). */
@Serializable data class AudioSettings(val soundOutput: SoundOutput = SoundOutput.Passthrough)

/** A row of Home in "Rows and their order" (SetRows1): [id] is one of [ALL]. */
@Serializable
data class HomeRow(val id: String, val shown: Boolean = true) {
    companion object {
        const val CONTINUE_WATCHING = "continue_watching"

        /** Films by release date. */
        const val LATEST_FILMS = "latest_films"

        /** Shows by the first air date of their most recent season. */
        const val LATEST_SHOWS = "latest_shows"

        /** Films and shows by the date they were added to the server. */
        const val RECENTLY_ADDED = "recently_added"

        /** The rows Home has, in its own order. */
        val ALL = listOf(CONTINUE_WATCHING, LATEST_FILMS, LATEST_SHOWS, RECENTLY_ADDED)
    }
}

/**
 * Settings › Home screen (boards SetHome, SetHomeCont, SetHomeKeep, SetRows1, SetHomeExit). [rows]:
 * the rows the user has ordered or hidden, see [homeRows]. [keepInContinueWatching]: in days; null:
 * always.
 */
@Serializable
data class HomeSettings(
    val carousel: Boolean = true,
    val rows: List<HomeRow> = emptyList(),
    val playContinueWatchingDirectly: Boolean = true,
    val keepInContinueWatching: Int? = 365,
    val hideWatchedInRecentlyAdded: Boolean = false,
    val askBeforeLeaving: Boolean = true,
)

/**
 * The rows of Home in their order, for the rows Home has now ([available], in Home's own order):
 * the ones in [HomeSettings.rows] first, in their order, then the others, shown. A row that Home no
 * longer has is left out.
 */
fun HomeSettings.homeRows(available: List<String> = HomeRow.ALL): List<HomeRow> {
    val kept = rows.filter { it.id in available }
    return kept + available.filter { id -> kept.none { it.id == id } }.map { HomeRow(it) }
}

/** Choices of "Clock" (SetClock), in the board's order. */
enum class ClockSetting {
    Always,
    WhileBrowsing,
    DuringPlayback,
    Never,
}

/** Setting "Time format": Same as the TV (default), 24-hour, 12-hour (SetTimeFormatPick). */
enum class TimeFormat {
    System,
    Hours24,
    Hours12,
}

/**
 * Settings › Display › On screen (boards SetDisplay, SetClock, SetTimeFormat); "Animations" is
 * [SettingsRepository.animations].
 */
@Serializable
data class DisplaySettings(
    val clock: ClockSetting = ClockSetting.WhileBrowsing,
    val timeFormat: TimeFormat = TimeFormat.System,
    val watchedBadges: Boolean = true,
    val episodeCountBadge: Boolean = true,
    val backgroundImages: Boolean = true,
)

/**
 * Choices of "Sign in automatically" (SetAutoSign): the last account used, one saved account, or
 * "Who's watching?".
 */
@Serializable
sealed interface AutoSignIn {
    @Serializable data object LastUsed : AutoSignIn

    @Serializable data class Account(val serverId: String, val userId: String) : AutoSignIn

    @Serializable data object Off : AutoSignIn
}

/** Settings › Account › Sign in (boards SetAccount, SetAutoSign). */
@Serializable
data class SignInSettings(
    val autoSignIn: AutoSignIn = AutoSignIn.LastUsed,
    val alwaysAskPassword: Boolean = false,
)

/** The four passthrough settings of Settings › Advanced (SetAdv), in their order. */
enum class Passthrough {
    DolbyDigital,
    DolbyDigitalPlus,
    Dts,
    TrueHd,
}

/**
 * Settings › Advanced (boards SetAdv, SetAdvLevel, SetAdvMid, SetAdvPass, SetAdvCache), but "HDR
 * formats" ([SettingsRepository.hdr]). [h264Level], [hevcLevel]: the level × 10 (41 for 4.1); null:
 * Auto. [passthrough]: the formats not on Auto (the choices of SetAdvPass are those of
 * [HdrChoice]). [imageCacheMegabytes]: "Image cache size".
 */
@Serializable
data class AdvancedSettings(
    val assSubtitles: Boolean = false,
    val pgsSubtitles: Boolean = true,
    val burnSubtitles: Boolean = false,
    val h264Level: Int? = null,
    val hevcLevel: Int? = null,
    val softwareDecoding: Boolean = true,
    val passthrough: Map<Passthrough, HdrChoice> = emptyMap(),
    val imageCacheMegabytes: Int = 500,
)

/**
 * The app's settings, kept on this device. Each group is its defaults until the user changes one of
 * its settings; a value it cannot read counts as the default. A change that cannot be written gives
 * [DataError.Unexpected].
 */
interface SettingsRepository {
    /**
     * Settings › Advanced › "HDR formats": the formats not on [HdrChoice.Auto]; empty until the
     * user changes one.
     */
    val hdr: Flow<Map<HdrSetting, HdrChoice>>

    suspend fun setHdr(format: HdrSetting, choice: HdrChoice): Outcome<Unit>

    /** [Animations.Normal] until the user changes it. */
    val animations: Flow<Animations>

    suspend fun setAnimations(animations: Animations): Outcome<Unit>

    /** [ScreensaverSettings] defaults until the user changes them. */
    val screensaver: Flow<ScreensaverSettings>

    suspend fun setScreensaver(screensaver: ScreensaverSettings): Outcome<Unit>

    val playback: Flow<PlaybackSettings>

    suspend fun setPlayback(playback: PlaybackSettings): Outcome<Unit>

    val subtitles: Flow<SubtitleSettings>

    suspend fun setSubtitles(subtitles: SubtitleSettings): Outcome<Unit>

    val audio: Flow<AudioSettings>

    suspend fun setAudio(audio: AudioSettings): Outcome<Unit>

    val home: Flow<HomeSettings>

    suspend fun setHome(home: HomeSettings): Outcome<Unit>

    val display: Flow<DisplaySettings>

    suspend fun setDisplay(display: DisplaySettings): Outcome<Unit>

    val signIn: Flow<SignInSettings>

    suspend fun setSignIn(signIn: SignInSettings): Outcome<Unit>

    val advanced: Flow<AdvancedSettings>

    suspend fun setAdvanced(advanced: AdvancedSettings): Outcome<Unit>

    /** How each library is shown, kept until the user changes it ("Sort and filter"). */
    fun libraryView(libraryId: String): Flow<LibraryView>

    suspend fun setLibraryView(libraryId: String, view: LibraryView): Outcome<Unit>
}
