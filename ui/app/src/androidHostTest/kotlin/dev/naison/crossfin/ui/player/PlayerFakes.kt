package dev.naison.crossfin.ui.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.test.core.app.ApplicationProvider
import dev.naison.crossfin.core.AudioTrack
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlaybackRepository
import dev.naison.crossfin.core.PlayerCapabilities
import dev.naison.crossfin.core.PlayerItem
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.SourceFacts
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.SubtitleTrack
import dev.naison.crossfin.core.TranscodeReport
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import dev.naison.crossfin.ui.testCoroutines
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay

/**
 * [PlaybackRepository] for view model tests. [calls] lists every call in order; the answers of
 * [playerItem] and [prepare] wait for the test, the reports answer at once.
 */
class FakePlayback : PlaybackRepository {
    val calls = mutableListOf<String>()

    /** The bitrate limit of each [prepare]. */
    val bitrates = mutableListOf<Int>()

    /** The sound formats of each [prepare]. */
    val audioCodecs = mutableListOf<Set<String>>()
    val items = mutableMapOf<String, CompletableDeferred<Outcome<PlayerItem>>>()
    val plans = ArrayDeque<CompletableDeferred<Outcome<PlaybackPlan>>>()
    var neighboursAnswer: Outcome<Neighbours> = Outcome.Success(Neighbours(null, null))
    var reportAnswer: Outcome<Unit> = Outcome.Success(Unit)

    /** How long a stop report takes before it reaches the server (and [calls]). */
    var stopTime: Duration = Duration.ZERO

    /** The play session of each [transcodeReport] call, and its answer. */
    val reportReads = mutableListOf<String>()
    var transcodeAnswer: Outcome<TranscodeReport?> = Outcome.Success(null)

    fun item(id: String) = items.getOrPut(id) { CompletableDeferred() }

    /** The answer of the next [prepare] call. */
    fun plan() = CompletableDeferred<Outcome<PlaybackPlan>>().also { plans.addLast(it) }

    override suspend fun playerItem(itemId: String): Outcome<PlayerItem> {
        calls += "item $itemId"
        return item(itemId).await()
    }

    override suspend fun neighbours(item: Item): Outcome<Neighbours> {
        calls += "neighbours ${item.id}"
        return neighboursAnswer
    }

    /** The cast of any show; not in [calls]. */
    var castAnswer: Outcome<List<Credit>> = Outcome.Success(emptyList())

    override suspend fun showCast(showId: String) = castAnswer

    override suspend fun prepare(
        itemId: String,
        start: Duration,
        audioIndex: Int?,
        subtitleIndex: Int?,
        capabilities: PlayerCapabilities,
        convert: Conversion?,
    ): Outcome<PlaybackPlan> {
        calls +=
            "prepare $itemId $start a=$audioIndex s=$subtitleIndex${convert?.let { " convert=$it" } ?: ""}"
        bitrates += capabilities.maxBitrate
        audioCodecs += capabilities.audioCodecs
        return (plans.removeFirstOrNull() ?: CompletableDeferred()).await()
    }

    override suspend fun transcodeReport(plan: PlaybackPlan): Outcome<TranscodeReport?> {
        reportReads += plan.playSessionId
        return transcodeAnswer
    }

    override suspend fun reportStart(plan: PlaybackPlan, position: Duration, paused: Boolean) =
        report("start ${plan.playSessionId} $position${if (paused) " paused" else ""}")

    override suspend fun reportProgress(plan: PlaybackPlan, position: Duration, paused: Boolean) =
        report(
            "progress ${plan.playSessionId} a=${plan.audioIndex} s=${plan.subtitleIndex} $position${if (paused) " paused" else ""}",
        )

    override suspend fun reportStop(plan: PlaybackPlan, position: Duration) =
        report("stop ${plan.playSessionId} $position")

    override suspend fun subtitleFile(track: SubtitleTrack): Outcome<ByteArray> =
        Outcome.Failure(DataError.NotFound)

    override suspend fun reportStop(
        plan: PlaybackPlan,
        position: Duration,
        failed: Boolean,
    ): Outcome<Unit> {
        delay(stopTime)
        return report("stop ${plan.playSessionId} $position${if (failed) " failed" else ""}")
    }

    private fun report(call: String): Outcome<Unit> {
        calls += call
        return reportAnswer
    }

    val reports
        get() = calls.filter {
            it.startsWith("start") || it.startsWith("progress") || it.startsWith("stop")
        }
}

/** [PlayerEngine] that plays nothing: the test moves [position] and sends the events. */
class FakeEngine : PlayerEngine {
    @Composable override fun Video(keepScreenOn: Boolean, fit: PictureFit) = Unit

    @Composable override fun Subtitles(bottom: Int, look: SubtitleSettings) = Unit

    override suspend fun capabilities() =
        PlayerCapabilities(
            emptySet(),
            emptySet(),
            setOf("aac", "ac3", "eac3"),
            emptySet(),
            1920,
            1080,
            8,
            120_000_000,
            emptySet(),
            emptySet(),
        )

    override var position: Duration = Duration.ZERO
    private var actualSpeed = 1f
    override val speed
        get() = actualSpeed

    /**
     * The speed the engine keeps whatever is asked, as with passthrough sound; null plays what is
     * asked.
     */
    var fixedSpeed: Float? = null
    override var subtitleDelay: Duration = Duration.ZERO
    var stopped = false
    override var listener: PlayerEngine.Listener? = null
    val opened = mutableListOf<String>()
    val selected = mutableListOf<String>()

    /** The plan of the last [open] or [selectSubtitle]. */
    var shown: PlaybackPlan? = null
    var selects = true
    var released = false
    var playing = false

