package dev.naison.crossfin.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.AudioChoice
import dev.naison.crossfin.core.AudioTrack
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.LanguageSettings
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlayMethod
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlaybackRepository
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.SegmentAction
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SettingsRepository
import dev.naison.crossfin.core.SubtitleChoice
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.SubtitleTrack
import dev.naison.crossfin.core.TrackChoice
import dev.naison.crossfin.core.TrackOverride
import dev.naison.crossfin.core.TranscodeReason
import dev.naison.crossfin.core.TranscodeReport
import dev.naison.crossfin.core.Trickplay
import dev.naison.crossfin.core.logFailure
import dev.naison.crossfin.ui.PersonEntry
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.ImageSize
import dev.naison.crossfin.ui.design.url
import dev.naison.crossfin.ui.signInAgainIfEnded
import dev.naison.crossfin.ui.toEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What the opener of the player knows, shown at once while it loads (PlLoad2), and for the failure
 * toast. [showId]: an episode's show, for the tracks saved for it; null when the opener does not
 * know it.
 */
data class PlayerOpening(
    val title: PlayerTitle?,
    val film: Boolean,
    val backdrop: String?,
    val showId: String? = null,
)

/**
 * The tracks an item starts with: the server's own pick for this user
 * ([PlaybackPlan.serverChoice]), else what the plan was prepared with.
 */
internal fun startChoice(plan: PlaybackPlan): TrackChoice =
    plan.serverChoice?.let { TrackChoice(it.audioIndex ?: plan.audioIndex, it.subtitleIndex) }
        ?: TrackChoice(plan.audioIndex, plan.subtitleIndex)

/**
 * The audio track an item starts with for "Preferred language" of Audio (SetAudio, SetAudioLang): a
 * track in that language; with "Original language" ([LanguageSettings.audio] null) or no track in
 * that language, the video's default track. The server's choice is not used: it can be a track the
 * server remembers for this item. The [startChoice] only when [languages] are not known.
 */
internal fun startAudio(plan: PlaybackPlan, languages: LanguageSettings?): Int? {
    if (languages == null) return startChoice(plan).audioIndex
    val preferred = languages.audio?.let(::bibliographic)
    val matching =
        plan.audioTracks
            .filter { preferred != null && it.language?.let(::bibliographic) == preferred }
            .ifEmpty { plan.audioTracks }
    return (matching.firstOrNull { it.isDefault } ?: matching.firstOrNull())?.index
}

/**
 * The subtitles an item starts with for "Preferred language" and "Prefer external subtitles" of
 * Subtitles (SetSubs, SetSubsLang): a language is a track in it, full rather than forced, the
 * separate file or the one inside the video as [preferExternal] says. With None or no track in that
 * language (the owner's choice: forced and default subtitles still show): the video's default
 * subtitles, else forced ones in the language of [startAudio], else none. The server's choice is
 * not used: it can be a track the server remembers for this item. The [startChoice] only when
 * [languages] are not known.
 */
internal fun startSubtitle(
    plan: PlaybackPlan,
    languages: LanguageSettings?,
    preferExternal: Boolean,
): Int? {
    fun pick(tracks: List<SubtitleTrack>, first: Int? = null) =
        tracks
            .filter { it.isExternalFile == preferExternal }
            .ifEmpty { tracks }
            .let { best -> best.firstOrNull { it.index == first } ?: best.firstOrNull() }
            ?.index
    fun like(track: SubtitleTrack) =
        pick(
            plan.subtitleTracks.filter {
                it.language == track.language && it.isForced == track.isForced
            },
            track.index,
        )
    if (languages == null)
        return plan.subtitleTracks
            .firstOrNull { it.index == startChoice(plan).subtitleIndex }
            ?.let(::like)
    val preferred = languages.subtitles?.let(::bibliographic)
    val matching =
        plan.subtitleTracks.filter {
            preferred != null && it.language?.let(::bibliographic) == preferred
        }
    if (matching.isNotEmpty()) return pick(matching.filter { !it.isForced }.ifEmpty { matching })
    val spoken =
        plan.audioTracks
            .firstOrNull { it.index == startAudio(plan, languages) }
            ?.language
            ?.let(::bibliographic)
    val flagged =
        plan.subtitleTracks.firstOrNull { it.isDefault }
            ?: plan.subtitleTracks.firstOrNull {
                it.isForced && spoken != null && it.language?.let(::bibliographic) == spoken
            }
    return flagged?.let(::like)
}

/**
 * The audio track of [plan] for a saved [choice]: one in its language, the one at the same place
 * when several are. [preferred] when [plan] has none.
 */
internal fun chosenAudio(plan: PlaybackPlan, choice: AudioChoice, preferred: Int?): Int? {
    val language = choice.language?.let(::bibliographic)
    val matching = plan.audioTracks.filter { it.language?.let(::bibliographic) == language }
    return (matching.firstOrNull { it.index == choice.index } ?: matching.firstOrNull())?.index
        ?: preferred
}

/**
 * The subtitles of [plan] for a saved [choice]: off, else a track of the same language and "forced"
 * kind, a separate file again when it was one, the one at the same place when several are.
 * [preferred] when [plan] has none.
 */
internal fun chosenSubtitle(plan: PlaybackPlan, choice: SubtitleChoice, preferred: Int?): Int? {
    if (choice.index == null) return null
    val language = choice.language?.let(::bibliographic)
    val matching =
        plan.subtitleTracks.filter {
            it.language?.let(::bibliographic) == language && it.isForced == choice.forced
        }
    val alike = matching.filter { it.isExternalFile == choice.external }.ifEmpty { matching }
    return (alike.firstOrNull { it.index == choice.index } ?: alike.firstOrNull())?.index
        ?: preferred
}

/**
 * Stop reports sent after the player closed, on the app's scope, which outlives it: the player
 * closes at once, and the screen below asks the server again only once the last stop was sent
 * ([sent]), to read the new position. One for the app; called on the main thread.
 */
@SingleIn(AppScope::class)
@Inject
class PlayerStops(private val coroutines: AppCoroutines, private val watchChanges: WatchChanges) {
    private var last: Job? = null

    /**
     * The position of each item stopped since the player last opened: the detail below shows it at
     * once, as the server's answer may come late or not at all.
     */
    val positions = mutableMapOf<String, Duration>()

    /**
     * Returns the job of [report], to [wait] for it. The report runs to its end, however long it
     * takes: the HTTP client's own timeouts bound it.
     */
    internal fun send(itemId: String, position: Duration, report: suspend () -> Unit): Job {
        watchChanges.add()
        positions[itemId] = position
        val previous = last
        return coroutines.scope
            .launch {
                previous?.join()
                report()
            }
            .also { last = it }
    }

    /** Waits for the last stop report, at most [STOP_WAIT]. */
    suspend fun sent() {
        wait(last)
    }

    /** Waits for [job], at most [STOP_WAIT]: the report goes on after that. */
    internal suspend fun wait(job: Job?) {
        withTimeoutOrNull(STOP_WAIT) { job?.join() }
    }

    /** A stop report is still on its way. */
    val pending: Boolean
        get() = last?.isActive == true

    private companion object {
        /** jellyfin-androidtv waits as long for its stop report. */
        val STOP_WAIT = 2.seconds
    }
}

/** The audio track [PlaybackPlan.audioIndex] names. */
internal val PlaybackPlan.audioTrack: AudioTrack?
    get() = audioTracks.firstOrNull { it.index == audioIndex }

/** The subtitle track [PlaybackPlan.subtitleIndex] names, null for "Off". */
internal val PlaybackPlan.subtitleTrack: SubtitleTrack?
    get() = subtitleTracks.firstOrNull { it.index == subtitleIndex }

/** A subtitle index that was chosen, null being "Off". */
private class Previous(val index: Int?)

/** Title lines: a film's name and [year], or a show's name and "S1 E6 · [episodeName]". */
data class PlayerTitle(
    val title: String,
    val episodeName: String? = null,
    val season: Int? = null,
    val number: Int? = null,
    val year: Int? = null,
)

/**
 * A line of the Audio or Subtitles menu: [name], then in grey the [language] when the name is the
 * track's title, the [format] ("Dolby Digital+ 5.1", "SRT") and "External" for a separate file.
 */
data class TrackOption(
    val index: Int,
    val name: String,
    val language: String?,
    val format: String?,
    val external: Boolean = false,
)

/**
 * Menus of the controls: Audio, Subtitles, the gear's "Playback options" and the lists it opens,
 * the subtitle delay panel.
 */
enum class PlayerMenu {
    Audio,
    Subtitles,
    Options,
    Speed,
    Quality,
    SubtitleDelay,
}

/**
 * A line of the chapters row (PlayerChapters). [image]: URL, null when the chapter has no picture.
 */
data class ChapterOption(val name: String?, val start: Duration, val image: String?)

/**
 * Scrubbing (HandScrub): preview picture [index] in the centre, its neighbours [step] pictures
 * away.
 */
data class Scrub(val index: Int, val step: Int)

/** The Skip button of a segment (PlayerSkip, PlSkip…). */
data class SkipButton(val kind: SegmentKind)

/**
 * The "Up next" card of [episode] of [show]: [full] screen after the end (EndFullA), else small
 * during the end segment (PlEnd2a). [auto]: the next episode starts by itself when the countdown
 * ends; false is PlEndNoAuto.
 */
