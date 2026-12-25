package dev.naison.crossfin.ui.player

import android.os.Looper
import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlaybackRepository
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.testCoroutines
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * Player view model: one retry per item after a player error, with a stream the server converts.
 */
@RunWith(RobolectricTestRunner::class)
class PlayerRetryTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
    private val playback = FakePlayback()
    private val engine = FakeEngine()
    private val accounts = playerAccounts()
    private val exits = mutableListOf<PlayerExit>()
    private val store = ViewModelStore()

    private fun player(repository: PlaybackRepository = playback) =
        newViewModel(store) {
            PlayerViewModel(
                repository,
                accounts,
                FakeSettings(),
                FakeImages,
                playerStops,
                engine,
                "e6",
                10.minutes,
                OPENING,
                {},
            ) {
                exits += it
            }
        }

    private fun run(time: Duration = Duration.ZERO) {
        shadowOf(Looper.getMainLooper()).idle()
        if (time > Duration.ZERO) shadowOf(Looper.getMainLooper()).idleFor(time.toJavaDuration())
    }

    /** Plays e6 with [plan]; e7 follows it. */
    private fun playing(
        plan: PlaybackPlan = plan("p1"),
        repository: PlaybackRepository = playback,
    ): PlayerViewModel {
        playback.neighboursAnswer = Outcome.Success(Neighbours(null, neighbour("e7")))
        val answer = playback.plan()
        val vm = player(repository)
        run()
        answer.complete(Outcome.Success(plan))
        playback.item("e6").complete(Outcome.Success(playerItem("e6")))
        run()
        engine.ready()
        run()
        return vm
    }

    private val prepares
        get() = playback.calls.filter { it.startsWith("prepare") }

    /**
     * The engine fails at 30 min with [convert]; the retry's plan [session] is answered and shows.
     */
    private fun failsAndRetries(
        session: String = "p2",
        itemId: String = "e6",
        convert: Conversion = Conversion.All,
    ) {
        engine.position = 30.minutes
        val answer = playback.plan()
        engine.listener?.onError(convert)
        run()
        answer.complete(Outcome.Success(plan(session, transcoded = true, itemId = itemId)))
        run()
        engine.ready()
        run()
    }

    @Test
    fun anErrorOnDirectPlayAsksOneConvertedPlanFromThePositionWithTheSameTracks() {
        val vm = playing(plan("p1", audioIndex = 2, subtitleIndex = 4))
        engine.position = 30.minutes
        playback.plan()
        engine.listener?.onError(Conversion.All)
        run()
        assertEquals(
            listOf("prepare e6 10m a=null s=null", "prepare e6 30m a=2 s=4 convert=All"),
            prepares,
        )
        assertEquals(
            "the failed session is closed first",
            listOf("start p1 10m", "stop p1 30m failed"),
            playback.reports,
        )
        assertTrue("the spinner shows meanwhile", vm.state.value.buffering)
        assertTrue(exits.isEmpty())
    }

    @Test
    fun theConvertedPlanPlaysFromThePositionAndTheServerHearsOfIt() {
        playing()
        failsAndRetries()
        assertEquals("p2 30m s=null", engine.opened.last())
        assertEquals(listOf("start p1 10m", "stop p1 30m failed", "start p2 30m"), playback.reports)
        assertTrue(exits.isEmpty())
    }

    /**
     * Server 12.4 names a remux Transcode (only its URL copies the streams): the plan the app gets
     * for one.
     */
    @Test
    fun anErrorOnARemuxIsRetriedTheSameWay() {
        playing(plan("p1", transcoded = true))
        failsAndRetries()
        assertEquals(
            listOf("prepare e6 10m a=null s=null", "prepare e6 30m a=1 s=null convert=All"),
            prepares,
        )
        assertEquals("p2 30m s=null", engine.opened.last())
        assertTrue(exits.isEmpty())
    }

    @Test
    fun aSoundErrorAsksTheSoundAloneConvertedAndASecondErrorLeaves() {
        playing()
        failsAndRetries(convert = Conversion.Sound)
        assertEquals("prepare e6 30m a=1 s=null convert=Sound", prepares.last())
        engine.position = 31.minutes
        engine.listener?.onError(Conversion.Sound)
        run()
        assertEquals(listOf(PlayerExit(PlayerToast.Stopped)), exits)
        assertEquals("stop p2 31m failed", playback.reports.last())
        assertEquals(2, prepares.size)
    }

    @Test
    fun aSecondErrorLeavesWithTheToastAndAFailedStop() {
        playing()
        failsAndRetries(convert = Conversion.Sound)
        engine.position = 31.minutes
        engine.listener?.onError(Conversion.All)
        run()
        assertEquals(
            "one retry per item, whatever its kind",
            listOf(PlayerExit(PlayerToast.Stopped)),
            exits,
        )
        assertEquals("stop p2 31m failed", playback.reports.last())
        assertEquals(2, prepares.size)
    }

    @Test
    fun aServerOutOfReachIsNotRetried() {
        playing()
        engine.position = 30.minutes
        engine.listener?.onError(null)
        run()
        assertEquals(listOf(PlayerExit(PlayerToast.Stopped)), exits)
        assertEquals("stop p1 30m failed", playback.reports.last())
        assertEquals(1, prepares.size)
    }

    @Test
    fun aRetryOnOneEpisodeLeavesTheNextEpisodeItsOwn() {
        val vm = playing()
        failsAndRetries()
        val next = playback.plan()
        vm.next()
        run()
        assertEquals("prepare e7 0s a=null s=null", prepares.last())
        assertEquals(
            "the next episode lists every sound format again",
            ALL_SOUND,
            playback.audioCodecs.last(),
        )
        next.complete(Outcome.Success(plan("p3", itemId = "e7")))
        playback.item("e7").complete(Outcome.Success(playerItem("e7")))
        run()
        engine.ready()
        run()
        failsAndRetries("p4", itemId = "e7")
        assertEquals("prepare e7 30m a=1 s=null convert=All", prepares.last())
        assertEquals("p4 30m s=null", engine.opened.last())
        assertTrue(exits.isEmpty())
    }

    @Test
    fun anErrorBeforeTheFirstFrameIsRetriedToo() {
        val answer = playback.plan()
        player()
        run()
        answer.complete(Outcome.Success(plan("p1")))
        playback.item("e6").complete(Outcome.Success(playerItem("e6")))
        run()
        val retry = playback.plan()
        engine.listener?.onError(Conversion.All)
        run()
        assertEquals("prepare e6 10m a=1 s=null convert=All", prepares.last())
        assertTrue("the server never heard of p1", playback.reports.isEmpty())
        retry.complete(Outcome.Success(plan("p2", transcoded = true)))
        run()
        engine.listener?.onError(Conversion.All)
        run()
        assertEquals(listOf(PlayerExit(PlayerToast.CantPlayEpisode)), exits)
    }

    @Test
    fun aRetryTheServerRefusesLeavesWithTheToast() {
        playing()
        engine.position = 30.minutes
        playback.plan().complete(Outcome.Failure(DataError.Unexpected))
        engine.listener?.onError(Conversion.All)
        run()
        assertEquals(listOf(PlayerExit(PlayerToast.Stopped)), exits)
        assertEquals(listOf("start p1 10m", "stop p1 30m failed"), playback.reports)
    }

    @Test
    fun theRetryKeepsTheQualityAndStaysPaused() {
        val vm = playing()
        engine.position = 20.minutes
        val lower = playback.plan()
        vm.chooseQuality(4_000_000)
        run()
        lower.complete(Outcome.Success(plan("p2", transcoded = true)))
        run()
        engine.ready()
        run()
        engine.pause()
        run()
        failsAndRetries("p3")
        assertEquals(4_000_000, playback.bitrates.last())
        assertFalse("opened paused", engine.playing)
        assertEquals(4_000_000, vm.state.value.quality)
    }

    @Test
    fun theRetryLeavesOutTheSoundFormatOfTheTrackThatFailed() {
        playing()
        failsAndRetries(convert = Conversion.Sound)
        assertEquals(listOf(ALL_SOUND, setOf("aac", "ac3")), playback.audioCodecs)
    }

    @Test
    fun aFullConversionLeavesItOutTooForTheTrackThatWasPlaying() {
        playing(plan("p1", audioIndex = 2))
        failsAndRetries()
        assertEquals(setOf("aac", "eac3"), playback.audioCodecs.last())
    }

    @Test
    fun aQualityChangeAfterTheRetryStaysConverted() {
        val vm = playing()
        failsAndRetries()
        playback.plan()
        vm.chooseQuality(4_000_000)
        run()
        assertEquals("prepare e6 30m a=1 s=null convert=All", prepares.last())
        assertEquals(setOf("aac", "ac3"), playback.audioCodecs.last())
    }

    @Test
    fun anErrorWhileAQualityChangeWaitsCancelsItAndKeepsTheOldQuality() {
        val vm = playing()
        engine.position = 30.minutes
        val change = playback.plan()
        vm.chooseQuality(4_000_000)
        run()
        val retry = playback.plan()
        engine.listener?.onError(Conversion.All)
        run()
        change.complete(Outcome.Success(plan("cancelled", transcoded = true)))
        retry.complete(Outcome.Success(plan("p2", transcoded = true)))
        run()
        assertEquals(
            "one stop only: the change's",
            listOf("start p1 10m", "stop p1 30m"),
            playback.reports,
        )
        assertEquals("prepare e6 30m a=1 s=null convert=All", prepares.last())
        assertEquals(120_000_000, playback.bitrates.last())
        assertNull(vm.state.value.quality)
        assertTrue(engine.opened.none { it.startsWith("cancelled") })
        assertEquals("p2 30m s=null", engine.opened.last())
    }

    @Test
    fun backDuringTheRetryStillSendsTheFailedStopOnce() {
        val stopSent = CompletableDeferred<Unit>()
        val slowStop =
            object : PlaybackRepository by playback {
                override suspend fun reportStop(
                    plan: PlaybackPlan,
                    position: Duration,
                    failed: Boolean,
                ): Outcome<Unit> {
                    stopSent.await()
                    return playback.reportStop(plan, position, failed)
                }
            }
        val vm = playing(repository = slowStop)
        engine.position = 30.minutes
        playback.plan()
        engine.listener?.onError(Conversion.All)
        run()
        vm.back()
        run()
        assertEquals(listOf(PlayerExit()), exits)
        stopSent.complete(Unit)
        run()
        assertEquals(listOf("start p1 10m", "stop p1 30m failed"), playback.reports)
        assertEquals("no prepare after Back", 1, prepares.size)
    }

    private companion object {
        val ALL_SOUND = setOf("aac", "ac3", "eac3")
    }
}
