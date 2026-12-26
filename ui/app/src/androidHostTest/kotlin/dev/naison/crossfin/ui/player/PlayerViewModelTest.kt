package dev.naison.crossfin.ui.player

import android.os.Looper
import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.testCoroutines
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class PlayerViewModelTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
    private val playback = FakePlayback()
    private val engine = FakeEngine()
    private val accounts = playerAccounts()
    private val exits = mutableListOf<PlayerExit>()
    private var replaced: List<Screen>? = null
    private val store = ViewModelStore()

    private fun player(start: Duration = 10.minutes) =
        newViewModel(store) {
            PlayerViewModel(
                playback,
                accounts,
                FakeSettings(),
                FakeImages,
                playerStops,
                engine,
                "e6",
                start,
                OPENING,
                { replaced = it },
            ) {
                exits += it
            }
        }

    /** Runs what is due on the main thread, then lets [time] pass. */
    private fun run(time: Duration = Duration.ZERO) {
        shadowOf(Looper.getMainLooper()).idle()
        if (time > Duration.ZERO) shadowOf(Looper.getMainLooper()).idleFor(time.toJavaDuration())
    }

    /** A player whose video shows: plan p1 on direct play, the episode known. */
    private fun playing(transcoded: Boolean = false, subtitleIndex: Int? = null): PlayerViewModel {
        val plan = playback.plan()
        val vm = player()
        run()
        plan.complete(Outcome.Success(plan("p1", transcoded, subtitleIndex = subtitleIndex)))
        playback.item("e6").complete(Outcome.Success(playerItem("e6")))
        run()
        engine.ready()
        run()
        return vm
    }

    @Test
    fun itemAndStreamAreAskedAtOnceAndPlaybackStartsWithTheStream() {
        val answer = playback.plan()
        val vm = player()
        run()
        assertEquals(listOf("item e6", "prepare e6 10m a=null s=null"), playback.calls)
        assertTrue(vm.state.value.loading)
        answer.complete(Outcome.Success(plan("p1")))
        run()
        assertEquals("the item has not answered yet", listOf("p1 10m s=null"), engine.opened)
        engine.ready()
        run()
        assertFalse(vm.state.value.loading)
        assertEquals(listOf("start p1 10m"), playback.reports)
        playback.item("e6").complete(Outcome.Success(playerItem("e6")))
        run()
        assertEquals(PlayerTitle("Black Sails", "Name e6", 1, 6), vm.state.value.title)
        assertTrue(vm.state.value.episode)
    }

    @Test
    fun progressEvery3SecondsWhilePlayingAnd15WhilePausedAndAtOnceOnPauseAndSeek() {
        val vm = playing()
        run(3.seconds)
        assertEquals(listOf("start p1 10m", "progress p1 a=1 s=null 10m"), playback.reports)
        vm.playPause()
        run()
        assertEquals("progress p1 a=1 s=null 10m paused", playback.reports.last())
        run(14.seconds)
        assertEquals(3, playback.reports.size)
        run(1.seconds)
        assertEquals(4, playback.reports.size)
        vm.jumpForward()
        run()
        assertEquals("progress p1 a=1 s=null 10m 10s paused", playback.reports.last())
        vm.jumpBack()
        vm.jumpBack()
        run()
        assertEquals("progress p1 a=1 s=null 9m 50s paused", playback.reports.last())
    }

    @Test
    fun theControlsHideAfter5SecondsWithoutAKeyAlsoWhilePaused() {
        val vm = playing()
        vm.playPause()
        vm.showControls()
        run(4.seconds)
        vm.onKey()
        run(4.seconds)
        assertTrue(vm.state.value.controls)
        run(1.seconds)
        assertFalse(vm.state.value.controls)
    }

    @Test
    fun backStepsOutOfAListToItsMenuThenOutOfTheMenuThenHidesTheControls() {
        val vm = playing()
        vm.showControls()
        vm.openMenu(PlayerMenu.Options)
        vm.openMenu(PlayerMenu.Speed)
        vm.back()
        assertEquals(PlayerMenu.Options, vm.state.value.menu)
        vm.openMenu(PlayerMenu.Quality)
        vm.back()
        assertEquals(PlayerMenu.Options, vm.state.value.menu)
        vm.back()
        assertNull(vm.state.value.menu)
        assertTrue(vm.state.value.controls)
        vm.back()
        assertFalse(vm.state.value.controls)
        assertTrue(exits.isEmpty())
    }

    @Test
    fun aMenuStaysWithoutAKeyUntilBackThenTheControlsHide5SecondsLater() {
        val vm = playing()
        for (menu in
            listOf(
                PlayerMenu.Audio,
                PlayerMenu.Subtitles,
                PlayerMenu.Options,
                PlayerMenu.Speed,
                PlayerMenu.Quality,
            )) {
            vm.showControls()
            vm.onKey()
            vm.openMenu(menu)
            run(10.seconds)
            assertEquals(menu, vm.state.value.menu)
            assertTrue(vm.state.value.controls)
            vm.onKey()
            vm.back()
            if (menu == PlayerMenu.Speed || menu == PlayerMenu.Quality) {
                assertEquals(PlayerMenu.Options, vm.state.value.menu)
                run(10.seconds)
                assertEquals(PlayerMenu.Options, vm.state.value.menu)
                vm.onKey()
                vm.back()
            }
            assertNull("Back closes the menu only", vm.state.value.menu)
            assertTrue(vm.state.value.controls)
            run(4.9.seconds)
            assertTrue(vm.state.value.controls)
            run(100.milliseconds)
            assertFalse(vm.state.value.controls)
            run(2.seconds)
        }
        assertTrue(exits.isEmpty())
    }

    @Test
    fun theControlsStayWhileTheDelayPanelShowsAndBackFromItHidesThemAndKeepsTheDelay() {
        val vm = playing()
        vm.showControls()
        vm.openMenu(PlayerMenu.Subtitles)
        run(PlayerViewModel.CONTROLS_TIME - 100.milliseconds)
        assertTrue("the menu stays", vm.state.value.controls)
        vm.openMenu(PlayerMenu.SubtitleDelay)
        run(2.seconds)
        vm.onKey()
        vm.moveSubtitleDelay(later = true, repeat = false)
        vm.subtitleDelayReleased()
        run(10.seconds)
        assertTrue(vm.state.value.controls)
        assertEquals(PlayerMenu.SubtitleDelay, vm.state.value.menu)
        vm.onKey()
        vm.back()
        assertFalse(vm.state.value.controls)
        assertNull(vm.state.value.menu)
        assertEquals(50.milliseconds, vm.state.value.subtitleDelay)
        assertEquals(50.milliseconds, engine.subtitleDelay)
        assertTrue(exits.isEmpty())
        vm.showControls()
        run(PlayerViewModel.CONTROLS_TIME - 100.milliseconds)
        assertTrue(vm.state.value.controls)
        run(100.milliseconds)
        assertFalse("the timer works again", vm.state.value.controls)
    }

    @Test
    fun theControlsStayWhileTheRowsUnderThemShowUntilBack() {
        val vm = playing()
        vm.showControls()
        vm.rowsShown(true)
        vm.onKey()
        run(1.minutes)
        assertTrue("the rows show", vm.state.value.controls)
        vm.rowsShown(false)
        run(PlayerViewModel.CONTROLS_TIME - 100.milliseconds)
        assertTrue(vm.state.value.controls)
        run(100.milliseconds)
        assertFalse("the rows have gone: the timer works again", vm.state.value.controls)
        vm.showControls()
        vm.rowsShown(true)
        vm.back()
        assertFalse("one Back hides everything", vm.state.value.controls)
        assertTrue(exits.isEmpty())
    }

    @Test
    fun aPressMovesTheDelayBy50Milliseconds() {
        val vm = playing()
        vm.moveSubtitleDelay(later = true, repeat = false)
        vm.subtitleDelayReleased()
        run(3.seconds)
        vm.moveSubtitleDelay(later = true, repeat = false)
        vm.subtitleDelayReleased()
        vm.moveSubtitleDelay(later = false, repeat = false)
        assertEquals(50.milliseconds, vm.state.value.subtitleDelay)
    }

    @Test
    fun aHeldKeyMovesTheDelayAsScrubbingGrowsItsStepAndStopsAt10Seconds() {
        val vm = playing()
        vm.moveSubtitleDelay(later = true, repeat = false)
        // Repeats every 50 ms, as the remote sends them; returns the last step.
        fun hold(time: Duration, later: Boolean = true): Duration {
            var step = Duration.ZERO
            repeat((time / 50.milliseconds).toInt()) {
                run(50.milliseconds)
                val before = vm.state.value.subtitleDelay
                vm.moveSubtitleDelay(later, repeat = true)
                step = (vm.state.value.subtitleDelay - before).absoluteValue
            }
            return step
        }
        assertEquals(50.milliseconds, hold(1.95.seconds))
        assertEquals(150.milliseconds, hold(50.milliseconds))
        // Away from the end, so that the last step is not cut by it.
        vm.setSubtitleDelay((-5).seconds)
        assertEquals(150.milliseconds, hold(2.95.seconds))
        vm.setSubtitleDelay((-5).seconds)
        assertEquals(300.milliseconds, hold(50.milliseconds))
        hold(5.seconds)
        assertEquals(10.seconds, vm.state.value.subtitleDelay)
        vm.subtitleDelayReleased()
        vm.moveSubtitleDelay(later = false, repeat = false)
        assertEquals(
            "a new press starts at 50 ms",
            9_950.milliseconds,
            vm.state.value.subtitleDelay,
        )
        hold(10.seconds, later = false)
        assertEquals((-10).seconds, vm.state.value.subtitleDelay)
        assertEquals((-10).seconds, engine.subtitleDelay)
    }

    @Test
    fun theBackCaretLeavesAtOnceWithTheControlsShown() {
        val vm = playing()
        engine.position = 12.minutes
        vm.showControls()
        vm.leavePlayer()
        vm.leavePlayer()
        vm.back()
        run(10.seconds)
        assertEquals(listOf(PlayerExit()), exits)
        assertEquals(
            "one stop report",
            listOf("stop p1 12m"),
            playback.reports.filter { it.startsWith("stop") },
        )
        assertEquals("stop p1 12m", playback.reports.last())
    }

    @Test
    fun thePlayAndPauseKeysPlayAndPause() {
        val vm = playing()
        vm.pause()
        vm.pause()
        assertFalse(engine.playing)
        assertFalse(vm.state.value.playing)
        vm.resume()
        vm.resume()
        assertTrue(engine.playing)
        assertTrue(vm.state.value.playing)
    }

    @Test
    fun nothingOpensTheControlsWhileLoading() {
        val vm = player()
        run()
        vm.showControls()
        assertFalse(vm.state.value.controls)
    }

    @Test
    fun backHidesTheControlsIsIgnoredForHalfASecondThenLeavesAfterTheStopReport() {
        val vm = playing()
        engine.position = 12.minutes
        vm.showControls()
        vm.openMenu(PlayerMenu.Audio)
        vm.back()
        assertTrue("Back closes the menu only", vm.state.value.controls)
        assertNull(vm.state.value.menu)
        vm.back()
        assertFalse(vm.state.value.controls)
        run(400.milliseconds)
        vm.back()
        run()
        assertTrue(exits.isEmpty())
        run(100.milliseconds)
        vm.back()
        run()
        assertEquals(listOf(PlayerExit()), exits)
        assertEquals("stop p1 12m", playback.reports.last())
        assertFalse(engine.playing)
        run(10.seconds)
        assertEquals(
            "nothing is sent after the player closed",
            "stop p1 12m",
            playback.reports.last(),
        )
    }

    @Test
    fun backIsIgnoredForOneSecondFromTheStartOfAnAutoHide() {
        val vm = playing()
        vm.showControls()
        run(PlayerViewModel.CONTROLS_TIME)
        assertFalse("hidden by the timer", vm.state.value.controls)
        run(900.milliseconds)
        vm.back()
        run()
        assertTrue(exits.isEmpty())
        assertFalse("Back does not bring the controls back", vm.state.value.controls)
        run(200.milliseconds)
        vm.back()
        run()
        assertEquals(listOf(PlayerExit()), exits)
    }

    @Test
    fun backSixTenthsOfASecondAfterAHideByBackLeaves() {
        val vm = playing()
        vm.showControls()
        vm.back()
        run(600.milliseconds)
        vm.back()
        run()
        assertEquals(listOf(PlayerExit()), exits)
    }

    @Test
    fun aBackPressedWithinTheSecondIsIgnoredWhateverTheTimeOfItsRelease() {
        val vm = playing()
        vm.showControls()
        run(PlayerViewModel.CONTROLS_TIME)
        run(950.milliseconds)
        vm.backDown()
        run(100.milliseconds)
        vm.back()
        run()
        assertTrue("pressed at 0.95 s, released at 1.05 s", exits.isEmpty())
        vm.showControls()
        run(PlayerViewModel.CONTROLS_TIME)
        run(500.milliseconds)
        vm.backDown()
        run(1.seconds)
        vm.back()
        run()
        assertTrue("held across the second", exits.isEmpty())
        vm.backDown()
        vm.back()
        run()
        assertEquals(listOf(PlayerExit()), exits)
    }

    @Test
    fun aSpeedTrackOrQualityChoiceIgnoresBackForOneSecond() {
        val vm = playing()
        val choices =
            listOf<Pair<String, () -> Unit>>(
                "speed" to { vm.chooseSpeed(1.5f) },
                "audio" to { vm.chooseAudio(1) },
                "subtitles" to { vm.chooseSubtitle(null) },
                "quality" to { vm.chooseQuality(null) },
            )
        for ((name, choose) in choices) {
            vm.showControls()
            choose()
            assertFalse(name, vm.state.value.controls)
            run(900.milliseconds)
            vm.back()
            run()
            assertTrue("$name: 0.9 s after, ignored", exits.isEmpty())
            run(200.milliseconds)
        }
        vm.back()
        run()
        assertEquals("1.1 s after: leaves", listOf(PlayerExit()), exits)
    }

    @Test
    fun backIsIgnoredForOneSecondAfterTheScrubJumpHidesTheControls() {
        val vm = playing()
        vm.showControls()
        vm.scrub(forward = true, repeat = false)
        vm.scrubReleased()
        run(PlayerViewModel.SCRUB_COMMIT)
        assertFalse(vm.state.value.controls)
        run(900.milliseconds)
        vm.back()
        run()
        assertTrue(exits.isEmpty())
        run(200.milliseconds)
        vm.back()
        run()
        assertEquals(1, exits.size)
    }

    @Test
    fun theControlsShowAgainDuringTheSecondAfterAnAutoHide() {
        val vm = playing()
        vm.showControls()
        run(PlayerViewModel.CONTROLS_TIME)
        run(300.milliseconds)
        vm.showControls()
        assertTrue(vm.state.value.controls)
    }

    @Test
    fun theEndStopsAndCloses() {
        val vm = playing()
        engine.position = 55.minutes
        engine.listener?.onState(EngineState.Ended)
        run()
        assertEquals("stop p1 55m", playback.reports.last())
        assertEquals(listOf(PlayerExit()), exits)
        vm.onBackground()
        vm.onForeground()
        run()
        assertEquals("closes once", 1, exits.size)
    }

    @Test
    fun theBackgroundStopsTheStreamAndTheReturnGoesOnPausedAsItWas() {
        val vm = playing(subtitleIndex = 3)
        vm.pause()
        vm.showControls()
        engine.position = 11.minutes
        vm.onBackground()
        run(10.minutes)
        assertTrue(engine.stopped)
        assertEquals("stop p1 11m", playback.reports.last())
        assertTrue("stays open", exits.isEmpty())
        val answer = playback.plan()
        vm.onForeground()
        run()
        assertTrue(vm.state.value.loading)
        assertEquals("prepare e6 11m a=1 s=3", playback.calls.last())
        answer.complete(Outcome.Success(plan("p2", subtitleIndex = 3)))
        run()
        engine.ready()
        run()
        assertEquals("p2 11m s=3", engine.opened.last())
        assertFalse(engine.playing)
        assertFalse(vm.state.value.loading)
        assertFalse(vm.state.value.playing)
        assertEquals("start p2 11m paused", playback.reports.last())
        assertTrue(exits.isEmpty())
    }

    @Test
    fun theReturnPlaysWhatWasPlaying() {
        val vm = playing()
        vm.onBackground()
        playback.plan().complete(Outcome.Success(plan("p2")))
        vm.onForeground()
        run()
        assertEquals("p2 10m s=null", engine.opened.last())
        assertTrue(engine.playing)
    }

    @Test
    fun theReturnWithoutTheServerClosesWithTheToast() {
        val vm = playing()
        vm.onBackground()
        playback.plan().complete(Outcome.Failure(DataError.Unreachable))
        vm.onForeground()
        run()
        assertEquals(listOf(PlayerExit(PlayerToast.Stopped)), exits)
    }

    @Test
    fun theBackgroundBeforeTheVideoShowsLoadsTheItemAgainOnReturn() {
        val late = playback.plan()
        val vm = player()
        run()
        vm.onBackground()
        late.complete(Outcome.Success(plan("p1")))
        run()
        assertTrue("nothing starts in the background", engine.opened.isEmpty())
        playback.plan().complete(Outcome.Success(plan("p2")))
        vm.onForeground()
        run()
        assertEquals(listOf("p2 10m s=null"), engine.opened)
        assertTrue(exits.isEmpty())
    }

    @Test
    fun audioOnDirectPlayChangesInThePlayer() {
        val vm = playing()
        vm.showControls()
        vm.chooseAudio(2)
        run()
        assertFalse("OK closes the whole OSD", vm.state.value.controls)
        assertEquals(listOf("audio 2"), engine.selected)
        assertEquals(2, vm.state.value.audioIndex)
        assertEquals("progress p1 a=2 s=null 10m", playback.reports.last())
        engine.selects = false
        vm.chooseAudio(1)
        run()
        assertEquals(PlayerMenu.Audio, vm.state.value.failedTrack)
        assertEquals(2, vm.state.value.audioIndex)
    }

    @Test
    fun audioOnATranscodeStopsThePlanThenAsksANewOne() {
        val vm = playing(transcoded = true)
        val next = playback.plan()
        engine.position = 20.minutes
        vm.chooseAudio(2)
        run()
        assertEquals("stop p1 20m", playback.reports.last())
        assertEquals("prepare e6 20m a=2 s=null", playback.calls.last())
        next.complete(Outcome.Success(plan("p2", transcoded = true, audioIndex = 2)))
        run()
        assertEquals("p2 20m s=null", engine.opened.last())
        engine.ready()
        run()
        assertEquals("start p2 20m", playback.reports.last())
    }

    @Test
    fun aFailedChangeOnATranscodeKeepsThePreviousTrackPlaying() {
        val vm = playing(transcoded = true)
        playback.plan().complete(Outcome.Failure(DataError.Unexpected))
        vm.chooseAudio(2)
        run()
        assertEquals(PlayerMenu.Audio, vm.state.value.failedTrack)
        assertEquals(1, vm.state.value.audioIndex)
        assertEquals(listOf("stop p1 10m", "start p1 10m"), playback.reports.takeLast(2))
        assertEquals(1, engine.opened.size)
        vm.toastShown()
        assertNull(vm.state.value.failedTrack)
    }

    @Test
    fun subtitlesInTheStreamOrAFileOrDrawnByTheServer() {
        val vm = playing()
        vm.chooseSubtitle(3)
        run()
        assertEquals(listOf("subtitle 3"), engine.selected)
        vm.chooseSubtitle(4)
        run()
        assertEquals(
            "a file is read by the engine, the video goes on",
            listOf("p1 10m s=null"),
            engine.opened,
        )
        vm.chooseSubtitle(null)
        run()
        assertEquals(listOf("subtitle 3", "subtitle 4", "subtitle null"), engine.selected)
        val burned = playback.plan()
        vm.chooseSubtitle(5)
        run()
        assertEquals("prepare e6 10m a=1 s=5", playback.calls.last())
        burned.complete(Outcome.Success(plan("p2", transcoded = true, subtitleIndex = 5)))
        run()
        assertEquals("p2 10m s=5", engine.opened.last())
        assertEquals("start p1 10m", playback.reports.first())
    }

    @Test
    fun aSubtitleFileThatFailsToLoadGoesBackToThePreviousChoice() {
        val vm = playing(subtitleIndex = 3)
        vm.chooseSubtitle(4)
        run()
        engine.listener?.onSubtitleFailed()
        run()
        assertEquals("subtitle 3", engine.selected.last())
        assertEquals(PlayerMenu.Subtitles, vm.state.value.failedTrack)
        assertEquals(3, vm.state.value.subtitleIndex)
        assertTrue(exits.isEmpty())
    }

    @Test
    fun playbackThatDoesNotStartClosesWithTheToastOfItsKind() {
        playback.plan().complete(Outcome.Failure(DataError.Unexpected))
        player()
        run()
        assertEquals(listOf(PlayerExit(PlayerToast.CantPlayEpisode)), exits)
    }

    @Test
    fun aFilmThatFailsInThePlayerSaysFilm() {
        playback.plan().complete(Outcome.Success(plan("p1")))
        playback.item("e6").complete(Outcome.Success(playerItem("e6", ItemKind.Film)))
        player()
        run()
        engine.listener?.onError(null)
        run()
        assertEquals(listOf(PlayerExit(PlayerToast.CantPlayFilm)), exits)
        assertTrue("the server never heard of this session", playback.reports.isEmpty())
    }

    @Test
    fun playbackThatStopsClosesWithThePositionKept() {
        playing()
        engine.position = 30.minutes
        engine.listener?.onError(null)
        run()
        assertEquals("stop p1 30m failed", playback.reports.last())
        assertEquals(listOf(PlayerExit(PlayerToast.Stopped)), exits)
    }

    @Test
    fun anEndedSignInOpensThePasswordForm() {
        playback.plan().complete(Outcome.Failure(DataError.Unauthorized))
        player()
        run()
        assertEquals(Screen.Password(ACCOUNT.server, "Alex", expired = true), replaced?.last())
        assertTrue(exits.isEmpty())
    }

    @Test
    fun unknownNeighboursLeaveTheButtonsAsWithNone() {
        playback.neighboursAnswer = Outcome.Failure(DataError.Unreachable)
        val vm = playing()
        assertNull(vm.state.value.previous)
        assertNull(vm.state.value.next)
        assertTrue(vm.state.value.episode)
    }

    @Test
    fun nextStopsThisEpisodeAndPlaysTheNextWhereItStopped() {
        // Watched, it still plays where it stopped (issue #42).
        playback.neighboursAnswer =
            Outcome.Success(Neighbours(null, neighbour("e7", 3.minutes, watched = true)))
        val vm = playing()
        assertEquals("e7", vm.state.value.next?.id)
        engine.position = 50.minutes
        val next = playback.plan()
        vm.next()
        run()
        assertEquals("stop p1 50m", playback.reports.last())
        assertTrue(vm.state.value.loading)
        assertEquals(PlayerTitle("Black Sails", "Name e7", 1, 7), vm.state.value.title)
        assertEquals(
            "prepare e7 3m a=null s=null",
            playback.calls.last { it.startsWith("prepare") },
        )
        next.complete(Outcome.Success(plan("p2", itemId = "e7")))
        playback.item("e7").complete(Outcome.Success(playerItem("e7")))
        run()
        engine.ready()
        run()
        assertEquals("start p2 3m", playback.reports.last())
        vm.back()
        run()
        assertEquals(listOf(PlayerExit(show = Screen.Show("show", "e7", "s1"))), exits)
    }

    @Test
    fun leavingReleasesThePlayer() {
        playing()
        store.clear()
        assertTrue(engine.released)
    }

    @Test
    fun trackLabelsFollowTheServer() {
        val vm = playing()
        assertEquals(TrackOption(1, "English", null, "Dolby Digital+ 5.1"), vm.state.value.audio[0])
        assertEquals(
            TrackOption(2, "Commentary", "English", "Dolby Digital Stereo"),
            vm.state.value.audio[1],
        )
        assertEquals(TrackOption(3, "French", null, "SRT"), vm.state.value.subtitles[0])
        assertEquals(
            TrackOption(4, "English", null, "SRT", external = true),
            vm.state.value.subtitles[1],
        )
    }
}
