package dev.naison.crossfin.ui.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.AudioTrack
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlaybackRepository
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleTrack
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.signInAgainIfEnded
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Title lines: a film's name and [year], or a show's name and "S1 E6 · [episodeName]". */
data class PlayerTitle(val title: String, val episodeName: String? = null, val season: Int? = null, val number: Int? = null, val year: Int? = null)

/**
 * A line of the Audio or Subtitles menu: [name], then in grey the [language] when the name is the
 * track's title, the [format] ("Dolby Digital+ 5.1", "SRT") and "External" for a separate file.
 */
data class TrackOption(val index: Int, val name: String, val language: String?, val format: String?, val external: Boolean = false)

enum class PlayerMenu { Audio, Subtitles }

/** Toast on the screen the player closes to (boards PbErrStart, PbErrStop). */
enum class PlayerToast { CantPlayEpisode, CantPlayFilm, Stopped }

/** How the player closed. [show]: the show detail to open in place of the one below, on the episode played last. */
data class PlayerExit(val toast: PlayerToast? = null, val show: Screen.Show? = null)

/**
 * [loading]: board PlLoad2, until the video shows. [controls]: the controls are on screen, with
 * [menu] open over them. [previous] and [next] are null when there is none or they are not known.
 * [failedTrack]: a track change failed, until its toast shows (PlToastTrack).
 */
data class PlayerUiState(
    val title: PlayerTitle? = null,
    val backdrop: String? = null,
    val loading: Boolean = true,
    val buffering: Boolean = false,
    val playing: Boolean = true,
    val controls: Boolean = false,
    val menu: PlayerMenu? = null,
    val position: Duration = Duration.ZERO,
    val duration: Duration? = null,
    val audio: List<TrackOption> = emptyList(),
    val audioIndex: Int? = null,
    val subtitles: List<TrackOption> = emptyList(),
    val subtitleIndex: Int? = null,
    val episode: Boolean = false,
    val previous: Episode? = null,
    val next: Episode? = null,
    val failedTrack: PlayerMenu? = null,
)

/** What the user can do in the player. Default bodies do nothing, for screenshots. */
interface PlayerActions {
    /** Any key: the controls stay 3 seconds more. */
    fun onKey() {}
    fun showControls() {}
    fun back() {}
    fun playPause() {}
    fun jumpBack() {}
    fun jumpForward() {}
    fun previous() {}
    fun next() {}
    fun openMenu(menu: PlayerMenu) {}
    fun chooseAudio(index: Int) {}
    fun chooseSubtitle(index: Int?) {}

    /** The gear button: the "Playback options" menu (PlMore2) is not built yet. */
    fun options() {}
    fun toastShown() {}
}

/**
 * The player. The item and the stream are asked at once; playback starts with the stream, the item
 * (titles, chapters) and then the neighbouring episodes come beside it (the owner's Speed rule).
 *
 * The server hears of the playback as jellyfin-androidtv tells it: start once the video shows,
 * progress every 3 s while playing and every 15 s while paused, at once on pause, play and seek, and
 * stop with the last position when the player closes, also for the background, an error or the end.
 * The player closes only once the stop is sent (or [STOP_WAIT] passed), so that the screen below
 * reads the new position when it reloads; nothing is sent after it closed.
 */
