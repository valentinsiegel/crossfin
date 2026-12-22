package dev.naison.crossfin.ui.player

import android.os.Looper
import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.LanguageSettings
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.Neighbours
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.PictureFit
import dev.naison.crossfin.core.PlaybackPlan
import dev.naison.crossfin.core.PlaybackSettings
import dev.naison.crossfin.core.PlayerItem
import dev.naison.crossfin.core.SegmentAction
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SubtitleColour
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitlePosition
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.SubtitleSize
import dev.naison.crossfin.core.TrackChoice
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.settings.FakeSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration

/** Player view model: the settings of Settings › Playback, Subtitles and Audio. */
@RunWith(RobolectricTestRunner::class)
class PlayerSettingsTest {
    private val playback = FakePlayback()
    private val engine = FakeEngine()
    private val accounts = playerAccounts()
    private val settings = FakeSettings()
    private val exits = mutableListOf<PlayerExit>()
    private val store = ViewModelStore()

    private fun run(time: Duration = Duration.ZERO) {
        shadowOf(Looper.getMainLooper()).idle()
        if (time > Duration.ZERO) shadowOf(Looper.getMainLooper()).idleFor(time.toJavaDuration())
    }

    /** Plays e6 (plan p1, direct play) from 10 minutes with [playbackSettings]. */
    private fun playing(
        item: PlayerItem = playerItem("e6"),
        plan: PlaybackPlan = plan("p1"),
        playbackSettings: PlaybackSettings = PlaybackSettings(),
    ): PlayerViewModel {
        settings.playback.value = playbackSettings
        val answer = playback.plan()
        val vm = newViewModel(store) { PlayerViewModel(playback, accounts, settings, FakeImages, engine, "e6", 10.minutes, OPENING, {}) { exits += it } }
        run()
        answer.complete(Outcome.Success(plan))
        playback.item("e6").complete(Outcome.Success(item))
        run()
        engine.ready()
        run()
        return vm
    }

    private fun segments(vararg segments: MediaSegment) = playerItem("e6").copy(segments = segments.toList())

    private val credits = MediaSegment(SegmentKind.Credits, 50.minutes, 55.minutes)

    private fun withNext() {
        playback.neighboursAnswer = Outcome.Success(Neighbours(null, neighbour("e7")))
    }

    private fun creditsDo(action: SegmentAction) = PlaybackSettings().let { it.copy(segments = it.segments + (SegmentKind.Credits to action)) }

    // Settings › Playback

    @Test
    fun resumeALittleEarlierMovesTheStartBack() {
        playing(playbackSettings = PlaybackSettings(resumeEarlier = 30.seconds))
        assertEquals("prepare e6 ${9.minutes + 30.seconds} a=null s=null", playback.calls.first { it.startsWith("prepare") })
        assertEquals("p1 ${9.minutes + 30.seconds} s=null", engine.opened.last())
    }

    @Test
    fun videoQualityIsTheQualityThePlayerStartsWith() {
        val vm = playing(playbackSettings = PlaybackSettings(maxBitrate = 10_000_000))
        assertEquals(listOf(10_000_000), playback.bitrates)
        assertEquals(10_000_000, vm.state.value.quality)
    }

    @Test
    fun jumpLengthMovesTheJumpsAndNamesTheButtons() {
        val vm = playing(playbackSettings = PlaybackSettings(jumpLength = 30.seconds))
        assertEquals(30.seconds, vm.state.value.jump)
        vm.jumpForward()
        assertEquals(10.minutes + 30.seconds, engine.position)
        vm.jumpBack()
        assertEquals(10.minutes, engine.position)
    }

    @Test
    fun pictureFitAndTheSubtitleLookGoToTheScreen() {
        settings.subtitles.value = SubtitleSettings(colour = SubtitleColour.Yellow)
        val vm = playing(playbackSettings = PlaybackSettings(pictureFit = PictureFit.AutoCrop))
        assertEquals(PictureFit.AutoCrop, vm.state.value.fit)
        assertEquals(SubtitleColour.Yellow, vm.state.value.subtitleLook.colour)
    }

    @Test
    fun aChangedSettingAppliesToTheNextEpisode() {
        withNext()
        val vm = playing()
        settings.playback.value = PlaybackSettings(jumpLength = 5.seconds)
        assertEquals(10.seconds, vm.state.value.jump)
        vm.next()
        run()
        assertEquals(5.seconds, vm.state.value.jump)
    }

