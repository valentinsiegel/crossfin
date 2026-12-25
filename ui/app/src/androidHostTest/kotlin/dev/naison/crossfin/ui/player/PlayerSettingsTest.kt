package dev.naison.crossfin.ui.player

import android.os.Looper
import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.AudioChoice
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
import dev.naison.crossfin.core.SubtitleChoice
import dev.naison.crossfin.core.SubtitleColour
import dev.naison.crossfin.core.SubtitleDelivery
import dev.naison.crossfin.core.SubtitlePosition
import dev.naison.crossfin.core.SubtitleSettings
import dev.naison.crossfin.core.SubtitleSize
import dev.naison.crossfin.core.TrackChoice
import dev.naison.crossfin.core.TrackOverride
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.testCoroutines
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.toJavaDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Player view model: the settings of Settings › Playback, Subtitles and Audio. */
@RunWith(RobolectricTestRunner::class)
class PlayerSettingsTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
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
        opening: PlayerOpening = OPENING,
    ): PlayerViewModel {
        settings.playback.value = playbackSettings
        val answer = playback.plan()
        val vm =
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
                    opening,
                    {},
                ) {
                    exits += it
                }
            }
        run()
        answer.complete(Outcome.Success(plan))
        playback.item("e6").complete(Outcome.Success(item))
        run()
        engine.ready()
        run()
        return vm
    }

    private fun segments(vararg segments: MediaSegment) =
        playerItem("e6").copy(segments = segments.toList())

    private val credits = MediaSegment(SegmentKind.Credits, 50.minutes, 55.minutes)

    private fun withNext() {
        playback.neighboursAnswer = Outcome.Success(Neighbours(null, neighbour("e7")))
    }

    private fun creditsDo(action: SegmentAction) =
        PlaybackSettings().let { it.copy(segments = it.segments + (SegmentKind.Credits to action)) }

    // Settings › Playback

    @Test
    fun resumeALittleEarlierMovesTheStartBack() {
        playing(playbackSettings = PlaybackSettings(resumeEarlier = 30.seconds))
        assertEquals(
            "prepare e6 ${9.minutes + 30.seconds} a=null s=null",
            playback.calls.first { it.startsWith("prepare") },
        )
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
        val vm =
            playing(
                segments(MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)),
                playbackSettings = PlaybackSettings(skipButtonTime = null),
            )
        engine.position = 11.minutes
        run(500.milliseconds)
        run(30.seconds)
        assertNotNull("no time limit", vm.state.value.skip)
        engine.position = 12.minutes
        run(500.milliseconds)
        assertEquals(0.5f, vm.skipFill.value, 0.01f)
        engine.position = 13.minutes
        run(500.milliseconds)
        assertNull(vm.state.value.skip)
    }

    @Test
    fun theSkipButtonTimeIsAlsoTheUpNextCardsTime() {
        withNext()
        val time = 30.seconds
        val intro = MediaSegment(SegmentKind.Intro, 11.minutes, 13.minutes)
        val vm =
            playing(
                segments(intro, credits),
                playbackSettings = PlaybackSettings(skipButtonTime = time),
            )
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
        val vm =
            playing(segments(credits), playbackSettings = PlaybackSettings(skipButtonTime = null))
        engine.position = 50.minutes
        run(500.milliseconds)
        run(30.seconds)
        assertEquals(0f, vm.upNextFill.value, 0f)
        engine.position = 52.minutes + 30.seconds
        run(500.milliseconds)
        assertEquals(0.5f, vm.upNextFill.value, 0.01f)
        assertTrue("the next episode waits for the end", playback.calls.none { it == "item e7" })
        engine.ended()
        run()
        assertEquals(
            "prepare e7 0s a=null s=null",
            playback.calls.last { it.startsWith("prepare") },
        )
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
        val vm =
            playing(segments(credits), playbackSettings = creditsDo(SegmentAction.SkipByItself))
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
        accounts.languagesAnswer =
            Outcome.Success(LanguageSettings(audio = "fre", subtitles = "eng"))
        val vm =
            playing(
                plan = plan("p1").copy(audioTracks = listOf(audio(1), audio(2, language = "fra"))),
            )
        assertEquals("p1 10m s=4", engine.opened.last())
        assertEquals(2, vm.state.value.audioIndex)
    }

    // The tracks chosen in the player, saved for the show or the film

    private val ofShow = OPENING.copy(showId = "show")

    @Test
    fun aTrackOtherThanTheOneOfTheSettingsIsSavedForTheShowAndThatOneRemovesIt() {
        val vm = playing(opening = ofShow)
        vm.chooseSubtitle(4)
        vm.chooseAudio(2)
        run()
        assertEquals(
            mapOf(
                "show" to
                    TrackOverride(
                        AudioChoice("eng", 2),
                        SubtitleChoice("eng", external = true, index = 4),
                    ),
            ),
            accounts.trackOverrides,
        )
        vm.chooseSubtitle(null)
        run()
        assertEquals(
            "the audio choice stays",
            mapOf("show" to TrackOverride(AudioChoice("eng", 2))),
            accounts.trackOverrides,
        )
        vm.chooseAudio(1)
        run()
        assertTrue(accounts.trackOverrides.isEmpty())
    }

    @Test
    fun subtitlesTurnedOffAreSavedToo() {
        accounts.languagesAnswer = Outcome.Success(LanguageSettings(subtitles = "eng"))
        val vm = playing(opening = ofShow)
        vm.chooseSubtitle(null)
        run()
        assertEquals(
            mapOf("show" to TrackOverride(subtitles = SubtitleChoice())),
            accounts.trackOverrides,
        )
    }

    @Test
    fun theNextEpisodeStartsWithTheTracksSavedForTheShow() {
        withNext()
        val vm = playing(opening = ofShow)
        vm.chooseSubtitle(4)
        vm.chooseAudio(2)
        val next = playback.plan()
        vm.next()
        run()
        // The next file lists the same tracks under other numbers.
        val nextPlan =
            plan("p2", itemId = "e7")
                .copy(
                    audioTracks = listOf(audio(11, language = "fre"), audio(12, language = "eng")),
                    audioIndex = 11,
                    subtitleTracks =
                        listOf(
                            subtitle(13, SubtitleDelivery.Embedded),
                            subtitle(
                                14,
                                SubtitleDelivery.External,
                                external = true,
                                language = "eng",
                            ),
                        ),
                )
        next.complete(Outcome.Success(nextPlan))
        run()
        assertEquals("p2 0s s=14", engine.opened.last())
        assertEquals(12, vm.state.value.audioIndex)
        assertEquals(
            "starting with the saved tracks saves nothing",
            TrackOverride(AudioChoice("eng", 2), SubtitleChoice("eng", external = true, index = 4)),
            accounts.trackOverrides["show"],
        )
    }

    @Test
    fun aFilmStartsWithItsOwnSavedTracksAndAnotherShowDoesNot() {
        accounts.trackOverrides["e6"] =
            TrackOverride(AudioChoice("eng", 2), SubtitleChoice("fre", index = 3))
        val vm = playing(opening = OPENING.copy(film = true))
        assertEquals("p1 10m s=3", engine.opened.last())
        assertEquals(2, vm.state.value.audioIndex)
        store.clear()
        playing(opening = OPENING.copy(showId = "other"))
        assertEquals("p1 10m s=null", engine.opened.last())
    }

    @Test
    fun aSavedTrackTheItemLacksLeavesTheOneOfTheSettings() {
        assertEquals(1, chosenAudio(tracks, AudioChoice("jpn", 2), preferred = 1))
        assertEquals(6, chosenSubtitle(tracks, SubtitleChoice("jpn", index = 3), preferred = 6))
        assertEquals(
            "a full track is not a forced one",
            6,
            chosenSubtitle(tracks, SubtitleChoice("fre", index = 5), preferred = 6),
        )
        assertNull("off stays off", chosenSubtitle(tracks, SubtitleChoice(), preferred = 6))
        assertEquals(
            "the separate file again",
            4,
            chosenSubtitle(
                tracks,
                SubtitleChoice("eng", external = true, index = 9),
                preferred = 6,
            ),
        )
        assertEquals(
            "either code of French",
            5,
            chosenSubtitle(tracks, SubtitleChoice("fra", forced = true, index = 9), preferred = 6),
        )
    }

    @Test
    fun thePlanWaitsForTheLanguagesAtMostASecond() {
        val languages = kotlinx.coroutines.CompletableDeferred<Outcome<LanguageSettings>>()
        accounts.languagesCall = languages
        settings.playback.value = PlaybackSettings()
        val answer = playback.plan()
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
        run()
        answer.complete(Outcome.Success(plan("p1", subtitleIndex = 3)))
        run(PlayerViewModel.LANGUAGES_WAIT)
        assertEquals("p1 10m s=3", engine.opened.last())
    }

    private val tracks =
        plan("p")
            .copy(
                subtitleTracks =
                    listOf(
                        subtitle(3, SubtitleDelivery.Embedded, language = "eng"),
                        subtitle(4, SubtitleDelivery.External, external = true, language = "eng"),
                        subtitle(5, SubtitleDelivery.Embedded, language = "fre")
                            .copy(isForced = true),
                        subtitle(6, SubtitleDelivery.Embedded, language = "ger"),
                    ),
                serverChoice = TrackChoice(1, 6),
            )

    @Test
    fun preferExternalSubtitlesPicksTheSeparateFileOrTheOneInTheVideo() {
        assertEquals(
            4,
            startSubtitle(tracks, LanguageSettings(subtitles = "eng"), preferExternal = true),
        )
        assertEquals(
            3,
            startSubtitle(tracks, LanguageSettings(subtitles = "eng"), preferExternal = false),
        )
    }

    @Test
    fun noneOrAMissingLanguageIsTheVideosDefaultOrForcedSubtitlesNotTheServersChoice() {
        val none = LanguageSettings(subtitles = null)
        assertNull(
            "the server's choice is not used",
            startSubtitle(tracks, none, preferExternal = true),
        )
        assertNull(
            startSubtitle(tracks, LanguageSettings(subtitles = "jpn"), preferExternal = true),
        )
        val flagged =
            tracks.copy(
                subtitleTracks =
                    tracks.subtitleTracks.map {
                        if (it.index == 3) it.copy(isDefault = true) else it
                    },
            )
        assertEquals(
            "the video's default subtitles, the separate file when preferred",
            4,
            startSubtitle(flagged, none, preferExternal = true),
        )
        assertEquals(3, startSubtitle(flagged, none, preferExternal = false))
        val french = tracks.copy(audioTracks = listOf(audio(1), audio(2, language = "fre")))
        assertEquals(
            "forced subtitles in the language of the audio",
            5,
            startSubtitle(french, LanguageSettings(audio = "fre"), preferExternal = true),
        )
        assertNull(startSubtitle(french, none, preferExternal = true))
        assertEquals(
            "the server's choice when the settings are not known",
            6,
            startSubtitle(tracks, null, preferExternal = true),
        )
        assertEquals(
            "a forced track only when there is no other",
            5,
            startSubtitle(tracks, LanguageSettings(subtitles = "fra"), preferExternal = true),
        )
    }

    @Test
    fun originalLanguageOrAMissingLanguageIsTheVideosDefaultTrack() {
        val plan =
            plan("p")
                .copy(
                    audioTracks =
                        listOf(audio(1), audio(2, language = "fre"), audio(3, language = "fre")),
                    serverChoice = TrackChoice(3, null),
                )
        assertEquals(1, startAudio(plan, LanguageSettings(audio = null)))
        assertEquals(
            "no track in that language",
            1,
            startAudio(plan, LanguageSettings(audio = "jpn")),
        )
        assertEquals(
            "the server's choice is not used",
            2,
            startAudio(plan, LanguageSettings(audio = "fre")),
        )
        assertEquals(
            "the server's choice when the settings are not known",
            3,
            startAudio(plan, null),
        )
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