data class UpNext(
    val episode: Episode,
    val show: String,
    val image: String?,
    val full: Boolean,
    val auto: Boolean,
)

/**
 * "Are you still watching?" (PlStill) before [episode] of [show]; the player closes after [left].
 */
data class StillWatching(
    val episode: Episode,
    val show: String,
    val image: String?,
    val left: Duration,
)

/**
 * What the statistics panel shows (PlStats): the plan's facts, the speed the engine plays at and,
 * on a remux or transcode, the server's [report] of what it does, null until it is read.
 */
data class PlaybackStats(
    val plan: PlaybackPlan,
    val speed: Float,
    val report: TranscodeReport? = null,
)

/**
 * The play method as jellyfin-web's playback info names it (playmethodhelper.js,
 * getDisplayPlayMethod).
 */
enum class ShownMethod {
    DirectPlay,

    /** Video and sound copied. */
    Remux,

    /** Video copied, sound re-encoded. */
    DirectStream,
    Transcode,
}

/**
 * Lines of the statistics panel, written for the TV's language. A null value leaves its line out.
 */
data class StatsLines(
    val method: ShownMethod,
    val speed: String,
    /**
     * "HEVC (direct), AAC"; when transcoding "H264, AAC, 2 Ch, 4.0 Mbps", as jellyfin-web's
     * playback info.
     */
    val targetCodecs: String?,
    /** "38.2% / 61 fps (2.54x)": when transcoding, the server's progress and speed. */
    val progress: String?,
    val reasons: List<TranscodeReason>,
    val container: String?,
    val videoCodec: String?,
    val videoAttributes: String?,
    val videoBitDepth: String?,
    val videoColors: String?,
    val audioCodec: String?,
    val audioAttributes: String?,
)

/**
 * How numbers and units are written in the TV's language: [decimal] is "." or ","; the others are
 * formats with the number as "%1${'$'}s", such as "%1${'$'}s Mbps". [statsKilobits] is the "Kbps"
 * of PlStats, [kilobits] the "kbps" of PlQuality.
 */
class Units(
    val decimal: String,
    val gigabytes: String,
    val megabits: String,
    val kilobits: String,
    val statsKilobits: String,
    val frames: String,
    val bits: String,
    val percent: String,
) {
    /** [value] rounded to [decimals], without trailing zeros: "7.7", "2,97", "25". */
    fun number(value: Double, decimals: Int) = short(value, decimals).replace(".", decimal)

    /** [value] with [decimals] decimals, as JavaScript's toFixed: "4.0", "2,54". */
    fun fixed(value: Double, decimals: Int): String {
        var factor = 1L
        repeat(decimals) { factor *= 10 }
        val rounded = (value * factor).roundToLong()
        if (decimals == 0) return "$rounded"
        return "${rounded / factor}$decimal${(rounded % factor).toString().padStart(decimals, '0')}"
    }

    /**
     * "4.0 Mbps", "640 Kbps": jellyfin-web's getDisplayBitrate (playerstats.js), for the target
     * codecs.
     */
    fun webBitrate(bitrate: Int) =
        if (bitrate > 1_000_000) format(megabits, fixed(bitrate / 1e6, 1))
        else format(statsKilobits, "${bitrate / 1000}")

    fun format(format: String, value: String) = format.replace("%1${'$'}s", value)

    /** "6 Mbps", "720 kbps" (PlQuality). */
    fun bitrate(bitrate: Int, kilo: String = kilobits) =
        if (bitrate >= 1_000_000) format(megabits, number(bitrate / 1e6, 1))
        else format(kilo, "${bitrate / 1000}")

    /** "1×", "1.25×". */
    fun speed(speed: Float) = "${number(speed.toDouble(), 2)}×"
}

/** The "Subtitle delay" line of the Subtitles menu, from the subtitles shown. */
enum class DelayLine {
    /**
     * A separate text file, or a text track in the video file, which the delay fetches as a file
     * (HandNew13).
     */
    Usable,

    /**
     * No subtitles, or subtitles the server draws into the video: dimmed, with its value
     * (PlSubsOff).
     */
    Dimmed,

    /**
     * A picture track (PGS, VobSub, DVB): the reason under it, no value, no arrow (PlSubsNoDelay).
     */
    ImageSize,
}

/** Toast on the screen the player closes to (boards PbErrStart, PbErrStop). */
enum class PlayerToast {
    CantPlayEpisode,
    CantPlayFilm,
    Stopped,
}

/**
 * How the player closed. [show]: the show detail to open in place of the one below, on the episode
 * played last; with [following], the next episode was not played and the detail opens whatever
 * screen is below (HandPlayer).
 */
data class PlayerExit(
    val toast: PlayerToast? = null,
    val show: Screen.Show? = null,
    val following: Boolean = false,
)

/**
 * [loading]: board PlLoad2, until the video shows. [controls]: the controls are on screen, with
 * [menu] open over them. [previous] and [next] are null when there is none or they are not known.
 * [failedTrack]: a track or quality change failed, until its toast shows (PlToastTrack). [guests]:
 * of the episode; [cast]: of the show or the film (PlGuests, PlCast). [trickplay]: the preview
 * pictures used for scrubbing, null without. [quality]: the bitrate chosen in the Quality menu,
 * null for Auto; [sourceBitrate] and [directPlay] describe the stream. [stats]: the statistics
 * panel, null when off. [delayLine]: whether [subtitleDelay] can move the subtitles shown;
 * [subtitleLoading]: the separate file of a track in the video file is on its way (PlDelayLoad).
 * [clock]: the time at the top right (PlClock). [jump], [fit] and [subtitleLook]: "Jump length",
 * "Picture fit" and the subtitle look of Settings, read when the item starts.
 */
data class PlayerUiState(
    val title: PlayerTitle? = null,
    val backdrop: String? = null,
    val loading: Boolean = true,
    val buffering: Boolean = false,
    val playing: Boolean = true,
    val controls: Boolean = false,
    val menu: PlayerMenu? = null,
    val duration: Duration? = null,
    val audio: List<TrackOption> = emptyList(),
    val audioIndex: Int? = null,
    val subtitles: List<TrackOption> = emptyList(),
    val subtitleIndex: Int? = null,
    val episode: Boolean = false,
    val previous: Episode? = null,
    val next: Episode? = null,
    val failedTrack: PlayerMenu? = null,
    val chapters: List<ChapterOption> = emptyList(),
    val guests: List<PersonEntry> = emptyList(),
    val cast: List<PersonEntry> = emptyList(),
    val segments: List<MediaSegment> = emptyList(),
    val trickplay: Trickplay? = null,
    val scrub: Scrub? = null,
    val skip: SkipButton? = null,
    val upNext: UpNext? = null,
    val stillWatching: StillWatching? = null,
    val speed: Float = 1f,
    val quality: Int? = null,
    val sourceBitrate: Int? = null,
    val directPlay: Boolean = true,
    val stats: PlaybackStats? = null,
    val subtitleDelay: Duration = Duration.ZERO,
    val delayLine: DelayLine = DelayLine.Dimmed,
    val subtitleLoading: Boolean = false,
    val jump: Duration = PlaybackSettings().jumpLength,
    val fit: PictureFit = PlaybackSettings().pictureFit,
    val subtitleLook: SubtitleSettings = SubtitleSettings(),
)

/** What the user can do in the player. Default bodies do nothing, for screenshots. */
interface PlayerActions {
    /**
     * Any key: the controls stay [PlayerViewModel.CONTROLS_TIME] more; while a menu shows they stay
     * until it closes, as while [rowsShown].
     */
    fun onKey() {}

    /**
     * The rows under the controls (chapters, guests, cast) come on screen or leave it: with them
     * the controls stay until Back (owner's rule).
     */
    fun rowsShown(shown: Boolean) {}

    fun showControls() {}

    /**
     * The Back key goes down. Android calls [back] when it goes up: what counts for the time Back
     * is ignored after a hide is this press.
     */
    fun backDown() {}

    fun back() {}

    /** The back caret of the controls: leaves the player. */
    fun leavePlayer() {}

    fun playPause() {}

    /** The remote's Play and Pause keys. */
    fun resume() {}

    fun pause() {}

    fun jumpBack() {}

    fun jumpForward() {}

    fun previous() {}

    fun next() {}

    fun openMenu(menu: PlayerMenu) {}

    fun chooseAudio(index: Int) {}

    fun chooseSubtitle(index: Int?) {}

    fun toastShown() {}

    /** Left or Right on the progress bar; [repeat]: the key is held down (HandScrub). */
    fun scrub(forward: Boolean, repeat: Boolean) {}

    /** The held Left or Right key is released. */
    fun scrubReleased() {}

    /**
     * A finger on the progress bar at [time] (TbPlayerScrub): the preview picture nearest to it
     * shows, and the controls stay until [scrubDropped].
     */
    fun scrubTo(time: Duration) {}

    /** The finger left the progress bar: playback jumps to the picture shown. */
    fun scrubDropped() {}

    fun chooseChapter(start: Duration) {}

    /** OK on the Skip button. */
    fun skip() {}

    fun playNow() {}

    /** "Dismiss" on the "Up next" card. */
    fun dismissUpNext() {}

    fun keepWatching() {}

    fun stopWatching() {}

    fun chooseSpeed(speed: Float) {}