    /** The separate subtitle file asked last, and whether it was read ([subtitleLoaded]). */
    private var externalUrl: String? = null
    private var externalRead = false

    /**
     * As ExoPlayerEngine: the same file asked again is not read again, and tells at once that it is
     * read.
     */
    private fun showExternal(plan: PlaybackPlan, index: Int?) {
        val url =
            plan.subtitleTracks
                .firstOrNull { it.index == index && it.delivery == SubtitleDelivery.External }
                ?.url
        if (url != null && url == externalUrl) {
            if (externalRead) listener?.onSubtitleLoaded()
            return
        }
        externalUrl = url
        externalRead = false
    }

    /** The separate subtitle file asked last is read. */
    fun subtitleLoaded() {
        externalRead = true
        listener?.onSubtitleLoaded()
    }

    override fun open(plan: PlaybackPlan, start: Duration, play: Boolean) {
        opened += "${plan.playSessionId} $start s=${plan.subtitleIndex}"
        shown = plan
        showExternal(plan, plan.subtitleIndex)
        position = start
        playing = play
        listener?.onState(EngineState.Loading)
    }

    fun ready() = listener?.onState(EngineState.Ready)

    override fun play() {
        playing = true
        listener?.onPlaying(true)
    }

    override fun pause() {
        playing = false
        listener?.onPlaying(false)
    }

    override fun seekTo(position: Duration) {
        this.position = position
    }

    override fun selectAudio(plan: PlaybackPlan, index: Int) = selects.also {
        if (it) selected += "audio $index"
    }

    override fun selectSubtitle(plan: PlaybackPlan, index: Int?) = selects.also {
        if (it) {
            selected += "subtitle $index"
            shown = plan
            showExternal(plan, index)
        }
    }

    override fun setSpeed(speed: Float) {
        actualSpeed = fixedSpeed ?: speed
    }

    override fun stop() {
        externalUrl = null
        stopped = true
        playing = false
    }

    override fun release() {
        released = true
    }

    fun ended() = listener?.onState(EngineState.Ended)
}

fun playerItem(id: String, kind: ItemKind = ItemKind.Episode) =
    PlayerItem(
        Item(
            id = id,
            kind = kind,
            name = "Name $id",
            year = 2014,
            runtime = 55.minutes,
            showId = if (kind == ItemKind.Episode) "show" else null,
            showName = if (kind == ItemKind.Episode) "Black Sails" else null,
            seasonNumber = 1,
            episodeNumber = 6,
            watch = WatchState(false, Duration.ZERO, null, null),
            primaryImage = null,
            thumbImage = null,
            backdropImage = null,
        ),
        chapters = emptyList(),
        trickplay = emptyList(),
        segments = emptyList(),
    )

fun audio(
    index: Int,
    language: String? = "eng",
    title: String? = null,
    codec: String = "eac3",
    layout: String = "5.1",
) =
    AudioTrack(
        index,
        language,
        title,
        codec,
        null,
        layout,
        isDefault = index == 1,
        serverLabel = null,
        channels = 6,
        bitrate = null,
        sampleRate = null,
    )

fun subtitle(
    index: Int,
    delivery: SubtitleDelivery,
    external: Boolean = false,
    language: String = "fre",
    codec: String = "subrip",
    fileUrl: String? = null,
    image: Boolean = false,
) =
    SubtitleTrack(
        index,
        language,
        null,
        codec,
        false,
        false,
        external,
        delivery,
        if (delivery == SubtitleDelivery.External) "sub$index" else null,
        "srt",
        null,
        image,
        fileUrl,
    )

fun plan(
    session: String,
    transcoded: Boolean = false,
    audioIndex: Int? = 1,
    subtitleIndex: Int? = null,
    itemId: String = "e6",
) =
    PlaybackPlan(
        itemId = itemId,
        mediaSourceId = itemId,
        playSessionId = session,
        url = "url",
        authorization = Secret("a"),
        isTranscoded = transcoded,
        container = "mkv",
        duration = 55.minutes,
        audioTracks =
            listOf(audio(1), audio(2, title = "Commentary", codec = "ac3", layout = "stereo")),
        subtitleTracks =
            listOf(
                subtitle(3, SubtitleDelivery.Embedded),
                subtitle(4, SubtitleDelivery.External, external = true, language = "eng"),
                subtitle(5, SubtitleDelivery.BurnedIn, codec = "ass"),
            ),
        audioIndex = audioIndex,
        subtitleIndex = subtitleIndex,
        source = SourceFacts("mkv", null, null, null),
    )

fun neighbour(id: String, position: Duration = Duration.ZERO, watched: Boolean = false) =
    Episode(
        id = id,
        name = "Name $id",
        seasonId = "s1",
        seasonNumber = 1,
        number = 7,
        runtime = 57.minutes,
        overview = null,
        watch = WatchState(watched, position, null, null),
        image = null,
        guestStars = emptyList(),
    )

/** The opener knows nothing: the loading board shows the spinner alone until the item answers. */
val OPENING = PlayerOpening(null, film = false, backdrop = null)

/** Signed in, the language settings unknown: the items start with the server's choice of tracks. */
fun playerAccounts() =
    FakeAccounts().apply {
        currentAccount.value = ACCOUNT
        languagesAnswer = Outcome.Failure(DataError.Unreachable)
    }

/** The Android engine for a test. [subtitleFile]: what a separate subtitle file answers. */
internal fun testEngine(
    silent: Boolean = false,
    subtitleFile: suspend (SubtitleTrack) -> Outcome<ByteArray> = {
        Outcome.Failure(DataError.NotFound)
    },
): ExoPlayerEngine {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val coroutines = testCoroutines()
    return ExoPlayerEngine(
        context,
        capabilitiesOf(context, coroutines),
        subtitleFile,
        coroutines,
        silent,
    )
}
