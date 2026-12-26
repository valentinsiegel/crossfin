package dev.naison.crossfin.ui.player

import android.os.Looper
import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.AudioTrack
import dev.naison.crossfin.core.Conversion
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PlayMethod
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.PlayerItem
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.SegmentAction
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SourceFacts
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.TrackChoice
import dev.naison.crossfin.core.TranscodeReason
import dev.naison.crossfin.core.TranscodeReport
import dev.naison.crossfin.core.Trickplay
import dev.naison.crossfin.core.VideoFacts
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.testCoroutines
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * Player view model: scrubbing, chapters, segments, "Up next", still watching, options, delay,
 * track choices.
 */
private val ENGLISH =
    Units(
        ".",
        "%1\$s GB",
        "%1\$s Mbps",
        "%1\$s kbps",
        "%1\$s Kbps",
        "%1\$s fps",
        "%1\$s Bit",
        "%1\$s%",
    )
private val FRENCH =
    Units(
        ",",
        "%1\$s\u00A0Go",
        "%1\$s\u00A0Mbit/s",
        "%1\$s\u00A0kbit/s",
        "%1\$s\u00A0kbit/s",
        "%1\$s\u00A0i/s",
        "%1\$s\u00A0bits",
        "%1\$s\u00A0%",
    )

/** "Skip button" time at its default. */
private val SKIP_TIME = PlaybackSettings.SKIP_BUTTON_TIME

/** The file of PlStats. */
private val BoardsStats =
    plan("p1")
        .copy(
            source =
                SourceFacts(
                    "mkv",
                    2_970_000_000,
                    7_700_000,
                    VideoFacts(
                        "hevc",
                        "Main",
                        120.0,
                        7_100_000,
                        23.976f,
                        8,
                        "yuv420p",
                        null,
                        "bt709",
                        "bt709",
                        "bt709",
                    ),
                ),
            audioTracks =
                listOf(
                    AudioTrack(1, "eng", null, "eac3", null, "5.1", true, null, 6, 640_000, 48_000),
                ),
        )

@RunWith(RobolectricTestRunner::class)
class PlayerPart2Test {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
    private val playback = FakePlayback()
    private val engine = FakeEngine()
    private val accounts = playerAccounts()
    private val exits = mutableListOf<PlayerExit>()
    private val store = ViewModelStore()
    private val settings = FakeSettings()

    private fun player() =
        newViewModel(store) {
            PlayerViewModel(
                playback,
                accounts,
                settings,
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

    /** Plays e6 (plan p1, direct play) with what [item] gives. */
    private fun playing(
        item: PlayerItem = playerItem("e6"),
        plan: PlaybackPlan = plan("p1"),
        playbackSettings: PlaybackSettings = PlaybackSettings(),
    ): PlayerViewModel {
        settings.playback.value = playbackSettings
        val answer = playback.plan()
        val vm = player()
        run()
        answer.complete(Outcome.Success(plan))
        playback.item("e6").complete(Outcome.Success(item))
        run()
        engine.ready()
        run()
        return vm
    }

    private fun trickplay(interval: Duration = 4.seconds, count: Int = 1000) =
        Trickplay(
            width = 320,
            height = 180,
            columns = 10,
            rows = 10,
            count = count,
            interval = interval,
            sheetUrls = listOf("sheet0"),
            authorization = Secret("a"),
        )

    // Scrubbing (HandScrub)

    @Test
    fun scrubbingStepsByTheServersIntervalFromTheNearestPictureAndJumpsOneSecondAfterTheLastPress() {
        val vm = playing(playerItem("e6").copy(trickplay = listOf(trickplay())))
        engine.position = 21.seconds
        vm.showControls()
        engine.pause()
        vm.scrub(forward = true, repeat = false)
        assertEquals(
            "nearest to 21 s is picture 5 (20 s), then one picture",
            Scrub(6, 1),
            vm.state.value.scrub,
        )
        vm.scrubReleased()
        run(900.milliseconds)
        vm.onKey()
        vm.scrub(forward = true, repeat = false)
        vm.scrubReleased()
        run(900.milliseconds)
        assertEquals(21.seconds, engine.position)
        assertTrue("the OSD stays while the jump waits", vm.state.value.controls)
        run(100.milliseconds)
        assertEquals(28.seconds, engine.position)
        assertFalse("the OSD closes", vm.state.value.controls)
        assertNull(vm.state.value.scrub)
        assertTrue("playback resumes", engine.playing)
    }

    @Test
    fun aFingerOnTheBarShowsThePictureNearestToItAndPlaybackJumpsWhenItLeaves() {
        val vm = playing(playerItem("e6").copy(trickplay = listOf(trickplay())))
        engine.position = 21.seconds
        vm.scrubTo(50.seconds)
        assertNull("nothing while the controls are hidden", vm.state.value.scrub)
        vm.showControls()
        engine.pause()
        vm.scrubTo(50.seconds)
        assertEquals("nearest to 50 s is picture 13 (52 s)", Scrub(13, 1), vm.state.value.scrub)
        run(PlayerViewModel.CONTROLS_TIME + 1.seconds)
        assertTrue("the controls stay while the finger is down", vm.state.value.controls)
        assertEquals(21.seconds, engine.position)
        vm.scrubTo(10.hours)
        assertEquals("the last picture", 999, vm.state.value.scrub?.index)
        vm.scrubTo(61.seconds)
        vm.scrubDropped()
        assertEquals(60.seconds, engine.position)
        assertFalse("the controls close", vm.state.value.controls)
        assertNull(vm.state.value.scrub)
        assertTrue("playback resumes", engine.playing)
    }

    @Test
    fun aHeldKeyStepsBy30SecondsAfter2SecondsAnd60After5() {
        val vm =
            playing(
                playerItem("e6")
                    .copy(trickplay = listOf(trickplay(interval = 4.seconds, count = 10_000))),
            )
        vm.showControls()
        engine.position = 400.seconds
        vm.scrub(forward = true, repeat = false)
        assertEquals(101, vm.state.value.scrub?.index)
        // The remote repeats a held key every 50 ms or so.
        fun hold(time: Duration) =
            repeat((time / 100.milliseconds).toInt()) {
                run(100.milliseconds)
                vm.onKey()
                vm.scrub(forward = true, repeat = true)
            }
        hold(1.9.seconds)
        assertEquals(1, vm.state.value.scrub?.step)
        hold(200.milliseconds)
        assertEquals("30 s is 8 pictures of 4 s, shown one per step", 8, vm.state.value.scrub?.step)
        hold(3.2.seconds)
        assertEquals(15, vm.state.value.scrub?.step)
        val index = vm.state.value.scrub!!.index
        vm.scrubReleased()
        vm.scrub(forward = true, repeat = false)
        assertEquals(Scrub(index + 1, 1), vm.state.value.scrub)
    }

    @Test
    fun nothingBeforeTheFirstPictureNorAfterTheLast() {
        val vm =
            playing(
                playerItem("e6")
                    .copy(trickplay = listOf(trickplay(interval = 6.minutes, count = 10))),
            )
        vm.showControls()
        engine.position = 2.seconds
        vm.scrub(forward = false, repeat = false)
        vm.scrub(forward = false, repeat = false)
        assertEquals(0, vm.state.value.scrub?.index)
        repeat(20) { vm.scrub(forward = true, repeat = false) }
        assertEquals(9, vm.state.value.scrub?.index)
    }

    @Test
    fun withoutPicturesTheStepIs10SecondsAndTheLastStopsBeforeTheEnd() {
        val vm = playing()
        vm.showControls()
        engine.position = 54.minutes + 55.seconds
        vm.scrub(forward = true, repeat = false)
        vm.scrub(forward = true, repeat = false)
        run(PlayerViewModel.SCRUB_COMMIT)
        assertEquals(
            "plan of 55 min: 54:50 is the last step",
            54.minutes + 50.seconds,
            engine.position,
        )
    }

    @Test
    fun picturesThatStopLongBeforeTheEndAreAsNone() {
        // A 55 min episode with 2 pictures of 10 s: the server's generation was left unfinished.
        val vm =
            playing(
                playerItem("e6")
                    .copy(trickplay = listOf(trickplay(interval = 10.seconds, count = 2))),
            )
        assertNull(vm.state.value.trickplay)
        vm.showControls()
        engine.position = 5.minutes
        vm.scrub(forward = true, repeat = false)
        run(PlayerViewModel.SCRUB_COMMIT)
        assertEquals(5.minutes + 10.seconds, engine.position)
    }

    @Test
    fun theTrickplayWidthNearestTheDrawnPictureIsUsed() {
        val vm =
            playing(
                playerItem("e6")
                    .copy(
                        trickplay =
                            listOf(
                                trickplay().copy(width = 320),
                                trickplay().copy(width = 480),
                                trickplay().copy(width = 1280),
                            ),
                    ),
            )
        assertEquals(480, vm.state.value.trickplay?.width)
    }

    @Test
    fun aChapterJumpsThereAndClosesTheControls() {
        val vm = playing()
        vm.showControls()
        engine.pause()
        vm.chooseChapter(5.minutes)
        run()
        assertEquals(5.minutes, engine.position)
        assertFalse(vm.state.value.controls)
        assertTrue(engine.playing)
    }

    // Segments (HandPlayer, HandNew, HandSettings)

    private fun segments(vararg segments: MediaSegment) =
        playerItem("e6").copy(segments = segments.toList())

    @Test
    fun theFillOfTheSkipButtonAndOfTheCardLeavesTheScreenStateAsItIs() {
        withNext()
        val vm = playing(segments(MediaSegment(SegmentKind.Intro, 11.minutes, 12.minutes), credits))
        engine.position = 11.minutes
        run(500.milliseconds)
        val withButton = vm.state.value
        assertNotNull(withButton.skip)
        run(SKIP_TIME / 2)
        assertSame(withButton, vm.state.value)
        assertEquals(0.5f, vm.skipFill.value, 0.05f)
        engine.position = 50.minutes
        run(500.milliseconds)
        val withCard = vm.state.value
        assertNotNull(withCard.upNext)
        run(SKIP_TIME / 2)
        assertSame(withCard, vm.state.value)
        assertEquals(0.5f, vm.upNextFill.value, 0.05f)
    }

    @Test
    fun eachKindShowsItsSkipButtonForItsTimeAndOkSkips() {
        for (kind in
            listOf(
                SegmentKind.Intro,
                SegmentKind.Recap,
                SegmentKind.Preview,
                SegmentKind.Ad,
                SegmentKind.Credits,
            )) {
            exits.clear()
            store.clear()
            playback.items.clear()
            val vm = playing(segments(MediaSegment(kind, 11.minutes, 12.minutes)), plan("p-$kind"))
            engine.position = 11.minutes
            run(500.milliseconds)
            assertEquals(kind, vm.state.value.skip?.kind)
            run(SKIP_TIME / 2)
            assertEquals(0.5f, vm.skipFill.value, 0.05f)
            vm.skip()
            run()
            assertEquals(12.minutes, engine.position)
            assertNull(vm.state.value.skip)
        }
    }

    @Test
    fun theSkipButtonGoesAfter10SecondsOrBack() {
        val vm = playing(segments(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)))
        engine.position = 11.minutes
        run(500.milliseconds)
        run(9.seconds)
        assertNotNull("still there after 9 s", vm.state.value.skip)
        run(1.seconds)
        assertNull(vm.state.value.skip)
        store.clear()
        playback.items.clear()
        val again =
            playing(segments(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)), plan("p2"))
        engine.position = 11.minutes
        run(500.milliseconds)
        again.back()
        assertNull(again.state.value.skip)
        assertTrue("Back closes the button, the video goes on", exits.isEmpty())
    }