    /** [bitrate] in bits per second, null for Auto. */
    fun chooseQuality(bitrate: Int?) {}

    fun switchStats() {}

    /** Reset in the "Subtitle delay" panel (PlayerDelay); the panel stays open. */
    fun setSubtitleDelay(delay: Duration) {}

    /**
     * Left or Right on the delay slider; [repeat]: the key is held down, and the step grows as in
     * scrubbing.
     */
    fun moveSubtitleDelay(later: Boolean, repeat: Boolean) {}

    /** The held Left or Right key on the delay slider is released. */
    fun subtitleDelayReleased() {}
}

/**
 * The player. The item and the stream are asked at once; playback starts with the stream, the item
 * (titles, chapters) and then the neighbouring episodes come beside it.
 *
 * The server hears of the playback as jellyfin-androidtv tells it: start once the video shows,
 * progress every 3 s while playing and every 15 s while paused, at once on pause, play and seek,
 * and stop with the last position when the player closes, also for an error or the end, or when the
 * app leaves the screen: only for the session the server heard of, once. The player closes at once
 * and the stop goes on through [PlayerStops].
 */
@AssistedInject
class PlayerViewModel(
    private val playback: PlaybackRepository,
    private val accounts: AccountRepository,
    private val settings: SettingsRepository,
    private val images: ImageUrls,
    private val playerStops: PlayerStops,
    @Assisted val engine: PlayerEngine,
    @Assisted itemId: String,
    @Assisted start: Duration,
    @Assisted opening: PlayerOpening,
    @Assisted private val replace: (List<Screen>) -> Unit,
    @Assisted private val close: (PlayerExit) -> Unit,
) : ViewModel(), PlayerActions, PlayerEngine.Listener {
    @AssistedFactory
    fun interface Factory {
        fun create(
            engine: PlayerEngine,
            itemId: String,
            start: Duration,
            opening: PlayerOpening,
            replace: (List<Screen>) -> Unit,
            close: (PlayerExit) -> Unit,
        ): PlayerViewModel
    }

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    /**
     * The playing position, apart from [state] so that only the times and the bar redraw as it
     * moves.
     */
    private val _position = MutableStateFlow(Duration.ZERO)
    val position: StateFlow<Duration> = _position.asStateFlow()

    /**
     * The part gone of the time of the Skip button, and of the countdown of the "Up next" card.
     * Apart from [state] as [position] is: they change up to ten times a second, and only the fill
     * of the button redraws.
     */
    private val _skipFill = MutableStateFlow(0f)
    val skipFill: StateFlow<Float> = _skipFill.asStateFlow()
    private val _upNextFill = MutableStateFlow(0f)
    val upNextFill: StateFlow<Float> = _upNextFill.asStateFlow()

    /** Settings › Playback, read when each item starts: a change applies to the next one. */
    private var playbackSettings = PlaybackSettings()

    /** "Prefer external subtitles", read with [playbackSettings]. */
    private var preferExternal = SubtitleSettings().preferExternal

    /**
     * The user's language settings, asked of the server once when the player opens, with the first
     * plan; null when the server failed.
     */
    private val languages = viewModelScope.async {
        when (val read = accounts.languages()) {
            is Outcome.Success -> read.value
            is Outcome.Failure -> null
        }
    }

    private var itemId = itemId
    private var item: Item? = null
    private var plan: PlaybackPlan? = null

    /**
     * What a track choice is saved for: the show of the episode, or the film. Null when the opener
     * knew neither.
     */
    private var choiceId: String? = null

    /** The tracks the language settings give the current item, without the saved choice. */
    private var preferred: TrackChoice? = null

    /** Play session whose start the server was sent. */
    private var reportedSession: String? = null

    /** The video of the current item has shown once. */
    private var started = false

    /**
     * The player failed on the current item once: what its plans have the server re-encode since
     * ([onError]).
     */
    private var convert: Conversion? = null

    /**
     * The sound format of the track that was playing when the player failed, left out of the
     * capabilities since, as Moonfin does. Left in, the server keeps it as the only sound target of
     * the new stream (StreamBuilder, 12.4): the same failing format again, or one its encoder lacks
     * (E-AC-3), which ended as MP3 on the TV.
     */
    private var failedSound: String? = null

    /** The user's choice; the engine may wait for data meanwhile. */
    private var play = true

    /** Episode moved to with Previous or Next. */
    private var movedTo: Episode? = null

    /**
     * The subtitle chosen before the separate file being read, to go back to if it cannot be read;
     * set for the current plan only.
     */
    private var subtitleBefore: Previous? = null

    /**
     * The engine shows the subtitle track in the video file of [plan] from its separate file
     * (HandNew13), from the first delay other than 0 until another track or plan. [plan] keeps the
     * track as the server lists it; [shown] makes the switch when the plan goes to the engine.
     */
    private var onFile = false
    private var closing = false

    /** The app left the screen: the stream is closed until it is back ([onForeground]). */
    private var inBackground = false

    /** Loads the current item again as the last [load] did. */
    private var reload = {}

    /** A film, as the opener said until the item is known: for the failure toast. */
    private var film = false
    private var backIgnored = false

    /** The Back key now held went down while Back was ignored. */
    private var backDownIgnored = false

    /** Segments of the current item whose start was seen, so that each acts once. */
    private val seenSegments = mutableSetOf<MediaSegment>()
    private var skipping: MediaSegment? = null

    /** The "Up next" card showed for the current item (end segment), whatever became of it. */
    private var cardShown = false

    /**
     * "Up next" card time "Until the episode ends": the position where the small card showed, its
     * fill counting from there.
     */
    private var cardFrom: Duration? = null

    /**
     * "Skip button" time "Until the segment ends": the position where the button showed, its fill
     * counting from there.
     */
    private var skipFrom: Duration? = null

    /**
     * Episodes that reached their end in a row with no key pressed ("Ask if you're still
     * watching").
     */
    private var episodesInARow = 0

    /** The step of a held key, scrubbing or on the delay slider (HandScrub). */
    private var holdStep = SCRUB_STEPS.first()

    private var loading: Job? = null
    private var trackChange: Job? = null
    private var controlsTimer: Job? = null
    private var rowsShown = false
    private var reporter: Job? = null
    private var backPause: Job? = null
    private var watcher: Job? = null
    private var skipTimer: Job? = null
    private var upNextTimer: Job? = null
    private var stillTimer: Job? = null
    private var holdTimer: Job? = null
    private var scrubCommit: Job? = null

    /**
     * The server's report of the current plan, read while the statistics panel shows a remux or
     * transcode.
     */
    private var report: TranscodeReport? = null
    private var reportReader: Job? = null
    private var readSession: String? = null

    /** The play session whose start report the server accepted: only then does it report on it. */
    private var startedSession: String? = null
    private val reports = Mutex()

    init {
        engine.listener = this
        playerStops.positions.clear()
        load(itemId, start, opening, opened = true)
    }

    /**
     * [opening]: what the opener already knows, shown at once (PlLoad2). [opened]: the player
     * opens; false for an episode moved to. [resume]: the item's resume position, which "Resume a
     * little earlier" moves back.
     */
    private fun load(id: String, resume: Duration, opening: PlayerOpening, opened: Boolean) {
        listOfNotNull(
                loading,
                trackChange,
                watcher,
                skipTimer,
                upNextTimer,
                stillTimer,
                holdTimer,
                scrubCommit,
            )
            .forEach { it.cancel() }
        reload = { load(id, resume, opening, opened) }
        itemId = id
        item = null
        plan = null
        choiceId = opening.showId ?: id.takeIf { opening.film }
        preferred = null
        report = null
        readReport()
        subtitleBefore = null
        onFile = false
        started = false
        convert = null
        failedSound = null
        play = true
        film = opening.film
        seenSegments.clear()
        skipping = null
        cardShown = false
        cardFrom = null
        skipFrom = null
        _position.value = resume
        _state.update {
            PlayerUiState(
                title = opening.title,
                backdrop = opening.backdrop ?: it.backdrop,
                episode = !opening.film,
                speed = it.speed,
                quality = it.quality,
                stats = it.stats,
                subtitleDelay = it.subtitleDelay,
                jump = it.jump,
                fit = it.fit,
                subtitleLook = it.subtitleLook,
            )
        }
        loading = viewModelScope.launch {
            val itemCall = async { playback.playerItem(id) }
            val saved = async { choiceId?.let { accounts.trackOverride(it) } }
            launch {
                val start = readSettings(resume, opened)
                when (val prepared = playback.prepare(id, start, null, null, capabilities())) {
                    is Outcome.Success -> {
                        val plan = startTracks(prepared.value, saved, start)
                        if (!closing) {
                            fileFor(plan)
                            setPlan(plan)
                            engine.open(shown(plan), start, play = true)
                        }
                    }
                    is Outcome.Failure -> failedToStart(prepared.error)
                }
            }
            // Only the plan is needed to play: without the item there are no chapters, pictures or
            // segments.
            val loaded =
                when (val result = itemCall.await()) {
                    is Outcome.Success -> result.value
                    is Outcome.Failure ->
                        return@launch if (result.error == DataError.Unauthorized)
                            failedToStart(result.error)
                        else Unit
                }
            item = loaded.item
            film = loaded.item.kind == ItemKind.Film
            _state.update {
                it.copy(
                    title = loaded.item.toTitle(),
                    backdrop =
                        images.url(loaded.item.backdropImage, ImageSize.Backdrop) ?: it.backdrop,
                    episode = loaded.item.kind == ItemKind.Episode,
                    chapters =
                        loaded.chapters.map { chapter ->
                            ChapterOption(
                                chapter.name,
                                chapter.start,
                                chapter.image?.let { image ->
                                    images.url(image, CHAPTER_WIDTH, CHAPTER_HEIGHT)
                                },
                            )
                        },
                    guests = loaded.guests.map { person -> person.toEntry(images) },
                    cast =
                        if (film) loaded.cast.map { person -> person.toEntry(images) }
                        else emptyList(),
                    segments = loaded.segments,
                    // Pictures that stop long before the end (a generation the server left
                    // unfinished) are as none: scrubbing would stop at their last one (board
                    // ScrubBNone).
                    trickplay =
                        loaded.trickplay
                            .minByOrNull { trickplay -> abs(trickplay.width - SCRUB_IMAGE_WIDTH) }
                            ?.takeIf { trickplay ->
                                loaded.item.runtime.let {
                                    it == null || trickplay.interval * (trickplay.count + 1) >= it
                                }
                            },
                )
            }
            loaded.item.showId
                ?.takeIf { loaded.item.kind == ItemKind.Episode }
                ?.let { showId -> launch { readCast(showId) } }
            // Unknown neighbours (a failure) leave the buttons as with none: playback goes on.
            when (val neighbours = playback.neighbours(loaded.item)) {
                is Outcome.Success ->
                    _state.update {
                        it.copy(
                            previous = neighbours.value.previous,
                            next = neighbours.value.next,
                        )
                    }
                is Outcome.Failure -> Unit
            }
        }
    }

    /** The cast of the episode's show. A failure leaves its row out: playback goes on. */
    private suspend fun readCast(showId: String) {
        when (val cast = playback.showCast(showId)) {
            is Outcome.Success ->
                _state.update {
                    it.copy(cast = cast.value.map { person -> person.toEntry(images) })
                }
            is Outcome.Failure -> Unit
        }
    }

    /**
     * Reads the settings for the item about to start and returns its start: [resume] moved back by
     * "Resume a little earlier". When the player [opened], "Video quality" is the quality it starts
     * with (PlQuality changes it after).
     */
    private suspend fun readSettings(resume: Duration, opened: Boolean): Duration {
        val playback = settings.playback.first()
        val subtitles = settings.subtitles.first()
        playbackSettings = playback
        preferExternal = subtitles.preferExternal
        _state.update {
            it.copy(
                jump = playback.jumpLength,
                fit = playback.pictureFit,
                subtitleLook = subtitles,
                quality = if (opened) playback.maxBitrate else it.quality,
            )
        }
        val start =
            if (resume > Duration.ZERO)
                (resume - playback.resumeEarlier).coerceAtLeast(Duration.ZERO)
            else resume
        _position.value = start
        return start
    }

    private suspend fun capabilities(bitrate: Int? = _state.value.quality): PlayerCapabilities =
        engine
            .capabilities()
            .let {
                if (bitrate == null) it else it.copy(maxBitrate = minOf(bitrate, it.maxBitrate))
            }
            .let { caps ->
                failedSound?.let { caps.copy(audioCodecs = caps.audioCodecs - it) } ?: caps
            }

    /**
     * The tracks the item starts with: those of the language settings ([startAudio],
     * [startSubtitle]), or the choice [saved] for the show or the film ([chosenAudio],
     * [chosenSubtitle]). Both are awaited at most [LANGUAGES_WAIT] after the plan: the server's
     * choice without the settings, no saved choice without [saved]. The server makes a new plan
     * only when it must (a transcode, a subtitle it draws).
     */
    private suspend fun startTracks(
        plan: PlaybackPlan,
        saved: Deferred<TrackOverride?>,
        start: Duration,
    ): PlaybackPlan {
        var languages: LanguageSettings? = null
        var override: TrackOverride? = null
        withTimeoutOrNull(LANGUAGES_WAIT) {
            launch { languages = this@PlayerViewModel.languages.await() }
            launch { override = saved.await() }
        }
        val given =
            TrackChoice(startAudio(plan, languages), startSubtitle(plan, languages, preferExternal))
        preferred = given
        val audio =
            override?.audio.let {
                if (it == null) given.audioIndex else chosenAudio(plan, it, given.audioIndex)
            }
        val subtitle =
            override?.subtitles.let {
                if (it == null) given.subtitleIndex
                else chosenSubtitle(plan, it, given.subtitleIndex)
            }
        if (audio == plan.audioIndex && subtitle == plan.subtitleIndex) return plan
        val burnedIn =
            plan.subtitleTracks.any {
                it.delivery == SubtitleDelivery.BurnedIn &&
                    (it.index == subtitle || it.index == plan.subtitleIndex)
            }
        if (!plan.isTranscoded && !burnedIn)
            return plan.copy(audioIndex = audio, subtitleIndex = subtitle)
        return when (
            val again = playback.prepare(plan.itemId, start, audio, subtitle, capabilities())
        ) {
            is Outcome.Success -> again.value
            is Outcome.Failure -> plan
        }
    }

    private fun setPlan(plan: PlaybackPlan) {
        if (plan.playSessionId != this.plan?.playSessionId) report = null
        this.plan = plan
        _state.update {
            it.copy(
                duration = plan.duration,
                audio = plan.audioTracks.map { track -> track.toOption() },
                audioIndex = plan.audioIndex,
                subtitles = plan.subtitleTracks.map { track -> track.toOption() },
                subtitleIndex = plan.subtitleIndex,
                sourceBitrate = plan.source.bitrate,
                directPlay = !plan.isTranscoded,
                stats = if (it.stats != null) stats(plan) else null,
                delayLine = delayLine(plan),
            )
        }
        readReport()
    }

    private fun failedToStart(error: DataError) {
        if (closing) return
        if (signInAgainIfEnded(error, accounts, replace)) {
            closing = true
            return
        }
        leave(cantPlay())
    }

    private fun cantPlay() = if (film) PlayerToast.CantPlayFilm else PlayerToast.CantPlayEpisode

    override fun onState(state: EngineState) {
        if (closing) return
        when (state) {
            EngineState.Loading -> _state.update { it.copy(buffering = true) }
            EngineState.Ready -> {
                if (watcher?.isActive != true) watch()
                started = true
                _position.value = engine.position
                _state.update { it.copy(loading = false, buffering = false) }
                val plan = plan ?: return
                if (reportedSession != plan.playSessionId) {
                    reportedSession = plan.playSessionId
                    val position = engine.position
                    viewModelScope.launch {
                        if (
                            report { playback.reportStart(plan, position, paused = !play) }
                                is Outcome.Success
                        ) {
                            startedSession = plan.playSessionId
                            readReport()
                        }
                    }
                    restartReports(now = false)
                }
            }
            EngineState.Ended -> itemEnded()
        }
    }

    override fun onPlaying(playing: Boolean) {
        if (closing || playing == play) return
        play = playing
        _state.update { it.copy(playing = playing) }
        restartReports(now = true)
    }

    /**
     * The previous choice comes back, else no subtitles, with the toast (PlToastTrack). The
     * separate file of a track in the video file: that track comes back as it was, the delay goes
     * back to 0, with the same toast (HandNew13).
     */
    override fun onSubtitleFailed() {
        if (closing) return
        val plan = plan ?: return
        if (onFile) {
            onFile = false
            setSubtitleDelay(Duration.ZERO)
            engine.selectSubtitle(plan, plan.subtitleIndex)
            _state.update { it.copy(failedTrack = PlayerMenu.Subtitles, subtitleLoading = false) }
            return
        }
        val previous = plan.copy(subtitleIndex = subtitleBefore?.index)
        subtitleBefore = null
        fileFor(previous)
        engine.selectSubtitle(shown(previous), previous.subtitleIndex)
        changed(previous)
        saveSubtitle(previous)
        _state.update { it.copy(failedTrack = PlayerMenu.Subtitles) }
    }

    /**
     * The first error of an item, unless the server could not be reached, gets one new plan from
     * the server at the same position, with the same tracks and quality, that re-encodes what
     * [convert] names; later plans of the item do the same. A second error, or a server out of
     * reach, closes the player. The retry itself is what jellyfin-androidtv, Wholphin, Moonfin and
     * Litefin all do.
     */
    override fun onError(convert: Conversion?) {
        if (closing) return
        val plan = plan
        if (convert == null || this.convert != null || plan == null)
            return leave(if (started) PlayerToast.Stopped else cantPlay(), failed = true)
        this.convert = convert
        failedSound = plan.audioTrack?.codec?.lowercase()
        trackChange?.cancel()
        _state.update { it.copy(buffering = true) }
        replan(plan.audioIndex, plan.subtitleIndex, menu = null)
    }

    override fun onSubtitleLoaded() = _state.update { it.copy(subtitleLoading = false) }

    /**
     * The subtitle track of [plan] in the video file that the server also gives as a separate file.
     */
    private fun fileTrack(plan: PlaybackPlan) =
        plan.subtitleTrack?.takeIf {
            it.delivery == SubtitleDelivery.Embedded && it.fileUrl != null
        }

    /**
     * [onFile] for [plan], about to go to the engine: the player moves only a separate file, so a
     * delay set shows [fileTrack] from its file, and "Loading subtitles…" until it is read
     * (HandNew13).
     */
    private fun fileFor(plan: PlaybackPlan) {
        onFile = _state.value.subtitleDelay != Duration.ZERO && fileTrack(plan) != null
        _state.update { it.copy(subtitleLoading = onFile) }
    }

    /**
     * [plan] as the engine gets it: with [fileTrack] switched to its separate file while [onFile].
     */
    private fun shown(plan: PlaybackPlan): PlaybackPlan {
        val track = fileTrack(plan)?.takeIf { onFile } ?: return plan
        return plan.copy(
            subtitleTracks =
                plan.subtitleTracks.map {
                    if (it === track)
                        it.copy(
                            delivery = SubtitleDelivery.External,
                            url = it.fileUrl,
                            urlFormat = FILE_FORMAT,
                        )
                    else it
                },
        )
    }

    /** Watches the position while the item plays, for its segments and the statistics. */
    private fun watch() {
        watcher?.cancel()
        watcher = viewModelScope.launch {
            while (true) {
                _position.value = engine.position
                atPosition(engine.position)
                if (_state.value.stats != null)
                    plan?.let { plan -> _state.update { it.copy(stats = stats(plan)) } }
                delay(TICK)
            }
        }
    }

    /**
     * What the segment at [position] does when it starts: settings Intro… Ads (SetPlaySeg),
     * HandPlayer, HandNew. Credits on "Show a Skip button" before a next episode show the "Up next"
     * card in place of the button (HandNew).
     */
    private fun atPosition(position: Duration) {
        val segment =
            _state.value.segments.firstOrNull { position >= it.start && position < it.end }
        // The Skip button would go back once its segment is over.
        val shownSkip = skipping
        if (shownSkip != null && shownSkip != segment) hideSkip()
        skipFrom?.let { from ->
            if (shownSkip == segment && shownSkip != null)
                _skipFill.value = part(position, from, shownSkip.end)
        }
        // The small card is for the end segment only (HandPlayer): it goes when playback leaves it,
        // and comes back with it.
        val card = _state.value.upNext
        if (card != null && !card.full && segment?.kind != SegmentKind.Credits) {
            hideUpNext()
            seenSegments.removeAll { it.kind == SegmentKind.Credits }
        }
        val end = _state.value.duration
        cardFrom?.let { from ->
            if (card?.auto == true && end != null) _upNextFill.value = part(position, from, end)
        }
        if (segment == null || !seenSegments.add(segment)) return
        val action = playbackSettings.segments[segment.kind] ?: SegmentAction.ShowSkipButton
        if (segment.kind == SegmentKind.Credits && action == SegmentAction.ShowSkipButton) {
            val next = _state.value.next
            if (_state.value.episode && next != null) return endOfEpisode(next, full = false)
        }
        when (action) {
            SegmentAction.ShowSkipButton -> showSkip(segment)
            SegmentAction.SkipByItself -> seek(segment.end)
            SegmentAction.DoNothing -> Unit
        }
    }

    /**
     * For "Skip button" time (SetSkipTime); "Until the end": until playback leaves the segment, the
     * fill following the position.
     */
    private fun showSkip(segment: MediaSegment) {
        skipTimer?.cancel()
        skipping = segment
        _skipFill.value = 0f
        _state.update { it.copy(skip = SkipButton(segment.kind)) }
        val time = playbackSettings.skipButtonTime ?: return run { skipFrom = engine.position }
        skipTimer = countdown(time, _skipFill) { hideSkip() }
    }

    private fun hideSkip() {
        skipTimer?.cancel()
        skipping = null
        skipFrom = null
        _state.update { it.copy(skip = null) }
    }

    override fun skip() {
        val segment = skipping ?: return
        hideSkip()
        seek(segment.end)
    }

    /**
     * The "Up next" card (HandPlayer), or "Are you still watching?" in its place once the set
     * number of episodes played in a row with no key pressed (HandNew, HandSettings). The card
     * stays for the "Skip button" time (owner's rule: one setting for both). "Until the end": the
     * small card stays until the episode ends, its fill following the position; the full card,
     * which shows after the end, has no such time and takes the default.
     */
    private fun endOfEpisode(next: Episode, full: Boolean) {
        val first = !cardShown
        cardShown = true
        val auto = playbackSettings.playNextByItself
        val show = item?.showName ?: _state.value.title?.title.orEmpty()
        val image = images.url(next.image, ImageSize.Backdrop)
        val limit = playbackSettings.stillWatchingAfter
        if (auto && first && ++episodesInARow >= (limit ?: Int.MAX_VALUE))
            return askStillWatching(next, show, image)
        if (full) hideControls()
        _upNextFill.value = 0f
        _state.update { it.copy(upNext = UpNext(next, show, image, full, auto)) }
        upNextTimer?.cancel()
        val time = playbackSettings.skipButtonTime
        if (time == null && !full) {
            cardFrom = engine.position
            return
        }
        upNextTimer =
            countdown(time ?: PlaybackSettings.SKIP_BUTTON_TIME, _upNextFill) {
                if (auto) playNow() else _state.update { it.copy(upNext = null) }
            }
    }

    private fun askStillWatching(next: Episode, show: String, image: String?) {
        hideControls()
        hideSkip()
        engine.pause()
        _state.update {
            it.copy(
                upNext = null,
                stillWatching = StillWatching(next, show, image, STILL_WATCHING_TIME),
            )
        }
        stillTimer?.cancel()
        stillTimer = viewModelScope.launch {
            var left = STILL_WATCHING_TIME
            while (left > Duration.ZERO) {
                delay(1.seconds)
                left -= 1.seconds
                _state.update { it.copy(stillWatching = it.stillWatching?.copy(left = left)) }
            }
            leave(null)
        }
    }

    /** Sets [fill] to the part of [time] gone, every [FILL_TICK], then calls [end]. */
    private fun countdown(time: Duration, fill: MutableStateFlow<Float>, end: () -> Unit) =
        viewModelScope.launch {
            var gone = Duration.ZERO
            while (gone < time) {
                fill.value = (gone / time).toFloat()
                delay(FILL_TICK)
                gone += FILL_TICK
            }
            end()
        }

    override fun playNow() {
        val next = _state.value.upNext?.episode ?: return
        moveTo(next)
    }

    override fun dismissUpNext() {
        val card = _state.value.upNext ?: return
        hideUpNext()
        if (card.full) leaveTo(card.episode)
    }

    private fun hideUpNext() {
        upNextTimer?.cancel()
        cardFrom = null
        _state.update { it.copy(upNext = null) }
    }

    override fun keepWatching() {
        val next = _state.value.stillWatching?.episode ?: return
        moveTo(next)
    }

    override fun stopWatching() {
        if (_state.value.stillWatching != null) leave(null)
    }

    /**
     * The video reached its end (HandPlayer). A film, the last episode, or an episode whose next
     * one is not known: the player closes. Else the next episode starts, or the full-screen "Up
     * next" card shows, or the player closes to the show detail on the next episode.
     */
    private fun itemEnded() {
        val next = _state.value.next
        when {
            !_state.value.episode || next == null -> leave(null)
            _state.value.upNext?.auto == true -> playNow()
            cardShown || !playbackSettings.playNextByItself -> leaveTo(next)
            else -> endOfEpisode(next, full = true)
        }
    }

    override fun onKey() {
        episodesInARow = 0
        hideLater()
    }

    /**
     * The controls hide [CONTROLS_TIME] from now, unless a menu or the rows under the controls
     * show: they stay until Back or, for a menu, a choice (owner's rule). [setMenu] calls this
     * after each change of menu, so the time starts again when the menu closes.
     */
    private fun hideLater() {
        controlsTimer?.cancel()
        val state = _state.value
        if (!state.controls || state.menu != null || rowsShown) return
        controlsTimer = viewModelScope.launch {
            delay(CONTROLS_TIME)
            hideControls()
        }
    }

    override fun rowsShown(shown: Boolean) {
        rowsShown = shown
        hideLater()
    }

    override fun showControls() {
        if (_state.value.loading || closing) return
        _position.value = engine.position
        _state.update { it.copy(controls = true) }
        onKey()
    }

    /**
     * Hides the controls. Back is then ignored for [backIgnoredFor], from the start of the hide:
     * [BACK_IGNORED] after Back itself (NavKeys), [AUTO_HIDE_BACK_IGNORED] after a hide the user
     * did not ask for with Back (owner's rule), so that a Back meant for the controls does not stop
     * the video.
     */
    private fun hideControls(backIgnoredFor: Duration = AUTO_HIDE_BACK_IGNORED) {
        scrubCommit?.cancel()
        holdTimer?.cancel()
        if (!_state.value.controls) return
        controlsTimer?.cancel()
        _state.update { it.copy(controls = false, menu = null, scrub = null) }
        backIgnored = true
        backPause?.cancel()
        backPause = viewModelScope.launch {
            delay(backIgnoredFor)
            backIgnored = false
        }
    }

    override fun backDown() {
        backDownIgnored = backIgnored
    }

    /**
     * Back: from a list of the gear's menu (Speed, Quality) to that menu, from a menu to the
     * controls; else hides the controls, as from the subtitle delay panel, which keeps the delay
     * (NavWin); else nothing while Back is ignored after a hide, whatever is on screen (owner's
     * rule): when the key went down then, or now; else closes the card or button on screen
     * (NavKeys), else leaves.
     */
    override fun back() {
        val state = _state.value
        val ignored = backIgnored || backDownIgnored
        backDownIgnored = false
        when {
            state.menu == PlayerMenu.Speed || state.menu == PlayerMenu.Quality ->
                openMenu(PlayerMenu.Options)
            state.menu != null && state.menu != PlayerMenu.SubtitleDelay -> closeMenu()
            state.controls -> hideControls(BACK_IGNORED)
            ignored -> Unit
            state.stillWatching != null -> stopWatching()
            state.upNext != null -> dismissUpNext()
            state.skip != null -> hideSkip()
            else -> leave(null)
        }
    }

    /**
     * The app left the screen (Android's screensaver, Home): the stream stops, here and on the
     * server, and the player stays open for [onForeground]. After the end of an episode there is
     * nothing to come back to: the player closes.
     */
    fun onBackground() {
        if (closing || inBackground) return
        val card = _state.value.upNext
        if (_state.value.stillWatching != null || card?.full == true) return leave(null)
        inBackground = true
        hideControls()
        // The card or button on screen comes back with its segment.
        if (card != null) {
            hideUpNext()
            seenSegments.removeAll { it.kind == SegmentKind.Credits }
        }
        skipping?.let(seenSegments::remove)
        hideSkip()
        listOfNotNull(loading.takeIf { !started }, trackChange, watcher, reportReader).forEach {
            it.cancel()
        }
        stopReporting()
        engine.stop()
        _state.update { it.copy(loading = true) }
    }

    /**
     * The app is back: the item goes on where it was, playing or paused as it was, with the same
     * tracks and quality.
     */
    fun onForeground() {
        if (closing || !inBackground) return
        inBackground = false
        val plan = plan
        if (started && plan != null) replan(plan.audioIndex, plan.subtitleIndex, menu = null)
        else reload()
    }

    override fun leavePlayer() = leave(null)

    override fun playPause() = if (play) engine.pause() else engine.play()

    override fun resume() = engine.play()

    override fun pause() = engine.pause()

    override fun jumpBack() = seek(engine.position - _state.value.jump)

    override fun jumpForward() = seek(engine.position + _state.value.jump)

    private fun seek(to: Duration) {
        val end = _state.value.duration
        val target =
            if (end != null) to.coerceIn(Duration.ZERO, end) else to.coerceAtLeast(Duration.ZERO)
        engine.seekTo(target)
        _position.value = target
        restartReports(now = true)
    }

    /**
     * One press: the next preview picture of the server. Held: 30 s per step after 2 s, 60 s after
     * 5 s. [SCRUB_COMMIT] after the last press playback jumps there (HandScrub, NavKeys).
     */
    override fun scrub(forward: Boolean, repeat: Boolean) {
        val duration = _state.value.duration ?: return
        val interval = _state.value.trickplay?.interval ?: SCRUB_STEPS.first()
        val last =
            _state.value.trickplay?.let { it.count - 1 }
                ?: ((duration - 1.milliseconds) / interval).toInt()
        hold(repeat)
        // One press is one picture, whatever the server's interval; a held key steps by its time.
        val step =
            if (holdStep == SCRUB_STEPS[0]) 1
            else (holdStep / interval).roundToInt().coerceAtLeast(1)
        val from =
            _state.value.scrub?.index ?: (engine.position / interval).roundToInt().coerceIn(0, last)
        val index = (from + if (forward) step else -step).coerceIn(0, last)
        _state.update { it.copy(scrub = Scrub(index, step)) }
        scrubCommit?.cancel()
        scrubCommit = viewModelScope.launch {
            delay(SCRUB_COMMIT)
            jumpTo(interval * index)
        }
    }

    override fun scrubReleased() {
        released()
        _state.update { it.copy(scrub = it.scrub?.copy(step = 1)) }
    }

    override fun scrubTo(time: Duration) {
        val state = _state.value
        val duration = state.duration ?: return
        if (!state.controls) return
        val interval = state.trickplay?.interval ?: SCRUB_STEPS.first()
        val last =
            state.trickplay?.let { it.count - 1 }
                ?: ((duration - 1.milliseconds) / interval).toInt()
        controlsTimer?.cancel()
        scrubCommit?.cancel()
        val index = (time / interval).roundToInt().coerceIn(0, last)
        _state.update { it.copy(menu = null, scrub = Scrub(index, 1)) }
    }

    override fun scrubDropped() {
        val state = _state.value
        val scrub = state.scrub ?: return
        jumpTo((state.trickplay?.interval ?: SCRUB_STEPS.first()) * scrub.index)
    }

    /**
     * A new press starts [holdStep] again at its first step; held, it grows after [HOLD_30] and
     * [HOLD_60].
     */
    private fun hold(repeat: Boolean) {
        if (repeat) return
        holdTimer?.cancel()
        holdStep = SCRUB_STEPS[0]
        holdTimer = viewModelScope.launch {
            delay(HOLD_30)
            holdStep = SCRUB_STEPS[1]
            delay(HOLD_60 - HOLD_30)
            holdStep = SCRUB_STEPS[2]
        }
    }

    private fun released() {
        holdTimer?.cancel()
        holdStep = SCRUB_STEPS[0]
    }

    /** Playback jumps to [time], the controls close and playback resumes (NavKeys). */
    private fun jumpTo(time: Duration) {
        seek(time)
        hideControls()
        if (!play) engine.play()
    }

    override fun chooseChapter(start: Duration) = jumpTo(start)

    override fun previous() {
        _state.value.previous?.let(::moveTo)
    }

    override fun next() {
        _state.value.next?.let(::moveTo)
    }

    private fun moveTo(episode: Episode) {
        val show = item?.showName ?: _state.value.title?.title ?: return
        hideControls()
        stopReporting()
        engine.pause()
        movedTo = episode
        // A watched episode keeps its resume position on the server: it resumes too.
        val start = episode.watch.position
        val opening =
            PlayerOpening(
                PlayerTitle(show, episode.name, episode.seasonNumber, episode.number),
                film = false,
                backdrop = null,
                showId = choiceId,
            )
        load(episode.id, start, opening, opened = false)
    }

    override fun openMenu(menu: PlayerMenu) = setMenu(menu)

    /** The controls stay. */
    private fun closeMenu() = setMenu(null)

    private fun setMenu(menu: PlayerMenu?) {
        _state.update { it.copy(menu = menu) }
        hideLater()
    }

    override fun chooseAudio(index: Int) {
        hideControls()
        val plan = plan ?: return
        if (index == plan.audioIndex || trackChange?.isActive == true) return
        when {
            plan.isTranscoded -> replan(index, plan.subtitleIndex, PlayerMenu.Audio)
            engine.selectAudio(plan, index) -> {
                changed(plan.copy(audioIndex = index))
                saveAudio(index)
            }
            else -> _state.update { it.copy(failedTrack = PlayerMenu.Audio) }
        }
    }

    override fun chooseSubtitle(index: Int?) {
        hideControls()
        val plan = plan ?: return
        if (index == plan.subtitleIndex || trackChange?.isActive == true) return
        val new = plan.subtitleTracks.firstOrNull { it.index == index }
        val old = plan.subtitleTrack
        // Only the server draws or removes a subtitle in the picture.
        if (
            new?.delivery == SubtitleDelivery.BurnedIn || old?.delivery == SubtitleDelivery.BurnedIn
        )
            return replan(plan.audioIndex, index, PlayerMenu.Subtitles)
        val chosen = plan.copy(subtitleIndex = index)
        fileFor(chosen)
        if (engine.selectSubtitle(shown(chosen), index)) {
            subtitleBefore = Previous(plan.subtitleIndex)
            changed(chosen)
            saveSubtitle(chosen)
        } else {
            onFile = false
            _state.update { it.copy(failedTrack = PlayerMenu.Subtitles, subtitleLoading = false) }
        }
    }

    override fun chooseSpeed(speed: Float) {
        hideControls()
        engine.setSpeed(speed)
        _state.update { it.copy(speed = speed, stats = it.stats?.copy(speed = engine.speed)) }
    }

    /**
     * A new plan from the server at the current position, with [bitrate] as its limit (PlQuality).
     * On a failure the previous quality keeps playing, with a toast (HandNew).
     */
    override fun chooseQuality(bitrate: Int?) {
        hideControls()
        val plan = plan ?: return
        if (bitrate == _state.value.quality || trackChange?.isActive == true) return
        replan(plan.audioIndex, plan.subtitleIndex, PlayerMenu.Quality, bitrate)
    }

    override fun switchStats() {
        hideControls()
        _state.update { it.copy(stats = if (it.stats == null) plan?.let(::stats) else null) }
        readReport()
    }

    /**
     * A track in the video file switches to its separate file at the first delay other than 0
     * (HandNew13).
     */
    override fun setSubtitleDelay(delay: Duration) {
        engine.subtitleDelay = delay
        _state.update { it.copy(subtitleDelay = delay) }
        val plan = plan ?: return
        if (onFile) return
        fileFor(plan)
        if (onFile) engine.selectSubtitle(shown(plan), plan.subtitleIndex)
    }

    /**
     * [DELAY_STEP] per press; held, the step grows by the scrub's factors: ×3 after [HOLD_30], ×6
     * after [HOLD_60].
     */
    override fun moveSubtitleDelay(later: Boolean, repeat: Boolean) {
        hold(repeat)
        val step = DELAY_STEP * (holdStep / SCRUB_STEPS[0]).roundToInt()
        setSubtitleDelay(
            (_state.value.subtitleDelay + if (later) step else -step).coerceIn(
                -DELAY_MAX,
                DELAY_MAX,
            ),
        )
    }

    override fun subtitleDelayReleased() = released()

    private fun stats(plan: PlaybackPlan) = PlaybackStats(plan, engine.speed, report)

    /**
     * While the statistics panel shows a plan that is not direct play, the server's report of it:
     * once the server accepted the plan's start report (before, it has no session to report on), or
     * at once when the panel opens after that, then every [REPORT_READ] as jellyfin-web's playback
     * info. The plan is the server's prediction, the report what it does. A failed or empty read
     * leaves the panel as it was.
     */
    private fun readReport() {
        val plan = plan?.takeIf {
            _state.value.stats != null &&
                it.isTranscoded &&
                it.playSessionId == startedSession &&
                !closing
        }
        if (plan != null && plan.playSessionId == readSession && reportReader?.isActive == true)
            return
        reportReader?.cancel()
        readSession = plan?.playSessionId
        if (plan == null) return
        reportReader = viewModelScope.launch {
            while (true) {
                when (val read = playback.transcodeReport(plan)) {
                    is Outcome.Success ->
                        read.value?.let { new ->
                            report = new
                            _state.update { it.copy(stats = it.stats?.copy(report = new)) }
                        }
                    is Outcome.Failure -> Unit
                }
                delay(REPORT_READ)
            }
        }
    }

    private fun changed(plan: PlaybackPlan) {
        setPlan(plan)
        restartReports(now = true)
    }

    /**
     * A change the stream cannot make itself: a new plan from the server, as the KDoc of
     * [PlaybackPlan] says. With no [menu], the retry after a player error ([onError]), whose old
     * session stops as failed, or the return to the app ([onForeground]), whose old session has
     * stopped: a failure leaves.
     */
    private fun replan(
        audio: Int?,
        subtitle: Int?,
        menu: PlayerMenu?,
        bitrate: Int? = _state.value.quality,
    ) {
        val old = plan ?: return
        subtitleBefore = null
        trackChange = viewModelScope.launch {
            reporter?.cancel()
            val wasReported = reportedSession == old.playSessionId
            reportedSession = null
            // Through PlayerStops, as the server's session and transcode stay open without it: a
            // cancel of this change (Back, the end of "Still watching", the next episode) must not
            // cancel the stop.
            val position = engine.position
            if (wasReported)
                playerStops.wait(
                    playerStops.send(old.itemId, position) {
                        reports.withLock {
                            playback.reportStop(old, position, failed = menu == null)
                        }
                    },
                )
            when (
                val prepared =
                    playback.prepare(
                        itemId,
                        engine.position,
                        audio,
                        subtitle,
                        capabilities(bitrate),
                        convert,
                    )
            ) {
                is Outcome.Success -> {
                    _state.update { it.copy(quality = bitrate) }
                    fileFor(prepared.value)
                    setPlan(prepared.value)
                    engine.open(shown(prepared.value), engine.position, play)
                    if (menu == PlayerMenu.Audio && audio != null) saveAudio(audio)
                    if (menu == PlayerMenu.Subtitles)
                        saveSubtitle(prepared.value.copy(subtitleIndex = subtitle))
                }
                is Outcome.Failure -> {
                    if (signInAgainIfEnded(prepared.error, accounts, replace)) return@launch
                    if (menu == null)
                        return@launch leave(if (started) PlayerToast.Stopped else cantPlay())
                    _state.update { it.copy(failedTrack = menu) }
                    // The previous plan keeps playing: the server hears of it again.
                    if (wasReported) {
                        reportedSession = old.playSessionId
                        report { playback.reportStart(old, engine.position, paused = !play) }
                        restartReports(now = false)
                    }
                }
            }
        }
    }

    /**
     * Saves the audio track chosen in the menu for the show or the film, on this device; the track
     * the language settings give removes the saved one. The subtitles saved stay as they are.
     */
    private fun saveAudio(index: Int) {
        val id = choiceId ?: return
        val preferred = preferred ?: return
        val choice =
            plan
                ?.audioTracks
                ?.firstOrNull { it.index == index }
                ?.takeIf { index != preferred.audioIndex }
                ?.let { AudioChoice(it.language, index) }
        viewModelScope.launch {
            accounts
                .changeTrackOverride(id) { it.copy(audio = choice) }
                .logFailure("saving a track choice")
        }
    }

    /** As [saveAudio], for the subtitles of [plan], off included. */
    private fun saveSubtitle(plan: PlaybackPlan) {
        val id = choiceId ?: return
        val preferred = preferred ?: return
        val track = plan.subtitleTrack
        val choice =
            if (plan.subtitleIndex == preferred.subtitleIndex) null
            else
                SubtitleChoice(
                    track?.language,
                    track?.isForced == true,
                    track?.isExternalFile == true,
                    track?.index,
                )
        viewModelScope.launch {
            accounts
                .changeTrackOverride(id) { it.copy(subtitles = choice) }
                .logFailure("saving a track choice")
        }
    }

    override fun toastShown() = _state.update { it.copy(failedTrack = null) }

    /** Progress reports at their interval; with [now], one at once. */
    private fun restartReports(now: Boolean) {
        reporter?.cancel()
        val plan = plan ?: return
        if (closing || reportedSession != plan.playSessionId) return
        reporter = viewModelScope.launch {
            if (!now) delay(if (play) PLAYING_REPORT else PAUSED_REPORT)
            while (true) {
                report { playback.reportProgress(plan, engine.position, paused = !play) }
                delay(if (play) PLAYING_REPORT else PAUSED_REPORT)
            }
        }
    }

    /**
     * The stop of the current plan, sent in order after the reports before it, even if the player
     * closes.
     */
    private fun stopReporting() {
        reporter?.cancel()
        val plan = plan ?: return
        val position = engine.position
        if (reportedSession == plan.playSessionId) {
            // Through PlayerStops: Back right after Next must not cancel it.
            playerStops.send(plan.itemId, position) {
                reports.withLock { playback.reportStop(plan, position) }
            }
        }
        reportedSession = null
    }

    private suspend fun report(call: suspend () -> Outcome<Unit>): Outcome<Unit> {
        val result = reports.withLock { call() }
        if (result is Outcome.Failure && !closing)
            signInAgainIfEnded(result.error, accounts, replace)
        return result
    }

    /**
     * The next episode is not played: the player closes and the show detail opens on it
     * (HandPlayer).
     */
    private fun leaveTo(next: Episode) {
        val show = item?.showId ?: return leave(null)
        leave(null, Screen.Show(show, next.id, next.seasonId), following = true)
    }

    /** [failed]: playback stopped on a player or stream error, which the stop report says. */
    private fun leave(
        toast: PlayerToast?,
        show: Screen.Show? = null,
        following: Boolean = false,
        failed: Boolean = false,
    ) {
        if (closing) return
        closing = true
        listOfNotNull(
                loading,
                trackChange,
                controlsTimer,
                reporter,
                backPause,
                watcher,
                skipTimer,
                upNextTimer,
                stillTimer,
                holdTimer,
                scrubCommit,
                reportReader,
            )
            .forEach { it.cancel() }
        // Only the session the server heard of is stopped, once.
        val plan = plan?.takeIf { it.playSessionId == reportedSession }
        reportedSession = null
        val position = engine.position
        engine.stop()
        val detail =
            show
                ?: movedTo?.let { episode ->
                    item?.showId?.let { Screen.Show(it, episode.id, episode.seasonId) }
                }
        if (plan != null)
            playerStops.send(plan.itemId, position) {
                reports.withLock { playback.reportStop(plan, position, failed) }
            }
        close(PlayerExit(toast, detail, following))
    }

    override fun onCleared() {
        engine.listener = null
        engine.release()
    }

    private fun Item.toTitle(): PlayerTitle {
        val show = showName
        return if (kind == ItemKind.Episode && show != null)
            PlayerTitle(show, name, seasonNumber, episodeNumber)
        else PlayerTitle(name, year = year)
    }

    internal companion object {
        val CONTROLS_TIME = 5.seconds
        val BACK_IGNORED = 500.milliseconds

        /**
         * Back after the controls hid by themselves (timer, scrub jump, a choice): the owner's
         * value.
         */
        val AUTO_HIDE_BACK_IGNORED = 1.seconds
        val TICK = 500.milliseconds

        /**
         * jellyfin-androidtv's PlaybackController: PROGRESS_REPORTING_INTERVAL and
         * PROGRESS_REPORTING_PAUSE_INTERVAL.
         */
        val PLAYING_REPORT = 3.seconds
        val PAUSED_REPORT = 15.seconds

        /** jellyfin-web's playerstats reads the session again after 10 s. */
        val REPORT_READ = 10.seconds

        /**
         * HandScrub: one picture per press (10 s, the step without pictures), 30 s after 2 s held,
         * 60 s after 5 s. The jump comes 1 s after the last press: the owner's value, in place of
         * HandScrub's 0.5 s.
         */
        val SCRUB_STEPS = listOf(10.seconds, 30.seconds, 60.seconds)
        val HOLD_30 = 2.seconds
        val HOLD_60 = 5.seconds
        val SCRUB_COMMIT = 1.seconds

        /**
         * The centre preview picture of ScrubB is 520 px wide: the server's width nearest to it is
         * used.
         */
        const val SCRUB_IMAGE_WIDTH = 520

        /** Chapter pictures of PlayerChapters: 256 × 144 px. */
        const val CHAPTER_WIDTH = 256
        const val CHAPTER_HEIGHT = 144

        /**
         * The language settings are awaited this long after the plan, before the item starts
         * without them.
         */
        val LANGUAGES_WAIT = 1.seconds

        /** HandNew: with no answer for 60 seconds the player closes. */
        val STILL_WATCHING_TIME = 60.seconds

        /**
         * Format asked for the separate file of a subtitle track in the video file
         * ([dev.naison.crossfin.core.SubtitleTrack.fileUrl]).
         */
        const val FILE_FORMAT = "srt"

        /** How often the fill of the Skip button and of "Play now" grows. */
        val FILL_TICK = 100.milliseconds
    }
}