    @Test
    fun skipButtonUntilTheSegmentEndsFollowsThePosition() {
        val vm = playing(segments(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)), playbackSettings = PlaybackSettings(skipButtonTime = null))
        engine.position = 11.minutes
        run(500.milliseconds)
        run(30.seconds)
        assertNotNull("no time limit", vm.state.value.skip)
        engine.position = 12.minutes
        run(500.milliseconds)
        assertEquals(0.5f, vm.state.value.skip?.fill ?: 0f, 0.01f)
        engine.position = 13.minutes
        run(500.milliseconds)
        assertNull(vm.state.value.skip)
    }

    @Test
    fun theSkipButtonTimeIsAlsoTheUpNextCardsTime() {
        withNext()
        val time = 30.seconds
        val intro = MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)
        val vm = playing(segments(intro, credits), playbackSettings = PlaybackSettings(skipButtonTime = time))
        engine.position = 11.minutes
        run(500.milliseconds)
        run(time - 1.seconds)
        assertNotNull(vm.state.value.skip)
        run(1.seconds)
        assertNull(vm.state.value.skip)
        engine.position = 50.minutes
        run(500.milliseconds)
        run(time - 1.seconds)
        assertTrue("the card is still there", playback.calls.none { it == "item e7" })
        assertNotNull(vm.state.value.upNext)
        run(1.seconds)
        assertEquals("item e7", playback.calls.last { it.startsWith("item") })
    }

    @Test
    fun upNextUntilTheEpisodeEndsStaysAndPlaysTheNextAtTheEnd() {
        withNext()
        val vm = playing(segments(credits), playbackSettings = PlaybackSettings(skipButtonTime = null))
        engine.position = 50.minutes
        run(500.milliseconds)
        run(30.seconds)
        assertEquals(0f, vm.state.value.upNext?.fill)
        engine.position = 52.minutes + 30.seconds
        run(500.milliseconds)
        assertEquals(0.5f, vm.state.value.upNext?.fill ?: 0f, 0.01f)
        assertTrue("the next episode waits for the end", playback.calls.none { it == "item e7" })
        engine.ended()
        run()
        assertEquals("prepare e7 0s a=null s=null", playback.calls.last { it.startsWith("prepare") })
    }

    @Test
    fun upNextUntilTheEpisodeEndsGivesTheFullCardTheDefaultTime() {
        withNext()
        val vm = playing(playbackSettings = PlaybackSettings(skipButtonTime = null))
        engine.ended()
        run()
        assertEquals(true, vm.state.value.upNext?.full)
        run(PlaybackSettings().skipButtonTime!!)
        assertEquals("item e7", playback.calls.last { it.startsWith("item") })
    }

    @Test
    fun creditsSkippedByThemselvesBeforeANextEpisodeThenTheFullCard() {
        withNext()
        val vm = playing(segments(credits), playbackSettings = creditsDo(SegmentAction.SkipByItself))
        engine.position = 50.minutes
        run(500.milliseconds)
        assertEquals(55.minutes, engine.position)
        assertNull("no small card", vm.state.value.upNext)
        engine.ended()
        run()
        assertEquals(true, vm.state.value.upNext?.full)
    }

    @Test
    fun creditsOnDoNothingBeforeANextEpisodeShowNothing() {
        withNext()
        val vm = playing(segments(credits), playbackSettings = creditsDo(SegmentAction.DoNothing))
        engine.position = 50.minutes
        run(500.milliseconds)
        assertNull(vm.state.value.upNext)
        assertNull(vm.state.value.skip)
        assertEquals(50.minutes, engine.position)
        engine.ended()
        run()
        assertEquals(true, vm.state.value.upNext?.full)
    }

    @Test
    fun creditsWithASkipButtonBeforeANextEpisodeShowTheCardInstead() {
        withNext()
        val vm = playing(segments(credits))
        engine.position = 50.minutes
        run(500.milliseconds)
        assertNotNull(vm.state.value.upNext)
        assertNull(vm.state.value.skip)
    }

    @Test
    fun stillWatchingNeverDoesNotAsk() {
        withNext()
        val vm = playing(playbackSettings = PlaybackSettings(stillWatchingAfter = null))
        repeat(4) { i ->
            val answer = playback.plan()
            engine.ended()
            run()
            run(10.seconds)
            answer.complete(Outcome.Success(plan("p${i + 2}", itemId = "e7")))
            playback.item("e7").complete(Outcome.Success(playerItem("e7")))
            run()
            engine.ready()
            run()
        }
        engine.ended()
        run()
        assertNull(vm.state.value.stillWatching)
        assertNotNull(vm.state.value.upNext)
    }

    // Settings › Subtitles and Audio: the starting tracks

    @Test
    fun thePreferredLanguagesChooseTheStartingTracks() {
        accounts.languagesAnswer = Outcome.Success(LanguageSettings(audio = "fre", subtitles = "eng"))
        val vm = playing(plan = plan("p1").copy(audioTracks = listOf(audio(1), audio(2, language = "fra"))))
        assertEquals("p1 10m s=4", engine.opened.last())
        assertEquals(2, vm.state.value.audioIndex)
    }

    @Test
    fun withoutKeepMyChoiceTheNextEpisodeStartsWithThePreferredLanguages() {
        withNext()
        accounts.languagesAnswer = Outcome.Success(LanguageSettings(subtitles = "fre", keepSubtitles = false))
        val vm = playing()
        vm.chooseSubtitle(4)
        val next = playback.plan()
        vm.next()
        run()
        next.complete(Outcome.Success(plan("p2", itemId = "e7")))
        run()
        assertEquals("p2 0s s=3", engine.opened.last())
    }

    @Test
    fun thePlanWaitsForTheLanguagesAtMostASecond() {
        val languages = kotlinx.coroutines.CompletableDeferred<Outcome<LanguageSettings>>()
        accounts.languagesCall = languages
        settings.playback.value = PlaybackSettings()
        val answer = playback.plan()
        newViewModel(store) { PlayerViewModel(playback, accounts, settings, FakeImages, engine, "e6", 10.minutes, OPENING, {}) { exits += it } }
        run()
        answer.complete(Outcome.Success(plan("p1")))
        run()
        assertTrue("the plan waits for the languages", engine.opened.isEmpty())
        languages.complete(Outcome.Success(LanguageSettings(subtitles = "eng")))
        run()
        assertEquals("p1 10m s=4", engine.opened.last())
    }

    @Test
    fun withoutTheLanguagesAfterASecondTheItemStartsWithTheServersChoice() {
        accounts.languagesCall = kotlinx.coroutines.CompletableDeferred()
        settings.playback.value = PlaybackSettings()
        val answer = playback.plan()
        newViewModel(store) { PlayerViewModel(playback, accounts, settings, FakeImages, engine, "e6", 10.minutes, OPENING, {}) { exits += it } }
        run()
        answer.complete(Outcome.Success(plan("p1", subtitleIndex = 3)))
        run(PlayerViewModel.LANGUAGES_WAIT)
        assertEquals("p1 10m s=3", engine.opened.last())
    }

    @Test
    fun unknownLanguagesKeepMyChoiceForTheNextEpisode() {
        withNext()
        val vm = playing()
        vm.chooseSubtitle(4)
        val next = playback.plan()
        vm.next()
        run()
        next.complete(Outcome.Success(plan("p2", itemId = "e7")))
        run()
        assertEquals("p2 0s s=4", engine.opened.last())
    }

    private val tracks = plan("p").copy(
        subtitleTracks = listOf(
            subtitle(3, SubtitleDelivery.Embedded, language = "eng"),
            subtitle(4, SubtitleDelivery.External, external = true, language = "eng"),
            subtitle(5, SubtitleDelivery.Embedded, language = "fre").copy(isForced = true),
            subtitle(6, SubtitleDelivery.Embedded, language = "ger"),
        ),
        serverChoice = TrackChoice(1, 6),
    )

    @Test
    fun preferExternalSubtitlesPicksTheSeparateFileOrTheOneInTheVideo() {
        assertEquals(4, startSubtitle(tracks, LanguageSettings(subtitles = "eng"), preferExternal = true))
        assertEquals(3, startSubtitle(tracks, LanguageSettings(subtitles = "eng"), preferExternal = false))
    }

    @Test
    fun noneIsNoSubtitlesAndAnUnknownOrMissingLanguageIsTheServersChoice() {
        assertEquals("None keeps the server's forced or default subtitles", 6, startSubtitle(tracks, LanguageSettings(subtitles = null), preferExternal = true))
        assertNull(startSubtitle(tracks.copy(serverChoice = TrackChoice(1, null)), LanguageSettings(subtitles = null), preferExternal = true))
        assertEquals(6, startSubtitle(tracks, null, preferExternal = true))
        assertEquals(6, startSubtitle(tracks, LanguageSettings(subtitles = "jpn"), preferExternal = true))
        assertEquals("a forced track only when there is no other", 5, startSubtitle(tracks, LanguageSettings(subtitles = "fra"), preferExternal = true))
    }

    @Test
    fun originalLanguageIsTheVideosDefaultTrack() {
        val plan = plan("p").copy(audioTracks = listOf(audio(1), audio(2, language = "fre")), serverChoice = TrackChoice(2, null))
        assertEquals(1, startAudio(plan, LanguageSettings(audio = null)))
        assertEquals(2, startAudio(plan, null))
        assertEquals("no track in that language", 2, startAudio(plan, LanguageSettings(audio = "jpn")))
    }

    @Test
    fun theSubtitleLookTableGivesTheDrawnValues() {
        assertEquals(40, subtitleTextSize(SubtitleSettings().size))
        assertEquals(listOf(32, 40, 50, 62), SubtitleSize.entries.map(::subtitleTextSize))
        assertEquals(92, subtitleBottom(SubtitleSettings().position))
        assertEquals(listOf(92, 184, 276), SubtitlePosition.entries.map(::subtitleBottom))
        assertFalse(subtitleBackground(SubtitleSettings().background).alpha > 0f)
    }
}