    @Test
    fun backIsIgnoredForOneSecondWhenTheControlsHideOverASkipButton() {
        val vm = playing(segments(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)))
        vm.showControls()
        engine.position = 11.minutes
        run(500.milliseconds)
        assertNotNull("shows over the controls", vm.state.value.skip)
        run(PlayerViewModel.CONTROLS_TIME - 500.milliseconds)
        assertFalse(vm.state.value.controls)
        run(300.milliseconds)
        vm.back()
        run()
        assertNotNull("0.3 s after the hide: ignored", vm.state.value.skip)
        run(800.milliseconds)
        vm.back()
        run()
        assertNull("after the second: Back closes the button", vm.state.value.skip)
        assertTrue(exits.isEmpty())
    }

    /** Over the controls the Skip button is on screen (owner's rule): once gone, it is used up. */
    @Test
    fun aSkipButtonShownOverTheControlsIsUsedUp() {
        val vm = playing(segments(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)))
        vm.showControls()
        engine.position = 11.minutes
        run(500.milliseconds)
        assertNotNull(vm.state.value.skip)
        engine.position = 14.minutes // scrubbed past the intro, the controls still on screen
        run(500.milliseconds)
        assertNull(vm.state.value.skip)
        assertTrue(vm.state.value.controls)
        engine.position = 11.minutes + 30.seconds
        run(500.milliseconds)
        assertNull("shown once: used up", vm.state.value.skip)
    }

    /** Over an open menu the Skip button is on screen (owner's rule): once gone, it is used up. */
    @Test
    fun aSkipButtonShownOverAMenuIsUsedUp() {
        val vm = playing(segments(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)))
        vm.showControls()
        vm.openMenu(PlayerMenu.Audio)
        engine.position = 11.minutes
        run(500.milliseconds)
        assertNotNull(vm.state.value.skip)
        run(SKIP_TIME)
        assertNull(vm.state.value.skip)
        assertEquals("the menu stays", PlayerMenu.Audio, vm.state.value.menu)
        engine.position = 14.minutes
        run(500.milliseconds)
        engine.position = 11.minutes + 30.seconds
        run(500.milliseconds)
        assertNull("shown once: used up", vm.state.value.skip)
    }

    @Test
    fun skipByItselfAndDoNothing() {
        val vm =
            playing(
                segments(
                    MediaSegment(SegmentKind.Intro, 11.minutes, 12.minutes),
                    MediaSegment(SegmentKind.Recap, 20.minutes, 21.minutes),
                ),
                playbackSettings =
                    PlaybackSettings().let {
                        it.copy(
                            segments =
                                it.segments +
                                    mapOf(
                                        SegmentKind.Intro to SegmentAction.SkipByItself,
                                        SegmentKind.Recap to SegmentAction.DoNothing,
                                    ),
                        )
                    },
            )
        engine.position = 11.minutes
        run(500.milliseconds)
        assertEquals(12.minutes, engine.position)
        engine.position = 20.minutes
        run(500.milliseconds)
        assertNull(vm.state.value.skip)
        assertEquals(20.minutes, engine.position)
    }

    @Test
    fun noSegmentNothingShows() {
        val vm = playing()
        engine.position = 54.minutes
        run(2.seconds)
        assertNull(vm.state.value.skip)
        assertNull(vm.state.value.upNext)
    }

    // "Up next" (HandPlayer)

    private val credits = MediaSegment(SegmentKind.Credits, 50.minutes, 55.minutes)

    private fun withNext() {
        playback.neighboursAnswer = Outcome.Success(Neighbours(null, neighbour("e7")))
    }

    @Test
    fun theCreditsShowTheSmallCardWhoseCountdownPlaysTheNext() {
        withNext()
        val vm = playing(segments(credits))
        engine.position = 50.minutes
        run(500.milliseconds)
        val card = vm.state.value.upNext
        assertNotNull(card)
        assertFalse(card!!.full)
        assertNull("no Skip credits beside the card", vm.state.value.skip)
        run(5.seconds)
        assertEquals(0.5f, vm.upNextFill.value, 0.05f)
        run(5.seconds)
        assertEquals(
            "prepare e7 0s a=null s=null",
            playback.calls.last { it.startsWith("prepare") },
        )
        assertEquals("stop p1 50m", playback.reports.last())
    }

    @Test
    fun leavingTheCreditsHidesTheCardAndStopsItsCountdownComingBackShowsItAgain() {
        withNext()
        val vm = playing(segments(credits))
        engine.position = 50.minutes
        run(500.milliseconds)
        assertNotNull(vm.state.value.upNext)
        engine.position = 40.minutes
        run(500.milliseconds)
        assertNull(vm.state.value.upNext)
        run(15.seconds)
        assertTrue("the next episode did not start", playback.calls.none { it == "item e7" })
        engine.position = 51.minutes
        run(500.milliseconds)
        assertNotNull(vm.state.value.upNext)
    }

    @Test
    fun playNowStartsTheNextAtOnce() {
        withNext()
        val vm = playing(segments(credits))
        engine.position = 50.minutes
        run(500.milliseconds)
        vm.playNow()
        run()
        assertEquals("item e7", playback.calls.last { it.startsWith("item") })
    }

    @Test
    fun dismissThenTheEndClosesToTheShowOnTheNextEpisode() {
        withNext()
        val vm = playing(segments(credits))
        engine.position = 50.minutes
        run(500.milliseconds)
        vm.dismissUpNext()
        assertNull(vm.state.value.upNext)
        run(20.seconds)
        assertTrue(exits.isEmpty())
        engine.position = 55.minutes
        engine.ended()
        run()
        assertEquals(
            listOf(PlayerExit(show = Screen.Show("show", "e7", "s1"), following = true)),
            exits,
        )
    }

    @Test
    fun withoutAnEndSegmentTheFullCardShowsAfterTheEnd() {
        withNext()
        val vm = playing()
        vm.showControls()
        engine.ended()
        run()
        assertEquals(true, vm.state.value.upNext?.full)
        assertFalse(vm.state.value.controls)
        run(10.seconds)
        assertEquals("item e7", playback.calls.last { it.startsWith("item") })
    }

    @Test
    fun dismissOrBackOnTheFullCardClosesToTheShowOnTheNextEpisode() {
        withNext()
        val vm = playing()
        engine.ended()
        run()
        vm.back()
        run()
        assertEquals(
            listOf(PlayerExit(show = Screen.Show("show", "e7", "s1"), following = true)),
            exits,
        )
    }

    @Test
    fun backIsIgnoredForOneSecondWhenTheFullCardHidesTheControls() {
        withNext()
        val vm = playing()
        vm.showControls()
        engine.ended()
        run()
        assertEquals(true, vm.state.value.upNext?.full)
        assertFalse(vm.state.value.controls)
        run(300.milliseconds)
        vm.back()
        run()
        assertNotNull("0.3 s after the hide: ignored", vm.state.value.upNext)
        assertTrue(exits.isEmpty())
        run(800.milliseconds)
        vm.back()
        run()
        assertEquals(
            listOf(PlayerExit(show = Screen.Show("show", "e7", "s1"), following = true)),
            exits,
        )
    }

    @Test
    fun withTheSettingOffTheCardHasNoCountdownAndTheEndClosesToTheShow() {
        withNext()
        val vm =
            playing(
                segments(credits),
                playbackSettings = PlaybackSettings(playNextByItself = false),
            )
        engine.position = 50.minutes
        run(500.milliseconds)
        assertEquals(false, vm.state.value.upNext?.auto)
        assertNotNull(vm.state.value.upNext)
        run(10.seconds)
        assertNull("the card goes after its time", vm.state.value.upNext)
        engine.ended()
        run()
        assertEquals(
            listOf(PlayerExit(show = Screen.Show("show", "e7", "s1"), following = true)),
            exits,
        )
    }

    @Test
    fun aFilmOrTheLastEpisodeClosesAtTheEnd() {
        playing(playerItem("e6", ItemKind.Film))
        engine.ended()
        run()
        assertEquals(listOf(PlayerExit()), exits)
    }

    @Test
    fun unknownNeighboursCloseAtTheEndAsWithNone() {
        playback.neighboursAnswer = Outcome.Failure(DataError.Unreachable)
        playing(segments(credits))
        engine.position = 50.minutes
        run(500.milliseconds)
        engine.ended()
        run()
        assertEquals(listOf(PlayerExit()), exits)
    }

    // "Are you still watching?" (HandNew, SetStill)

    /** Ends the episode playing; the full card's countdown starts [next] with plan [session]. */
    private fun endAndPlay(next: String, session: String) {
        val answer = playback.plan()
        engine.ended()
        run()
        run(10.seconds)
        answer.complete(Outcome.Success(plan(session, itemId = next)))
        playback.item(next).complete(Outcome.Success(playerItem(next)))
        run()
        engine.ready()
        run()
    }

    @Test
    fun afterThreeEpisodesWithNoKeyItAsksThenCloses() {
        withNext()
        val vm = playing()
        endAndPlay("e7", "p2")
        endAndPlay("e7b", "p3")
        engine.ended()
        run()
        assertNotNull(vm.state.value.stillWatching)
        assertNull(vm.state.value.upNext)
        assertFalse("playback pauses", engine.playing)
        run(15.seconds)
        assertEquals(45.seconds, vm.state.value.stillWatching?.left)
        run(45.seconds)
        assertEquals(1, exits.size)
    }

    @Test
    fun aKeyStartsTheCountAgain() {
        withNext()
        val vm = playing()
        endAndPlay("e7", "p2")
        vm.onKey()
        endAndPlay("e7b", "p3")
        engine.ended()
        run()
        assertNull(vm.state.value.stillWatching)
        assertNotNull(vm.state.value.upNext)
    }

    @Test
    fun keepWatchingPlaysTheNext() {
        withNext()
        val vm = playing()
        endAndPlay("e7", "p2")
        endAndPlay("e7b", "p3")
        engine.ended()
        run()
        vm.keepWatching()
        run()
        assertNull(vm.state.value.stillWatching)
        assertEquals(
            "prepare e7 0s a=null s=null",
            playback.calls.last { it.startsWith("prepare") },
        )
    }

    // Playback options (PlMore2, PlSpeed, PlQuality, PlStats)

    @Test
    fun speedIsSetOnTheEngine() {
        val vm = playing()
        vm.showControls()
        vm.chooseSpeed(1.5f)
        assertEquals(1.5f, engine.speed)
        assertEquals(1.5f, vm.state.value.speed)
        assertFalse(vm.state.value.controls)
    }

    @Test
    fun statisticsShowTheSpeedTheEnginePlays() {
        engine.fixedSpeed = 1f
        val vm = playing()
        vm.switchStats()
        vm.chooseSpeed(2f)
        assertEquals("passthrough sound keeps 1×", 1f, vm.state.value.stats?.speed)
        vm.switchStats()
        assertNull(vm.state.value.stats)
    }

    private fun lines(vm: PlayerViewModel) =
        statsLines(requireNotNull(vm.state.value.stats), ENGLISH)

    @Test
    fun directPlayStatisticsDoNotAskTheServer() {
        val vm = playing()
        vm.switchStats()
        run(30.seconds)
        assertTrue(playback.reportReads.isEmpty())
        assertEquals(ShownMethod.DirectPlay, lines(vm).method)
    }

    @Test
    fun theServerIsAskedOnlyWhileTheStatisticsShowAndPlaybackGoesOn() {
        val vm =
            playing(plan = plan("p1", transcoded = true).copy(method = PlayMethod.DirectStream))
        run(30.seconds)
        assertTrue("not without the panel", playback.reportReads.isEmpty())
        vm.switchStats()
        run()
        assertEquals("at once", listOf("p1"), playback.reportReads)
        run(PlayerViewModel.REPORT_READ)
        assertEquals(listOf("p1", "p1"), playback.reportReads)
        vm.switchStats()
        run(30.seconds)
        assertEquals("the panel is off", 2, playback.reportReads.size)
        vm.switchStats()
        run()
        assertEquals(3, playback.reportReads.size)
        engine.listener?.onError(null)
        run(30.seconds)
        assertEquals("playback ended", 3, playback.reportReads.size)
    }

    @Test
    fun afterAPlayerErrorTheStatisticsReadTheRetriedSession() {
        val vm = playing(plan = plan("p1", transcoded = true))
        vm.switchStats()
        run()
        assertEquals(listOf("p1"), playback.reportReads)
        val retry = playback.plan()
        engine.listener?.onError(dev.naison.crossfin.core.Conversion.All)
        run()
        retry.complete(Outcome.Success(plan("p2", transcoded = true)))
        run()
        engine.ready()
        run()
        assertEquals("p2", playback.reportReads.last())
        assertEquals("p2", vm.state.value.stats?.plan?.playSessionId)
    }

    @Test
    fun thePlanShowsUntilTheServerReportsThenTheReportReplacesIt() {
        val vm =
            playing(
                plan =
                    plan("p1", transcoded = true)
                        .copy(reasons = listOf(TranscodeReason.AudioCodecNotSupported)),
            )
        vm.switchStats()
        run()
        assertEquals(ShownMethod.Transcode, lines(vm).method)
        assertNull(lines(vm).targetCodecs)
        assertEquals(listOf(TranscodeReason.AudioCodecNotSupported), lines(vm).reasons)
        val reasons =
            listOf(
                TranscodeReason.ContainerNotSupported,
                TranscodeReason.VideoRangeTypeNotSupported,
            )
        playback.transcodeAnswer =
            Outcome.Success(
                TranscodeReport("h264", "aac", videoDirect = false, audioDirect = false, reasons),
            )
        run(PlayerViewModel.REPORT_READ)
        assertEquals(ShownMethod.Transcode, lines(vm).method)
        assertEquals("H264, AAC", lines(vm).targetCodecs)
        assertEquals(reasons, lines(vm).reasons)
    }

    @Test
    fun theMethodShownIsWhatTheServerReportsAsJellyfinWebNamesIt() {
        val vm =
            playing(plan = plan("p1", transcoded = true).copy(method = PlayMethod.DirectStream))
        vm.switchStats()
        run()
        assertEquals("the plan's remux, before the report", ShownMethod.Remux, lines(vm).method)
        fun reported(
            videoDirect: Boolean,
            audioDirect: Boolean,
            video: String? = "hevc",
        ): StatsLines {
            playback.transcodeAnswer =
                Outcome.Success(
                    TranscodeReport(
                        video,
                        "aac",
                        videoDirect,
                        audioDirect,
                        listOf(TranscodeReason.AudioCodecNotSupported),
                    ),
                )
            run(PlayerViewModel.REPORT_READ)
            return lines(vm)
        }
        assertEquals(ShownMethod.Remux, reported(videoDirect = true, audioDirect = true).method)
        assertEquals("HEVC (direct), AAC (direct)", lines(vm).targetCodecs)
        assertEquals(
            ShownMethod.DirectStream,
            reported(videoDirect = true, audioDirect = false).method,
        )
        assertEquals("HEVC (direct), AAC", lines(vm).targetCodecs)
        assertEquals(
            ShownMethod.Transcode,
            reported(videoDirect = false, audioDirect = true).method,
        )
        assertEquals(
            ShownMethod.Transcode,
            reported(videoDirect = false, audioDirect = false).method,
        )
        assertEquals(
            "no video stream",
            ShownMethod.Remux,
            reported(videoDirect = false, audioDirect = true, video = null).method,
        )
        assertEquals(
            "an empty codec is left out",
            ShownMethod.DirectStream,
            reported(videoDirect = true, audioDirect = false, video = "").method,
        )
        assertEquals("AAC", lines(vm).targetCodecs)
    }

    @Test
    fun aTranscodePlanShowsTranscodingUntilTheReport() {
        val vm = playing(plan = plan("p1", transcoded = true))
        vm.switchStats()
        run()
        assertEquals(ShownMethod.Transcode, lines(vm).method)
    }

    @Test
    fun aNewPlanWithThePanelOpenDropsTheOldReportAndReadsTheNewSessionOnceStarted() {
        playback.transcodeAnswer =
            Outcome.Success(
                TranscodeReport(
                    "hevc",
                    "aac",
                    videoDirect = true,
                    audioDirect = false,
                    listOf(TranscodeReason.AudioCodecNotSupported),
                ),
            )
        val vm = playing(plan = plan("p1", transcoded = true))
        vm.switchStats()
        run()
        assertNotNull(vm.state.value.stats?.report)
        val next = playback.plan()
        vm.chooseQuality(4_000_000)
        run()
        next.complete(Outcome.Success(plan("p2", transcoded = true)))
        run()
        val reads = playback.reportReads.size
        run(PlayerViewModel.REPORT_READ * 2)
        assertNull("the old report is dropped", vm.state.value.stats?.report)
        assertEquals(
            "no read of either session before the new one starts",
            reads,
            playback.reportReads.size,
        )
        engine.ready()
        run()
        assertEquals("p2", playback.reportReads.last())
        assertNotNull(vm.state.value.stats?.report)
        run(PlayerViewModel.REPORT_READ)
        assertEquals(listOf("p2", "p2"), playback.reportReads.drop(reads))
    }

    @Test
    fun thePanelOpenedBeforeTheStartReportReadsOnceTheServerAcceptedIt() {
        val answer = playback.plan()
        val vm = player()
        run()
        answer.complete(Outcome.Success(plan("p1", transcoded = true)))
        playback.item("e6").complete(Outcome.Success(playerItem("e6")))
        run()
        vm.switchStats()
        run(PlayerViewModel.REPORT_READ)
        assertTrue("not before the start report", playback.reportReads.isEmpty())
        engine.ready()
        run()
        assertEquals(listOf("p1"), playback.reportReads)
    }

    @Test
    fun aRefusedStartReportReadsNothing() {
        playback.reportAnswer = Outcome.Failure(DataError.Unexpected)
        val vm = playing(plan = plan("p1", transcoded = true))
        vm.switchStats()
        run(PlayerViewModel.REPORT_READ)
        assertTrue(playback.reportReads.isEmpty())
    }

    @Test
    fun aFailedOrEmptyReportLeavesThePanelAsItWas() {
        val report =
            TranscodeReport(
                "hevc",
                "aac",
                videoDirect = true,
                audioDirect = false,
                listOf(TranscodeReason.AudioCodecNotSupported),
            )
        playback.transcodeAnswer = Outcome.Success(report)
        val vm = playing(plan = plan("p1", transcoded = true))
        vm.switchStats()
        run()
        val shown = vm.state.value.stats
        assertEquals(report, shown?.report)
        playback.transcodeAnswer = Outcome.Failure(DataError.Unexpected)
        run(PlayerViewModel.REPORT_READ)
        assertEquals(shown, vm.state.value.stats)
        playback.transcodeAnswer = Outcome.Success(null)
        run(PlayerViewModel.REPORT_READ)
        assertEquals(shown, vm.state.value.stats)
        assertTrue(exits.isEmpty())
    }

    @Test
    fun aTranscodeShowsChannelsBitrateProgressAndSpeedAsJellyfinWeb() {
        val plan = BoardsStats.copy(isTranscoded = true, method = PlayMethod.Transcode)
        val report =
            TranscodeReport(
                "h264",
                "aac",
                videoDirect = false,
                audioDirect = false,
                listOf(
                    TranscodeReason.VideoCodecNotSupported,
                    TranscodeReason.AudioCodecNotSupported,
                ),
                bitrate = 4_000_000,
                audioChannels = 2,
                progress = 38.24,
                frameRate = 61f,
            )
        val english = statsLines(PlaybackStats(plan, 1f, report), ENGLISH)
        assertEquals(ShownMethod.Transcode, english.method)
        assertEquals("H264, AAC, 2 Ch, 4.0 Mbps", english.targetCodecs)
        assertEquals(
            "speed: the server's 61 fps over the file's 23.976",
            "38.2% / 61 fps (2.54x)",
            english.progress,
        )
        assertEquals(
            listOf(TranscodeReason.VideoCodecNotSupported, TranscodeReason.AudioCodecNotSupported),
            english.reasons,
        )
        val french = statsLines(PlaybackStats(plan, 1f, report), FRENCH)
        assertEquals("H264, AAC, 2 Ch, 4,0\u00A0Mbit/s", french.targetCodecs)
        assertEquals("38,2\u00A0% / 61\u00A0i/s (2,54x)", french.progress)
        assertEquals(
            "below 1 Mbps",
            "H264, AAC, 2 Ch, 720 Kbps",
            statsLines(PlaybackStats(plan, 1f, report.copy(bitrate = 720_000)), ENGLISH)
                .targetCodecs,
        )
        val early =
            statsLines(
                PlaybackStats(
                    plan,
                    1f,
                    report.copy(
                        progress = 0.0,
                        frameRate = null,
                        audioChannels = null,
                        bitrate = null,
                    ),
                ),
                ENGLISH,
            )
        assertEquals("H264, AAC", early.targetCodecs)
        assertNull(early.progress)
        val unknownRate =
            plan.copy(source = plan.source.copy(video = plan.source.video?.copy(frameRate = null)))
        assertEquals(
            "38.2% / 61 fps",
            statsLines(PlaybackStats(unknownRate, 1f, report), ENGLISH).progress,
        )
    }

    @Test
    fun aRemuxOrADirectStreamShowsNeitherChannelsBitrateNorProgress() {
        val plan = BoardsStats.copy(isTranscoded = true, method = PlayMethod.DirectStream)
        val report =
            TranscodeReport(
                "hevc",
                "eac3",
                videoDirect = true,
                audioDirect = true,
                listOf(TranscodeReason.ContainerNotSupported),
                7_700_000,
                6,
                12.0,
                100f,
            )
        val remux = statsLines(PlaybackStats(plan, 1f, report), ENGLISH)
        assertEquals(ShownMethod.Remux, remux.method)
        assertEquals("HEVC (direct), EAC3 (direct)", remux.targetCodecs)
        assertNull(remux.progress)
        val stream =
            statsLines(
                PlaybackStats(plan, 1f, report.copy(audioCodec = "aac", audioDirect = false)),
                ENGLISH,
            )
        assertEquals(ShownMethod.DirectStream, stream.method)
        assertEquals("HEVC (direct), AAC", stream.targetCodecs)
        assertNull(stream.progress)
    }

    @Test
    fun aQualityStopsThePlanAndPreparesAgainAtThePositionWithItsLimit() {
        val vm = playing(plan = plan("p1").copy(source = SourceFacts("mkv", null, 7_700_000, null)))
        val next = playback.plan()
        engine.position = 20.minutes
        vm.chooseQuality(4_000_000)
        run()
        assertEquals("stop p1 20m", playback.reports.last())
        assertEquals("prepare e6 20m a=1 s=null", playback.calls.last())
        assertEquals(4_000_000, playback.bitrates.last())
        next.complete(Outcome.Success(plan("p2", transcoded = true)))
        run()
        assertEquals("p2 20m s=null", engine.opened.last())
        assertEquals(4_000_000, vm.state.value.quality)
        assertFalse(vm.state.value.directPlay)
    }

    @Test
    fun aFailedQualityKeepsThePreviousOneWithItsToast() {
        val vm = playing()
        playback.plan().complete(Outcome.Failure(DataError.Unexpected))
        vm.chooseQuality(4_000_000)
        run()
        assertEquals(PlayerMenu.Quality, vm.state.value.failedTrack)
        assertNull(vm.state.value.quality)
        assertEquals(listOf("stop p1 10m", "start p1 10m"), playback.reports.takeLast(2))
    }

    @Test
    fun statisticsValuesAsTheBoardWritesThem() {
        val plan = BoardsStats
        val stats = statsLines(PlaybackStats(plan, 1f), ENGLISH)
        assertEquals(ShownMethod.DirectPlay, stats.method)
        assertEquals("1×", stats.speed)
        assertEquals("mkv, 2.97 GB, 7.7 Mbps", stats.container)
        assertEquals("HEVC", stats.videoCodec)
        assertEquals("Main, Lv 120, 7.1 Mbps, 23.98 fps", stats.videoAttributes)
        assertEquals("8 Bit, yuv420p, SDR", stats.videoBitDepth)
        assertEquals("bt709", stats.videoColors)
        assertEquals("EAC3", stats.audioCodec)
        assertEquals("6 Ch, 640 Kbps, 48000 Hz", stats.audioAttributes)
        val hdr =
            statsLines(
                PlaybackStats(
                    plan.copy(
                        source =
                            plan.source.copy(
                                video =
                                    plan.source.video?.copy(hdr = HdrFormat.Hdr10, bitDepth = 10),
                            ),
                    ),
                    1f,
                ),
                ENGLISH,
            )
        assertEquals("10 Bit, yuv420p, HDR10", hdr.videoBitDepth)
        assertEquals("1.25×", ENGLISH.speed(1.25f))
        assertEquals("720 kbps", ENGLISH.bitrate(720_000))
        assertEquals("1.5 Mbps", ENGLISH.bitrate(1_500_000))
        assertEquals("4.0", ENGLISH.fixed(4.0, 1))
        assertEquals("5", ENGLISH.fixed(4.6, 0))
        val french = statsLines(PlaybackStats(plan, 1.25f), FRENCH)
        assertEquals("mkv, 2,97\u00A0Go, 7,7\u00A0Mbit/s", french.container)
        assertEquals("Main, Lv 120, 7,1\u00A0Mbit/s, 23,98\u00A0i/s", french.videoAttributes)
        assertEquals("8\u00A0bits, yuv420p, SDR", french.videoBitDepth)
        assertEquals("6 Ch, 640\u00A0kbit/s, 48000 Hz", french.audioAttributes)
        assertEquals("1,25×", french.speed)
    }

    @Test
    fun aSubtitleFileThatFailsAfterAQualityChangeKeepsTheNewPlan() {
        val vm = playing()
        vm.chooseSubtitle(4)
        run()
        val next = playback.plan()
        vm.chooseQuality(4_000_000)
        run()
        next.complete(Outcome.Success(plan("p2", transcoded = true, subtitleIndex = 4)))
        run()
        engine.ready()
        run()
        engine.listener?.onSubtitleFailed()
        run()
        assertNull(
            "no subtitles: the choice before the quality change belonged to the old plan",
            vm.state.value.subtitleIndex,
        )
        assertEquals(PlayerMenu.Subtitles, vm.state.value.failedTrack)
        assertTrue(
            "reports go on for the new plan",
            playback.reports.last().startsWith("progress p2"),
        )
        vm.back()
        run()
        assertEquals("stop p2 10m", playback.reports.last())
    }

    // Subtitle delay (PlayerDelay)

    @Test
    fun theDelayIsSetOnTheEngineForASeparateFile() {
        val vm = playing()
        assertEquals("no subtitles", DelayLine.Dimmed, vm.state.value.delayLine)
        vm.chooseSubtitle(4)
        run()
        assertEquals(DelayLine.Usable, vm.state.value.delayLine)
        vm.setSubtitleDelay(750.milliseconds)
        assertEquals(750.milliseconds, engine.subtitleDelay)
        assertEquals(750.milliseconds, vm.state.value.subtitleDelay)
        assertFalse(vm.state.value.subtitleLoading)
        vm.chooseSubtitle(3)
        run()
        assertEquals(
            "a track in the file the server cannot give as a file",
            DelayLine.Dimmed,
            vm.state.value.delayLine,
        )
        assertEquals("+750", delayText(750.milliseconds))
        assertEquals("−500", delayText((-500).milliseconds))
        assertEquals("0", delayText(Duration.ZERO))
    }

    /**
     * e6 with French in the file (3, given as a file by the server), English as a file (4), a PGS
     * track (6).
     */
    private fun inFile(
        session: String = "p1",
        transcoded: Boolean = false,
        subtitleIndex: Int? = 3,
        itemId: String = "e6",
    ) =
        plan(session, transcoded, subtitleIndex = subtitleIndex, itemId = itemId)
            .copy(
                subtitleTracks =
                    listOf(
                        subtitle(3, SubtitleDelivery.Embedded, fileUrl = "file3"),
                        subtitle(4, SubtitleDelivery.External, external = true, language = "eng"),
                        subtitle(6, SubtitleDelivery.Embedded, codec = "pgssub", image = true),
                    ),
            )

    private fun shownTrack(index: Int) =
        requireNotNull(engine.shown).subtitleTracks.single { it.index == index }

    @Test
    fun theFirstChangeOfTheDelayFetchesATrackOfTheFileAndSwitchesToIt() {
        val vm = playing(plan = inFile())
        assertEquals("looks as any text track", DelayLine.Usable, vm.state.value.delayLine)
        val prepares = playback.calls.count { it.startsWith("prepare") }
        vm.moveSubtitleDelay(later = true, repeat = false)
        vm.subtitleDelayReleased()
        assertEquals("subtitle 3", engine.selected.last())
        assertEquals(SubtitleDelivery.External, shownTrack(3).delivery)
        assertEquals("file3", shownTrack(3).url)
        assertEquals("srt", shownTrack(3).urlFormat)
        assertTrue("Loading subtitles…", vm.state.value.subtitleLoading)
        assertEquals(50.milliseconds, engine.subtitleDelay)
        assertEquals(3, vm.state.value.subtitleIndex)
        assertEquals(
            "no new plan: the video goes on",
            prepares,
            playback.calls.count { it.startsWith("prepare") },
        )
        val selects = engine.selected.size
        vm.moveSubtitleDelay(later = true, repeat = false)
        assertEquals("asked once", selects, engine.selected.size)
        engine.subtitleLoaded()
        assertFalse(vm.state.value.subtitleLoading)
        vm.setSubtitleDelay(Duration.ZERO)
        vm.moveSubtitleDelay(later = true, repeat = false)
        assertEquals("the file stays", selects, engine.selected.size)
        assertNull(vm.state.value.failedTrack)
    }

    @Test
    fun aFileThatFailsBringsTheTrackOfTheFileBackWithTheDelayAt0AndTheToast() {
        val vm = playing(plan = inFile())
        vm.setSubtitleDelay(750.milliseconds)
        engine.listener?.onSubtitleFailed()
        run()
        assertEquals(Duration.ZERO, vm.state.value.subtitleDelay)
        assertEquals(Duration.ZERO, engine.subtitleDelay)
        assertEquals(PlayerMenu.Subtitles, vm.state.value.failedTrack)
        assertFalse(vm.state.value.subtitleLoading)
        assertEquals(3, vm.state.value.subtitleIndex)
        assertEquals(SubtitleDelivery.Embedded, shownTrack(3).delivery)
        assertEquals(DelayLine.Usable, vm.state.value.delayLine)
    }

    @Test
    fun aDelayKeptFromTheEpisodeBeforeFetchesTheFileWhenTheNextStarts() {
        playback.neighboursAnswer = Outcome.Success(Neighbours(null, neighbour("e7")))
        val vm = playing(plan = inFile())
        vm.setSubtitleDelay(500.milliseconds)
        engine.listener?.onSubtitleLoaded()
        val next = playback.plan()
        vm.next()
        run()
        next.complete(Outcome.Success(inFile("p2", itemId = "e7")))
        run()
        assertEquals("p2 0s s=3", engine.opened.last())
        assertEquals("file3", shownTrack(3).url)
        assertTrue(vm.state.value.subtitleLoading)
        assertEquals(500.milliseconds, vm.state.value.subtitleDelay)
    }

    @Test
    fun aTrackOfTheFileOnATranscodeIsFetchedTheSameWayAndAFileTheServerSendsIsNot() {
        val vm = playing(plan = inFile(transcoded = true))
        vm.setSubtitleDelay(500.milliseconds)
        assertEquals("file3", shownTrack(3).url)
        assertTrue(vm.state.value.subtitleLoading)
        assertEquals("no new plan", 1, playback.calls.count { it.startsWith("prepare") })
        engine.subtitleLoaded()
        val selects = engine.selected.size
        vm.chooseSubtitle(4)
        run()
        assertEquals(selects + 1, engine.selected.size)
        assertEquals("sub4", shownTrack(4).url)
        assertFalse("the server's own file needs nothing", vm.state.value.subtitleLoading)
    }

    @Test
    fun aQualityChangeWithADelayOpensTheNewPlanWithTheFile() {
        val vm = playing(plan = inFile())
        vm.setSubtitleDelay(500.milliseconds)
        engine.subtitleLoaded()
        val next = playback.plan()
        vm.chooseQuality(4_000_000)
        run()
        next.complete(Outcome.Success(inFile("p2", transcoded = true)))
        run()
        assertEquals("p2 10m s=3", engine.opened.last())
        assertEquals("file3", shownTrack(3).url)
        assertFalse("the file read before is used again", vm.state.value.subtitleLoading)
    }

    @Test
    fun aQualityChangeWhileTheFileLoadsKeepsLoading() {
        val vm = playing(plan = inFile())
        vm.setSubtitleDelay(500.milliseconds)
        val next = playback.plan()
        vm.chooseQuality(4_000_000)
        run()
        next.complete(Outcome.Success(inFile("p2", transcoded = true)))
        run()
        assertEquals("file3", shownTrack(3).url)
        assertTrue(vm.state.value.subtitleLoading)
        engine.subtitleLoaded()
        assertFalse(vm.state.value.subtitleLoading)
    }

    /**
     * Delay set then Reset while the file loads; then [replan] makes a new plan, which drops the
     * file.
     */
    private fun resetWhileLoadingThen(replan: (PlayerViewModel) -> Unit) {
        val vm = playing(plan = inFile())
        vm.setSubtitleDelay(50.milliseconds)
        vm.setSubtitleDelay(Duration.ZERO)
        assertTrue("the file goes on loading", vm.state.value.subtitleLoading)
        val next = playback.plan()
        replan(vm)
        run()
        next.complete(Outcome.Success(inFile("p2", transcoded = true)))
        run()
        engine.ready()
        run()
        assertEquals(SubtitleDelivery.Embedded, shownTrack(3).delivery)
        assertFalse("no file on its way", vm.state.value.subtitleLoading)
        // A later delay switches the new plan's track, and its failure keeps the new plan.
        vm.setSubtitleDelay(100.milliseconds)
        assertEquals("p2", engine.shown?.playSessionId)
        assertEquals("file3", shownTrack(3).url)
        assertTrue(vm.state.value.subtitleLoading)
        engine.listener?.onSubtitleFailed()
        run()
        assertEquals("p2", engine.shown?.playSessionId)
        assertEquals(SubtitleDelivery.Embedded, shownTrack(3).delivery)
        assertEquals(Duration.ZERO, vm.state.value.subtitleDelay)
        assertFalse(vm.state.value.subtitleLoading)
        assertTrue("reports go on for the new plan", playback.reports.last().contains("p2"))
    }

    @Test
    fun resetWhileTheFileLoadsThenAQualityChange() = resetWhileLoadingThen {
        it.chooseQuality(4_000_000)
    }

    @Test
    fun resetWhileTheFileLoadsThenARetryAfterAnError() = resetWhileLoadingThen {
        engine.listener?.onError(Conversion.All)
    }

    @Test
    fun anAudioChangeWhileTheFileLoadsStaysWhenTheFileFails() {
        val vm = playing(plan = inFile())
        vm.setSubtitleDelay(500.milliseconds)
        vm.chooseAudio(2)
        engine.listener?.onSubtitleFailed()
        run()
        assertEquals(2, vm.state.value.audioIndex)
        assertEquals(2, engine.shown?.audioIndex)
        assertEquals(3, vm.state.value.subtitleIndex)
        assertEquals(SubtitleDelivery.Embedded, shownTrack(3).delivery)
        assertEquals(Duration.ZERO, vm.state.value.subtitleDelay)
        assertEquals(PlayerMenu.Subtitles, vm.state.value.failedTrack)
    }

    @Test
    fun aSwitchedTrackChosenAgainLoadsItsFileAgainAndItsFailureBringsTheTrackBack() {
        val vm = playing(plan = inFile())
        vm.setSubtitleDelay(500.milliseconds)
        engine.subtitleLoaded()
        vm.chooseSubtitle(null)
        run()
        assertFalse(vm.state.value.subtitleLoading)
        vm.chooseSubtitle(3)
        run()
        assertEquals("file3", shownTrack(3).url)
        assertTrue("Loading subtitles…", vm.state.value.subtitleLoading)
        assertFalse(
            "the line looks as any track in the video file",
            vm.state.value.subtitles.single { it.index == 3 }.external,
        )
        engine.listener?.onSubtitleFailed()
        run()
        assertEquals(3, vm.state.value.subtitleIndex)
        assertEquals(SubtitleDelivery.Embedded, shownTrack(3).delivery)
        assertEquals(Duration.ZERO, vm.state.value.subtitleDelay)
        assertEquals(Duration.ZERO, engine.subtitleDelay)
        assertFalse(vm.state.value.subtitleLoading)
        assertEquals(PlayerMenu.Subtitles, vm.state.value.failedTrack)
    }

    @Test
    fun offOrAnotherTrackWhileTheFileLoadsIgnoresItsLateAnswer() {
        val vm = playing(plan = inFile())
        vm.setSubtitleDelay(500.milliseconds)
        vm.chooseSubtitle(null)
        run()
        assertFalse(vm.state.value.subtitleLoading)
        engine.listener?.onSubtitleLoaded()
        assertFalse(vm.state.value.subtitleLoading)
        assertNull(vm.state.value.subtitleIndex)
        vm.chooseSubtitle(4)
        run()
        assertFalse("the server's own file", vm.state.value.subtitleLoading)
        engine.listener?.onSubtitleFailed()
        run()
        assertEquals(
            "not the failure of the track in the video file",
            500.milliseconds,
            vm.state.value.subtitleDelay,
        )
        assertNull("the choice before the file that failed", vm.state.value.subtitleIndex)
    }

    @Test
    fun aNewPlanWithASubtitleTheServerDrawsDropsTheFile() {
        val tracks = inFile().subtitleTracks + subtitle(5, SubtitleDelivery.BurnedIn, codec = "ass")
        val vm = playing(plan = inFile().copy(subtitleTracks = tracks))
        vm.setSubtitleDelay(500.milliseconds)
        assertTrue(vm.state.value.subtitleLoading)
        val next = playback.plan()
        vm.chooseSubtitle(5)
        run()
        next.complete(
            Outcome.Success(
                inFile("p2", transcoded = true, subtitleIndex = 5).copy(subtitleTracks = tracks),
            ),
        )
        run()
        assertEquals("p2 10m s=5", engine.opened.last())
        assertFalse(vm.state.value.subtitleLoading)
        assertEquals(DelayLine.Dimmed, vm.state.value.delayLine)
        val selects = engine.selected.size
        vm.setSubtitleDelay(600.milliseconds)
        assertEquals("nothing to fetch", selects, engine.selected.size)
        assertFalse(vm.state.value.subtitleLoading)
    }

    @Test
    fun aPictureTrackCannotBeMoved() {
        val vm = playing(plan = inFile(subtitleIndex = 6))
        assertEquals(DelayLine.ImageSize, vm.state.value.delayLine)
        val selects = engine.selected.size
        vm.setSubtitleDelay(500.milliseconds)
        assertEquals(selects, engine.selected.size)
        assertFalse(vm.state.value.subtitleLoading)
    }

    // Starting tracks

    @Test
    fun theServersChoiceStartsTheItem() {
        val answer = playback.plan()
        player()
        run()
        answer.complete(Outcome.Success(plan("p1").copy(serverChoice = TrackChoice(2, 4))))
        run()
        assertEquals("p1 10m s=4", engine.opened.last())
    }

    @Test
    fun theServersChoiceOnATranscodeAsksANewPlan() {
        val answer = playback.plan()
        val second = playback.plan()
        player()
        run()
        answer.complete(
            Outcome.Success(plan("p1", transcoded = true).copy(serverChoice = TrackChoice(2, 3))),
        )
        run()
        assertEquals("prepare e6 10m a=2 s=3", playback.calls.last())
        second.complete(
            Outcome.Success(plan("p2", transcoded = true, audioIndex = 2, subtitleIndex = 3)),
        )
        run()
        assertEquals(listOf("p2 10m s=3"), engine.opened)
    }

    // Reports and closing

    @Test
    fun backBeforeTheVideoShowsSendsNoStop() {
        val answer = playback.plan()
        val vm = player()
        run()
        answer.complete(Outcome.Success(plan("p1")))
        run()
        vm.back()
        run()
        assertEquals(1, exits.size)
        assertTrue(playback.reports.isEmpty())
        assertTrue("the decoders are let go", engine.stopped)
    }

    @Test
    fun backDuringAReplanStopsOnce() {
        val vm = playing(plan = plan("p1", transcoded = true))
        playback.plan()
        vm.chooseAudio(2)
        run()
        vm.back()
        run()
        assertEquals(listOf("start p1 10m", "stop p1 10m"), playback.reports)
    }

    @Test
    fun aPauseDuringAReplanSendsNothingForTheStoppedSession() {
        val vm = playing(plan = plan("p1", transcoded = true))
        playback.plan()
        vm.chooseAudio(2)
        run()
        vm.playPause()
        vm.jumpForward()
        run(5.seconds)
        assertEquals(listOf("start p1 10m", "stop p1 10m"), playback.reports)
    }

    @Test
    fun nextDuringAReplanDropsIt() {
        withNext()
        val vm = playing(plan = plan("p1", transcoded = true))
        val replan = playback.plan()
        vm.chooseAudio(2)
        run()
        val next = playback.plan()
        vm.next()
        run()
        replan.complete(Outcome.Success(plan("old", transcoded = true)))
        next.complete(Outcome.Success(plan("p2", itemId = "e7")))
        run()
        assertTrue(engine.opened.none { it.startsWith("old") })
    }

    @Test
    fun thePlayerClosesAtOnceWhileTheStopIsStillOnItsWay() {
        playing()
        playback.reportAnswer = Outcome.Success(Unit)
        val hanging = kotlinx.coroutines.CompletableDeferred<Unit>()
        val slow =
            object : dev.naison.crossfin.core.PlaybackRepository by playback {
                override suspend fun reportStop(
                    plan: PlaybackPlan,
                    position: Duration,
                    failed: Boolean,
                ): Outcome<Unit> {
                    hanging.await()
                    return Outcome.Success(Unit)
                }
            }
        store.clear()
        exits.clear()
        val answer = playback.plan()
        val vm =
            newViewModel(store) {
                PlayerViewModel(
                    slow,
                    accounts,
                    settings,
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
        run()
        answer.complete(Outcome.Success(plan("p9")))
        playback.item("e6").complete(Outcome.Success(playerItem("e6")))
        run()
        engine.ready()
        run()
        vm.back()
        run()
        assertEquals(1, exits.size)
        run(3.seconds)
        hanging.complete(Unit)
        run()
    }

    @Test
    fun aStopSlowerThan2SecondsStillReachesTheServerAndTheScreenBelowWaitsAtMost2Seconds() {
        val vm = playing()
        playback.stopTime = 5.seconds
        vm.back()
        run()
        var sent = false
        MainScope().launch {
            playerStops.sent()
            sent = true
        }
        run(1900.milliseconds)
        assertFalse(sent)
        run(200.milliseconds)
        assertTrue("the screen below waits 2 s at most", sent)
        assertTrue(playback.reports.none { it.startsWith("stop") })
        run(3.seconds)
        assertEquals("not cancelled", "stop p1 10m", playback.reports.last())
    }

    @Test
    fun aTrackChangeWaitsAtMost2SecondsForASlowStopThatStillReachesTheServer() {
        val vm = playing()
        playback.stopTime = 5.seconds
        playback.plan()
        vm.chooseSubtitle(5)
        run(1900.milliseconds)
        assertFalse("prepare e6 10m a=1 s=5" in playback.calls)
        run(200.milliseconds)
        assertTrue("prepare e6 10m a=1 s=5" in playback.calls)
        run(3.seconds)
        assertTrue("not cancelled", "stop p1 10m" in playback.calls)
    }

    @Test
    fun theOldPlansStopComesBeforeTheNewPrepareForASubtitleDrawnByTheServer() {
        val vm = playing()
        playback.plan()
        vm.chooseSubtitle(5)
        run()
        val stop = playback.calls.indexOf("stop p1 10m")
        val prepare = playback.calls.indexOf("prepare e6 10m a=1 s=5")
        assertTrue(stop in 0 until prepare)
    }

    @Test
    fun aFailedItemRequestKeepsThePlaybackGoing() {
        val answer = playback.plan()
        player()
        run()
        answer.complete(Outcome.Success(plan("p1")))
        playback.item("e6").complete(Outcome.Failure(DataError.Unreachable))
        run()
        engine.ready()
        run()
        assertTrue(exits.isEmpty())
        assertEquals("start p1 10m", playback.reports.last())
    }
}