/** The part of the way from [from] to [to] that [position] has gone, from 0 to 1. */
private fun part(position: Duration, from: Duration, to: Duration): Float =
    if (to <= from) 1f else ((position - from) / (to - from)).toFloat().coerceIn(0f, 1f)

/**
 * The server's way of naming an audio track (MediaStream.DisplayTitle, server 12.4): the profile,
 * else the codec with the Dolby and DTS names, then the channel layout.
 */
internal fun AudioTrack.toOption(): TrackOption {
    val codecName =
        profile?.takeUnless { it.equals("lc", ignoreCase = true) } ?: codec?.let(::audioCodecName)
    val layout =
        channelLayout?.replaceFirstChar { it.uppercaseChar() } ?: channels?.let { "$it ch" }
    val format = listOfNotNull(codecName, layout).joinToString(" ").ifEmpty { null }
    val languageName = language?.let(::languageName)
    return TrackOption(
        index,
        title ?: languageName ?: serverLabel ?: format.orEmpty(),
        languageName.takeIf { title != null },
        format,
    )
}

internal fun SubtitleTrack.toOption(): TrackOption {
    val languageName = language?.let(::languageName)
    val format = codec?.let {
        if (it.equals("subrip", ignoreCase = true)) "SRT" else it.uppercase()
    }
    return TrackOption(
        index,
        title ?: languageName ?: serverLabel ?: format.orEmpty(),
        languageName.takeIf { title != null },
        format,
        isExternalFile,
    )
}