class PlayerViewModel(
    private val playback: PlaybackRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    val engine: PlayerEngine,
    itemId: String,
    start: Duration,
    private val replace: (List<Screen>) -> Unit,
    private val close: (PlayerExit) -> Unit,
) : ViewModel(), PlayerActions, PlayerEngine.Listener {
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var itemId = itemId
    private var item: Item? = null
    private var plan: PlaybackPlan? = null

    /** Play session whose start the server was sent. */
    private var reportedSession: String? = null

    /** The video of the current item has shown once. */
    private var started = false

    /** The user's choice; the engine may wait for data meanwhile. */
    private var play = true

    /** Episode moved to with Previous or Next. */
    private var movedTo: Episode? = null

    /** The plan to go back to if the reload for a new external subtitle fails. */
    private var beforeSubtitle: PlaybackPlan? = null
    private var closing = false
    private var backIgnored = false

    private var loading: Job? = null
    private var trackChange: Job? = null
    private var controlsTimer: Job? = null
    private var ticker: Job? = null
    private var reporter: Job? = null
    private var backPause: Job? = null
    private val reports = Mutex()

    init {
        engine.listener = this
        load(itemId, resumePoint(start), title = null)
    }

    private fun load(id: String, start: Duration, title: PlayerTitle?) {
        loading?.cancel()
        itemId = id
        item = null
        plan = null
        started = false
        play = true
        _state.update { PlayerUiState(title = title, backdrop = it.backdrop) }
        loading = viewModelScope.launch {
            val itemCall = async { playback.playerItem(id) }
            launch {
                when (val prepared = playback.prepare(id, start, null, null, engine.capabilities)) {
                    is Outcome.Success -> if (!closing) {
                        setPlan(prepared.value)
                        engine.open(prepared.value, start, play = true)
                    }
                    is Outcome.Failure -> failedToStart(prepared.error)
                }
            }
            val loaded = when (val result = itemCall.await()) {
                is Outcome.Success -> result.value.item
                is Outcome.Failure -> return@launch failedToStart(result.error)
            }
            item = loaded
            _state.update {
                it.copy(
                    title = loaded.toTitle(),
                    backdrop = loaded.backdropImage?.let { image -> images.url(image, 1920, 1080) } ?: it.backdrop,
                    episode = loaded.kind == ItemKind.Episode,
                )
            }
            // Unknown neighbours (a failure) leave the buttons as with none: playback goes on.
            val neighbours = (playback.neighbours(loaded) as? Outcome.Success)?.value ?: return@launch
            _state.update { it.copy(previous = neighbours.previous, next = neighbours.next) }
        }
    }

    private fun setPlan(plan: PlaybackPlan) {
        this.plan = plan
        _state.update {
            it.copy(
                duration = plan.duration,
                audio = plan.audioTracks.map { track -> track.toOption() },
                audioIndex = plan.audioIndex,
                subtitles = plan.subtitleTracks.map { track -> track.toOption() },
                subtitleIndex = plan.subtitleIndex,
            )
        }
    }

    private fun failedToStart(error: DataError) {
        if (closing) return
        if (signInAgainIfEnded(error, accounts, replace)) {
            closing = true
            return
        }
        leave(cantPlay())
    }

    private fun cantPlay() = if (item?.kind == ItemKind.Movie) PlayerToast.CantPlayFilm else PlayerToast.CantPlayEpisode

    override fun onState(state: EngineState) {
        if (closing) return
        when (state) {
            EngineState.Loading -> _state.update { it.copy(buffering = true) }
            EngineState.Ready -> {
                started = true
                beforeSubtitle = null
                _state.update { it.copy(loading = false, buffering = false, position = engine.position) }
                val plan = plan ?: return
                if (reportedSession != plan.playSessionId) {
                    reportedSession = plan.playSessionId
                    val position = engine.position
                    viewModelScope.launch { report { playback.reportStart(plan, position, paused = !play) } }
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

    override fun onError() {
        if (closing) return
        val previous = beforeSubtitle
        if (previous != null) {
            beforeSubtitle = null
            setPlan(previous)
            engine.open(previous, engine.position, play)
            _state.update { it.copy(failedTrack = PlayerMenu.Subtitles) }
            return
        }
        leave(if (started) PlayerToast.Stopped else cantPlay())
    }

    /**
     * The video reached its end. Nothing comes next in part 1, as for a film or the last episode
     * (HandPlayer): the player closes. The "Up next" card decides here what follows.
     */
    private fun itemEnded() = leave(null)

    override fun onKey() {
        if (!_state.value.controls) return
        controlsTimer?.cancel()
        controlsTimer = viewModelScope.launch {
            delay(CONTROLS_TIME)
            hideControls()
        }
    }

    override fun showControls() {
        if (_state.value.loading || closing) return
        _state.update { it.copy(controls = true, position = engine.position) }
        onKey()
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (true) {
                delay(TICK)
                _state.update { it.copy(position = engine.position) }
            }
        }
    }

    private fun hideControls() {
        if (!_state.value.controls) return
        controlsTimer?.cancel()
        ticker?.cancel()
        _state.update { it.copy(controls = false, menu = null) }
        // A second Back right after the controls hide does not stop the video (NavKeys).
        backIgnored = true
        backPause?.cancel()
        backPause = viewModelScope.launch {
            delay(BACK_IGNORED)
            backIgnored = false
        }
    }

    override fun back() {
        when {
            _state.value.controls -> hideControls()
            backIgnored -> Unit
            else -> leave(null)
        }
    }

    /** The app left the screen: playback stops and the player closes. */
    fun onBackground() = leave(null)

    override fun playPause() = if (play) engine.pause() else engine.play()

    override fun jumpBack() = seek(engine.position - PlaybackDefaults.JumpLength)

    override fun jumpForward() = seek(engine.position + PlaybackDefaults.JumpLength)

    private fun seek(to: Duration) {
        val end = _state.value.duration
        val target = if (end != null) to.coerceIn(Duration.ZERO, end) else to.coerceAtLeast(Duration.ZERO)
        engine.seekTo(target)
        _state.update { it.copy(position = target) }
        restartReports(now = true)
    }

    override fun previous() {
        _state.value.previous?.let(::moveTo)
    }

    override fun next() {
        _state.value.next?.let(::moveTo)
    }

    private fun moveTo(episode: Episode) {
        val series = item?.seriesName ?: _state.value.title?.title ?: return
        hideControls()
        stopReporting()
        engine.pause()
        movedTo = episode
        val start = if (!episode.watch.played) episode.watch.position else Duration.ZERO
        load(episode.id, resumePoint(start), PlayerTitle(series, episode.name, episode.seasonNumber, episode.number))
    }

    override fun openMenu(menu: PlayerMenu) = _state.update { it.copy(menu = menu) }

    override fun chooseAudio(index: Int) {
        hideControls()
        val plan = plan ?: return
        if (index == plan.audioIndex || trackChange?.isActive == true) return
        when {
            plan.isTranscoded -> replan(index, plan.subtitleIndex, PlayerMenu.Audio)
            engine.selectAudio(plan, index) -> changed(plan.copy(audioIndex = index))
            else -> _state.update { it.copy(failedTrack = PlayerMenu.Audio) }
        }
    }

    override fun chooseSubtitle(index: Int?) {
        hideControls()
        val plan = plan ?: return
        if (index == plan.subtitleIndex || trackChange?.isActive == true) return
        val new = plan.subtitleTracks.firstOrNull { it.index == index }
        val old = plan.subtitleTracks.firstOrNull { it.index == plan.subtitleIndex }
        when {
            // Only the server draws or removes a subtitle in the picture.
            new?.delivery == SubtitleDelivery.BurnedIn || old?.delivery == SubtitleDelivery.BurnedIn ->
                replan(plan.audioIndex, index, PlayerMenu.Subtitles)
            new?.delivery == SubtitleDelivery.External -> {
                beforeSubtitle = plan
                val next = plan.copy(subtitleIndex = index)
                changed(next)
                engine.open(next, engine.position, play)
            }
            engine.selectSubtitle(plan, index) -> changed(plan.copy(subtitleIndex = index))
            else -> _state.update { it.copy(failedTrack = PlayerMenu.Subtitles) }
        }
    }

    private fun changed(plan: PlaybackPlan) {
        setPlan(plan)
        restartReports(now = true)
    }

    /** A track change the stream cannot make itself: a new plan from the server, as the KDoc of [PlaybackPlan] says. */
    private fun replan(audio: Int?, subtitle: Int?, menu: PlayerMenu) {
        val old = plan ?: return
        trackChange = viewModelScope.launch {
            reporter?.cancel()
            if (reportedSession == old.playSessionId) report { playback.reportStop(old, engine.position) }
            reportedSession = null
            when (val prepared = playback.prepare(itemId, engine.position, audio, subtitle, engine.capabilities)) {
                is Outcome.Success -> {
                    setPlan(prepared.value)
                    engine.open(prepared.value, engine.position, play)
                }
                is Outcome.Failure -> {
                    if (signInAgainIfEnded(prepared.error, accounts, replace)) return@launch
                    _state.update { it.copy(failedTrack = menu) }
                    // The previous plan keeps playing: the server hears of it again.
                    reportedSession = old.playSessionId
                    report { playback.reportStart(old, engine.position, paused = !play) }
                    restartReports(now = false)
                }
            }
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

    /** The stop of the current plan, sent in order after the reports before it. */
    private fun stopReporting() {
        reporter?.cancel()
        val plan = plan ?: return
        val position = engine.position
        if (reportedSession == plan.playSessionId) {
            viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) { report { playback.reportStop(plan, position) } }
        }
        reportedSession = null
    }

    private suspend fun report(call: suspend () -> Outcome<Unit>) {
        val result = reports.withLock { call() }
        if (result is Outcome.Failure && !closing) signInAgainIfEnded(result.error, accounts, replace)
    }

    private fun leave(toast: PlayerToast?) {
        if (closing) return
        closing = true
        listOfNotNull(loading, trackChange, controlsTimer, ticker, reporter, backPause).forEach { it.cancel() }
        val plan = plan
        val position = engine.position
        engine.pause()
        val show = movedTo?.let { episode -> item?.seriesId?.let { Screen.Show(it, episode.id, episode.seasonId) } }
        viewModelScope.launch {
            if (plan != null) withTimeoutOrNull(STOP_WAIT) { reports.withLock { playback.reportStop(plan, position) } }
            close(PlayerExit(toast, show))
        }
    }

    override fun onCleared() {
        engine.listener = null
        engine.release()
    }

    private fun Item.toTitle(): PlayerTitle {
        val series = seriesName
        return if (kind == ItemKind.Episode && series != null) PlayerTitle(series, name, seasonNumber, episodeNumber) else PlayerTitle(name, year = year)
    }

    internal companion object {
        val CONTROLS_TIME = 3.seconds
        val BACK_IGNORED = 500.milliseconds
        val TICK = 500.milliseconds

        /** jellyfin-androidtv's PlaybackController: PROGRESS_REPORTING_INTERVAL and PROGRESS_REPORTING_PAUSE_INTERVAL. */
        val PLAYING_REPORT = 3.seconds
        val PAUSED_REPORT = 15.seconds
        val STOP_WAIT = 2.seconds
    }
}

/** [start] moved back by "Resume a little earlier", when playback resumes. */
private fun resumePoint(start: Duration) =
    if (start > Duration.ZERO) (start - PlaybackDefaults.ResumeEarlier).coerceAtLeast(Duration.ZERO) else start

/**
 * The server's way of naming an audio track (MediaStream.DisplayTitle, server 12.4): the profile, else
 * the codec with the Dolby and DTS names, then the channel layout.
 */
internal fun AudioTrack.toOption(): TrackOption {
    val codecName = profile?.takeUnless { it.equals("lc", ignoreCase = true) } ?: codec?.let(::audioCodecName)
    val layout = channelLayout?.replaceFirstChar { it.uppercaseChar() } ?: channels?.let { "$it ch" }
    val format = listOfNotNull(codecName, layout).joinToString(" ").ifEmpty { null }
    val languageName = language?.let(::languageName)
    return TrackOption(index, title ?: languageName ?: serverLabel ?: format.orEmpty(), languageName.takeIf { title != null }, format)
}

internal fun SubtitleTrack.toOption(): TrackOption {
    val languageName = language?.let(::languageName)
    val format = codec?.let { if (it.equals("subrip", ignoreCase = true)) "SRT" else it.uppercase() }
    return TrackOption(index, title ?: languageName ?: serverLabel ?: format.orEmpty(), languageName.takeIf { title != null }, format, isExternalFile)
}

private fun audioCodecName(codec: String) = when (codec.lowercase()) {
    "ac3" -> "Dolby Digital"
    "eac3" -> "Dolby Digital+"
    "dca" -> "DTS"
    else -> codec.uppercase()
}

/** The name of an ISO 639-2 language in the TV's language, such as "English" for "eng". Null when unknown. */
internal expect fun languageName(code: String): String?