private fun audioCodecName(codec: String) =
    when (codec.lowercase()) {
        "ac3" -> "Dolby Digital"
        "eac3" -> "Dolby Digital+"
        "dca" -> "DTS"
        else -> codec.uppercase()
    }

/**
 * Choices of the Quality menu, in bits per second: the list of "Video quality" (SetQuality) and the
 * 420 kbps of PlQuality. The menu shows those below the source's bitrate.
 */
internal val QUALITIES =
    listOf(
        120_000_000,
        80_000_000,
        40_000_000,
        20_000_000,
        10_000_000,
        6_000_000,
        4_000_000,
        3_000_000,
        1_500_000,
        720_000,
        420_000,
    )

/**
 * Subtitle delay: the owner's values, in place of the boards' ±3 s scale; a held key steps further
 * ([PlayerViewModel.moveSubtitleDelay]).
 */
internal val DELAY_STEP = 50.milliseconds
internal val DELAY_MAX = 10.seconds

/** Speeds of the Speed menu (PlSpeed). */
internal val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/** The statistics panel's lines (PlStats), as the board writes them: "mkv, 2.97 GB, 7.7 Mbps". */
internal fun statsLines(stats: PlaybackStats, units: Units): StatsLines {
    val plan = stats.plan
    val report = stats.report
    val source = plan.source
    val video = source.video
    val audio = plan.audioTrack
    fun line(vararg parts: String?) = parts.filterNotNull().joinToString(", ").ifEmpty { null }
    fun bitrate(value: Int) = units.bitrate(value, units.statsKilobits)
    // playerstats.js leaves out an empty codec (`if (videoCodec)`).
    fun target(codec: String?, direct: Boolean) =
        codec?.takeIf { it.isNotEmpty() }?.uppercase()?.let { if (direct) "$it (direct)" else it }
    // Until the server reports, the plan: a remux is SupportsDirectStream, but a plan that
    // re-encodes the sound alone is a transcode for PlaybackInfo, so it shows as Transcode until
    // the report.
    val method =
        when {
            plan.method == PlayMethod.DirectPlay -> ShownMethod.DirectPlay
            report == null ->
                if (plan.method == PlayMethod.DirectStream) ShownMethod.Remux
                else ShownMethod.Transcode
            (report.videoDirect || report.videoCodec.isNullOrEmpty()) && report.audioDirect ->
                ShownMethod.Remux
            report.videoDirect -> ShownMethod.DirectStream
            else -> ShownMethod.Transcode
        }
    // playerstats.js, getTranscodingStats: channels, bitrate, progress and speed only when
    // transcoding; a value of 0 is left out as there. The speed is the server's frame rate over the
    // file's reference frame rate, left out without one (getDisplayTranscodeFps).
    val transcoding = report?.takeIf { method == ShownMethod.Transcode }
    val frameRate =
        transcoding
            ?.frameRate
            ?.takeIf { it > 0f }
            ?.let { rate ->
                val fps = units.format(units.frames, units.number(rate.toDouble(), 2))
                video
                    ?.frameRate
                    ?.takeIf { it > 0f }
                    ?.let { "$fps (${units.fixed(rate.toDouble() / it, 2)}x)" } ?: fps
            }
    return StatsLines(
        method = method,
        speed = units.speed(stats.speed),
        targetCodecs =
            report?.let {
                line(
                    target(it.videoCodec, it.videoDirect),
                    target(it.audioCodec, it.audioDirect),
                    transcoding
                        ?.audioChannels
                        ?.takeIf { channels -> channels > 0 }
                        ?.let { channels -> "$channels Ch" },
                    transcoding?.bitrate?.takeIf { bitrate -> bitrate > 0 }?.let(units::webBitrate),
                )
            },
        progress =
            listOfNotNull(
                    transcoding
                        ?.progress
                        ?.takeIf { it > 0.0 }
                        ?.let { units.format(units.percent, units.fixed(it, 1)) },
                    frameRate,
                )
                .joinToString(" / ")
                .ifEmpty { null },
        reasons = report?.reasons ?: plan.reasons,
        container =
            line(
                source.container,
                source.size?.let { units.format(units.gigabytes, units.number(it / 1e9, 2)) },
                source.bitrate?.let(::bitrate),
            ),
        videoCodec = video?.codec?.uppercase(),
        videoAttributes =
            video?.let {
                line(
                    it.profile,
                    it.level?.let { level -> "Lv ${units.number(level, 1)}" },
                    it.bitrate?.let(::bitrate),
                    it.frameRate?.let { rate ->
                        units.format(units.frames, units.number(rate.toDouble(), 2))
                    },
                )
            },
        videoBitDepth =
            video?.let {
                line(
                    it.bitDepth?.let { depth -> units.format(units.bits, "$depth") },
                    it.pixelFormat,
                    it.hdr?.let(::hdrName) ?: "SDR",
                )
            },
        videoColors =
            video?.let {
                listOfNotNull(it.colorPrimaries, it.colorTransfer, it.colorSpace)
                    .distinct()
                    .joinToString(", ")
                    .ifEmpty { null }
            },
        audioCodec = audio?.codec?.uppercase(),
        audioAttributes =
            audio?.let {
                line(
                    it.channels?.let { channels -> "$channels Ch" },
                    it.bitrate?.let(::bitrate),
                    it.sampleRate?.let { rate -> "$rate Hz" },
                )
            },
    )
}

/** [DelayLine] of the subtitles [plan] shows. */
private fun delayLine(plan: PlaybackPlan): DelayLine {
    val track = plan.subtitleTrack ?: return DelayLine.Dimmed
    return when {
        track.image -> DelayLine.ImageSize
        track.delivery == SubtitleDelivery.External ||
            (track.delivery == SubtitleDelivery.Embedded && track.fileUrl != null) ->
            DelayLine.Usable
        else -> DelayLine.Dimmed
    }
}

private fun hdrName(hdr: HdrFormat) =
    when (hdr) {
        HdrFormat.Hdr10 -> "HDR10"
        HdrFormat.Hdr10Plus -> "HDR10+"
        HdrFormat.DolbyVision -> "Dolby Vision"
        HdrFormat.Hlg -> "HLG"
    }

/** [value] rounded to [decimals], without trailing zeros, with a dot: "7.7", "2.97", "25". */
private fun short(value: Double, decimals: Int): String {
    var factor = 1L
    repeat(decimals) { factor *= 10 }
    val rounded = (value * factor).roundToLong()
    val whole = rounded / factor
    val fraction = (rounded % factor).toString().padStart(decimals, '0').trimEnd('0')
    return if (fraction.isEmpty()) "$whole" else "$whole.$fraction"
}
