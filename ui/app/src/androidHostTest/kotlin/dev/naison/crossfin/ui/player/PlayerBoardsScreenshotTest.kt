package dev.naison.crossfin.ui.player

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.AudioTrack
import dev.naison.crossfin.core.ClockSetting
import dev.naison.crossfin.core.DisplaySettings
import dev.naison.crossfin.core.MediaSegment
import dev.naison.crossfin.core.PlayMethod
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.SegmentKind
import dev.naison.crossfin.core.SourceFacts
import dev.naison.crossfin.core.TranscodeReason
import dev.naison.crossfin.core.TranscodeReport
import dev.naison.crossfin.core.Trickplay
import dev.naison.crossfin.core.VideoFacts
import dev.naison.crossfin.ui.PersonEntry
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.IMAGE
import dev.naison.crossfin.ui.design.LocalDisplay
import dev.naison.crossfin.ui.design.capture
import dev.naison.crossfin.ui.design.registerActivity
import java.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** One screenshot per player board, the controls over black, with the boards' example texts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
open class PlayerBoardsScreenshotTest {
    @Test(timeout = TEST_TIMEOUT) fun plPlaying() = capture(PLAYING.copy(controls = false))

    @Test(timeout = TEST_TIMEOUT) fun plControls() = capture(PLAYING)

    @Test(timeout = TEST_TIMEOUT) fun playerPaused() = capture(PLAYING.copy(playing = false))

    @Test(timeout = TEST_TIMEOUT)
    fun plFocusSubs() = capture(PLAYING.copy(playing = false), focusMoves = 5)

    @Test(timeout = TEST_TIMEOUT) fun plFilm() = capture(FILM)

    @Test(timeout = TEST_TIMEOUT)
    fun plLoad2() = capture(PlayerUiState(title = PLAYING.title, backdrop = IMAGE))

    @Test(timeout = TEST_TIMEOUT)
    fun plBuffer() = capture(PLAYING.copy(controls = false, buffering = true))

    @Test(timeout = TEST_TIMEOUT)
    fun menuAudio() =
        capture(
            PLAYING.copy(
                menu = PlayerMenu.Audio,
                audio = listOf(TrackOption(1, "English", null, "Dolby Digital+ 5.1")),
                audioIndex = 1,
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun plAudioMany() =
        capture(
            FILM.copy(
                menu = PlayerMenu.Audio,
                audioIndex = 1,
                audio =
                    listOf(TrackOption(1, "English", null, "Dolby Digital+ 7.1")) +
                        listOf(
                                "Commentary by Dr. Cornel West, and Ken Wilber",
                                "Commentary by Todd McCarthy, John Powers, and David Thomson",
                                "Commentary by Carrie-Anne Moss, Zach Staenberg, and John Gaeta",
                                "Commentary by Don Davis with Music-Only Track",
                            )
                            .mapIndexed { i, name ->
                                TrackOption(i + 2, name, "English", "Dolby Digital Stereo")
                            },
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun menu1() = capture(PLAYING.copy(menu = PlayerMenu.Subtitles, subtitleIndex = 3))

    @Test(timeout = TEST_TIMEOUT)
    fun plSubsOff() = capture(PLAYING.copy(menu = PlayerMenu.Subtitles, subtitleIndex = null))

    @Test(timeout = TEST_TIMEOUT)
    fun plSubsLong() =
        capture(
            FILM.copy(
                menu = PlayerMenu.Subtitles,
                subtitleIndex = 16,
                subtitles = LANGUAGES.mapIndexed { i, name -> TrackOption(i, name, null, "SRT") },
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun plToastTrack() = capture(PLAYING.copy(failedTrack = PlayerMenu.Audio))

    @Test(timeout = TEST_TIMEOUT) fun plSegAll() = capture(PLAYING.copy(segments = ALL_SEGMENTS))

    @Test(timeout = TEST_TIMEOUT) fun scrubB() = capture(SCRUB.copy(scrub = Scrub(130, 1)))

    @Test(timeout = TEST_TIMEOUT) fun scrubBStart() = capture(SCRUB.copy(scrub = Scrub(1, 1)))

    @Test(timeout = TEST_TIMEOUT) fun scrubBEnd() = capture(SCRUB.copy(scrub = Scrub(334, 1)))

    @Test(timeout = TEST_TIMEOUT)
    fun scrubBNone() = capture(SCRUB.copy(trickplay = null, scrub = Scrub(130, 1)))

    @Test(timeout = TEST_TIMEOUT)
    fun playerChapters() = capture(PLAYING.copy(chapters = CHAPTERS), keys = listOf(DOWN))

    @Test(timeout = TEST_TIMEOUT)
    fun plChapNoImg() =
        capture(
            PLAYING.copy(chapters = CHAPTERS.map { it.copy(image = null) }),
            keys = listOf(DOWN),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun plChapSomeImg() =
        capture(
            PLAYING.copy(
                chapters =
                    CHAPTERS.mapIndexed { i, c ->
                        if (i == 11 || i == 12) c.copy(image = null) else c
                    },
            ),
            keys = listOf(DOWN),
        )

    @Test(timeout = TEST_TIMEOUT) fun plGuests() = capture(PLAYING, keys = List(2) { DOWN })

    @Test(timeout = TEST_TIMEOUT) fun plCast() = capture(PLAYING, keys = List(3) { DOWN })

    /** Not drawn: an item with chapters only, at the place they had before the other rows. */
    @Test(timeout = TEST_TIMEOUT)
    fun chaptersAlone() =
        capture(PLAYING.copy(guests = emptyList(), cast = emptyList()), keys = listOf(DOWN))

    /** Not drawn: an item with no chapters. The controls leave as on PlGuests. */
    @Test(timeout = TEST_TIMEOUT)
    fun guestsFirst() = capture(PLAYING.copy(chapters = emptyList()), keys = listOf(DOWN))

    /** Not drawn: nothing under the controls, so no arrow button. */
    @Test(timeout = TEST_TIMEOUT)
    fun noRows() =
        capture(
            PLAYING.copy(chapters = emptyList(), guests = emptyList(), cast = emptyList()),
            keys = listOf(DOWN),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun playerSkip() = capture(SKIP.copy(skip = SkipButton(SegmentKind.Intro)))

    @Test(timeout = TEST_TIMEOUT)
    fun plSkipRecap() = capture(SKIP.copy(skip = SkipButton(SegmentKind.Recap)))

    @Test(timeout = TEST_TIMEOUT)
    fun plSkipPreview() = capture(SKIP.copy(skip = SkipButton(SegmentKind.Preview)))

    @Test(timeout = TEST_TIMEOUT)
    fun plSkipCredits() = capture(SKIP.copy(skip = SkipButton(SegmentKind.Credits)))

    @Test(timeout = TEST_TIMEOUT)
    fun plSkipAd() = capture(SKIP.copy(skip = SkipButton(SegmentKind.Ad)))

    @Test(timeout = TEST_TIMEOUT) fun plMore2() = capture(PLAYING.copy(menu = PlayerMenu.Options))

    @Test(timeout = TEST_TIMEOUT) fun plSpeed() = capture(PLAYING.copy(menu = PlayerMenu.Speed))

    @Test(timeout = TEST_TIMEOUT)
    fun plQuality() = capture(PLAYING.copy(menu = PlayerMenu.Quality, sourceBitrate = 7_700_000))

    @Test(timeout = TEST_TIMEOUT)
    fun plStats() = capture(PLAYING.copy(controls = false, stats = PlaybackStats(STATS_PLAN, 1f)))

    @Test(timeout = TEST_TIMEOUT)
    fun plStatsRemux() =
        capture(
            PLAYING.copy(
                controls = false,
                stats =
                    PlaybackStats(
                        STATS_PLAN.copy(isTranscoded = true, method = PlayMethod.DirectStream),
                        1f,
                        TranscodeReport(
                            "hevc",
                            "eac3",
                            videoDirect = true,
                            audioDirect = true,
                            listOf(TranscodeReason.ContainerNotSupported),
                        ),
                    ),
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun plStatsStream() =
        capture(
            PLAYING.copy(
                controls = false,
                stats =
                    PlaybackStats(
                        STATS_PLAN.copy(isTranscoded = true, method = PlayMethod.Transcode),
                        1f,
                        TranscodeReport(
                            "hevc",
                            "aac",
                            videoDirect = true,
                            audioDirect = false,
                            listOf(TranscodeReason.AudioCodecNotSupported),
                        ),
                    ),
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun plStatsTranscode() =
        capture(
            PLAYING.copy(
                controls = false,
                stats =
                    PlaybackStats(
                        STATS_PLAN.copy(isTranscoded = true, method = PlayMethod.Transcode),
                        1f,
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
                            progress = 38.2,
                            frameRate = 61f,
                        ),
                    ),
            ),
        )

    /** Not drawn: PlStatsTranscode with the longest French reason. */
    @Test(timeout = TEST_TIMEOUT)
    fun plStatsTranscodeLongReason() =
        capture(
            PLAYING.copy(
                controls = false,
                stats =
                    PlaybackStats(
                        STATS_PLAN.copy(isTranscoded = true, method = PlayMethod.Transcode),
                        1f,
                        TranscodeReport(
                            "h264",
                            "aac",
                            videoDirect = false,
                            audioDirect = false,
                            listOf(
                                TranscodeReason.VideoRangeTypeNotSupported,
                                TranscodeReason.AudioSampleRateNotSupported,
                            ),
                            bitrate = 4_000_000,
                            audioChannels = 2,
                            progress = 38.2,
                            frameRate = 61f,
                        ),
                    ),
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun playerDelay() = capture(DELAY.copy(subtitleDelay = 750.milliseconds))

    @Test(timeout = TEST_TIMEOUT) fun plDelay0() = capture(DELAY)

    @Test(timeout = TEST_TIMEOUT)
    fun plDelayNeg() = capture(DELAY.copy(subtitleDelay = (-500).milliseconds))

    @Test(timeout = TEST_TIMEOUT)
    fun plDelayLoad() =
        capture(DELAY.copy(subtitleDelay = 750.milliseconds, subtitleLoading = true))

    /**
     * The line of PlSubsNoDelay, in the Subtitles menu of Menu1 (the board draws an older side
     * panel).
     */
    @Test(timeout = TEST_TIMEOUT)
    fun plSubsNoDelay() =
        capture(
            PLAYING.copy(
                menu = PlayerMenu.Subtitles,
                subtitles =
                    listOf(
                        TrackOption(2, "English", null, "SRT", external = true),
                        TrackOption(6, "French", null, "PGS"),
                    ),
                subtitleIndex = 6,
                delayLine = DelayLine.ImageSize,
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun plAudioLongFormat() =
        capture(
            PLAYING.copy(
                menu = PlayerMenu.Audio,
                audio =
                    listOf(
                        TrackOption(1, "English", null, "Dolby Digital Plus + Dolby Atmos 5.1.2"),
                    ),
            ),
        )

    /** Not drawn: a line wider than 820 px, whose name is cut and whose format is not. */
    @Test(timeout = TEST_TIMEOUT)
    fun plAudioLongName() =
        capture(
            PLAYING.copy(
                menu = PlayerMenu.Audio,
                audio =
                    listOf(
                        TrackOption(
                            1,
                            "Commentary by Carrie-Anne Moss, Zach Staenberg, and John Gaeta",
                            "English",
                            "Dolby Digital Plus + Dolby Atmos 5.1.2",
                        ),
                    ),
            ),
        )

    @Test(timeout = TEST_TIMEOUT) fun plEnd2a() = capture(SKIP.copy(upNext = UP_NEXT))

    @Test(timeout = TEST_TIMEOUT)
    fun plEndDismiss() = capture(SKIP.copy(upNext = UP_NEXT), keys = listOf(RIGHT))

    @Test(timeout = TEST_TIMEOUT)
    fun plEndNoAuto() = capture(SKIP.copy(upNext = UP_NEXT.copy(auto = false)))

    @Test(timeout = TEST_TIMEOUT)
    fun plEndNoAutoDismiss() =
        capture(SKIP.copy(upNext = UP_NEXT.copy(auto = false)), keys = listOf(RIGHT))

    @Test(timeout = TEST_TIMEOUT)
    fun endFullA() = capture(SKIP.copy(upNext = UP_NEXT.copy(full = true)))

    @Test(timeout = TEST_TIMEOUT)
    fun endFullADismiss() =
        capture(SKIP.copy(upNext = UP_NEXT.copy(full = true)), keys = listOf(RIGHT))

    @Test(timeout = TEST_TIMEOUT)
    fun plStill() =
        capture(
            SKIP.copy(
                stillWatching = StillWatching(UP_NEXT.episode, "Black Sails", IMAGE, 45.seconds),
            ),
        )

    @Test(timeout = TEST_TIMEOUT)
    fun plTitleLong() =
        capture(
            PLAYING.copy(
                title =
                    PlayerTitle(
                        "Hunger Games - La ballade du serpent et de l'oiseau chanteur · Version longue commentée par toute l’équipe du film, avec les scènes coupées",
                        "VI.",
                        1,
                        6,
                    ),
            ),
            clock = true,
        )

    @Test(timeout = TEST_TIMEOUT) fun plClock() = capture(PLAYING, clock = true)

    @get:Rule val test = TestName()

    private fun capture(
        state: PlayerUiState,
        focusMoves: Int = 0,
        keys: List<Int> = List(focusMoves) { RIGHT },
        clock: Boolean = false,
    ) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            val display =
                DisplaySettings(
                    clock = if (clock) ClockSetting.DuringPlayback else ClockSetting.WhileBrowsing,
                )
            scenario.onActivity {
                it.setContent {
                    Board {
                        CompositionLocalProvider(LocalDisplay provides display) {
                            PlayerScreen(
                                state,
                                object : PlayerActions {},
                                position = {
                                    if (state.episode) PLAYING_POSITION else FILM_POSITION
                                },
                                skipFill = { 0.4f },
                                upNextFill = { 0.4f },
                            )
                        }
                    }
                }
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            keys.forEach { code ->
                scenario.onActivity {
                    it.window.decorView.dispatchKeyEvent(
                        android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, code),
                    )
                }
                scenario.onActivity {
                    it.window.decorView.dispatchKeyEvent(
                        android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, code),
                    )
                }
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(300))
            }
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
            scenario.capture("${javaClass.simpleName}.${test.methodName}")
        }
    }

    companion object {
        val PLAYING_POSITION = 17.minutes + 20.seconds

        /** The file of PlStats. */
        val STATS_PLAN =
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
                            AudioTrack(
                                1,
                                "eng",
                                null,
                                "eac3",
                                null,
                                "5.1",
                                true,
                                null,
                                6,
                                640_000,
                                48_000,
                            ),
                        ),
                )
        val FILM_POSITION = 16.minutes + 47.seconds
        const val RIGHT = android.view.KeyEvent.KEYCODE_DPAD_RIGHT
        const val UP = android.view.KeyEvent.KEYCODE_DPAD_UP
        const val DOWN = android.view.KeyEvent.KEYCODE_DPAD_DOWN

        /** Board times: 55:45 drawn over 1728 px from 96 px. */
        private fun at(px: Int) = (55.minutes + 45.seconds) * ((px - 96) / 1728.0)

        /** The chapter marks of PlControls; the names of PlayerChapters for chapters 11 to 18. */
        val CHAPTERS =
            (listOf(96) +
                    listOf(
                        104,
                        139,
                        186,
                        201,
                        270,
                        348,
                        418,
                        467,
                        522,
                        624,
                        677,
                        765,
                        812,
                        914,
                        1030,
                        1135,
                        1217,
                        1341,
                        1361,
                        1432,
                        1542,
                        1644,
                        1682,
                        1715,
                        1752,
                        1774,
                    ))
                .mapIndexed { i, px ->
                    val names =
                        listOf(
                            "Pastor Lambrick goes to see Miranda",
                            "Anne talks to Eleanor about Max",
                            "Eleanor comes to John with a proposal",
                            "Miranda talks with Pastor Lambrick",
                            "Flint comes up with a new plan",
                            "Scott takes matters into his own hands",
                            "The tables turn when the slaves become free",
                            "Hamund confronts Rackham about the pearls",
                        )
                    ChapterOption(names.getOrNull(i - 10) ?: "Chapter ${i + 1}", at(px), IMAGE)
                }

        /** Intro and credits as PlControls draws them. */
        val SEGMENTS =
            listOf(
                MediaSegment(SegmentKind.Intro, at(140), at(191)),
                MediaSegment(SegmentKind.Credits, at(1773), at(1824)),
            )

        val ALL_SEGMENTS =
            listOf(
                MediaSegment(SegmentKind.Recap, at(96), at(140)),
                MediaSegment(SegmentKind.Ad, at(1030), at(1135)),
                MediaSegment(SegmentKind.Preview, at(1715), at(1773)),
            ) + SEGMENTS

        /** PlGuests. */
        val GUESTS =
            listOf(
                PersonEntry("p1", "Greta Lee", "Kai", IMAGE),
                PersonEntry("p2", "Rebecca Reid", "Nadia", IMAGE),
                PersonEntry("p3", "Jasmyn Rae", "Sister #1", IMAGE),
                PersonEntry("p4", "LeAire George", "Sister #2", IMAGE),
            )

        /** PlCast. */
        val CAST =
            listOf(
                PersonEntry("p5", "Zooey Deschanel", "Jessica", IMAGE),
                PersonEntry("p6", "Jake Johnson", "Nick", IMAGE),
                PersonEntry("p7", "Max Greenfield", "Schmidt", IMAGE),
                PersonEntry("p8", "Lamorne Morris", "Winston", IMAGE),
                PersonEntry("p9", "Hannah Simone", "Cece", IMAGE),
                PersonEntry("p10", "Damon Wayans, Jr.", "Coach", IMAGE),
            )

        val PLAYING =
            PlayerUiState(
                title = PlayerTitle("Black Sails", "VI.", 1, 6),
                loading = false,
                playing = true,
                controls = true,
                duration = 55.minutes + 45.seconds,
                audio = listOf(TrackOption(1, "English", null, "Dolby Digital+ 5.1")),
                audioIndex = 1,
                subtitles =
                    listOf(
                        TrackOption(2, "English", null, "SRT", external = true),
                        TrackOption(3, "French", null, "SRT", external = true),
                    ),
                episode = true,
                previous = neighbour("e5"),
                next = neighbour("e7"),
                segments = SEGMENTS,
                chapters = CHAPTERS,
                guests = GUESTS,
                cast = CAST,
            )

        /** ScrubB: pictures every 10 s, the playing position at 17:20. */
        val SCRUB =
            PLAYING.copy(
                trickplay =
                    Trickplay(
                        320,
                        180,
                        10,
                        10,
                        335,
                        10.seconds,
                        listOf(IMAGE, IMAGE, IMAGE, IMAGE),
                        Secret("a"),
                    ),
            )

        /** Nothing on screen but the button or the card. */
        val SKIP = PLAYING.copy(controls = false)

        val DELAY = PLAYING.copy(menu = PlayerMenu.SubtitleDelay, delayLine = DelayLine.Usable)

        val UP_NEXT =
            UpNext(
                neighbour("e7").copy(name = "VII."),
                "Black Sails",
                IMAGE,
                full = false,
                auto = true,
            )

        val FILM =
            PLAYING.copy(
                title = PlayerTitle("Matrix", year = 1999),
                playing = false,
                duration = 2.hours + 16.minutes + 18.seconds,
                episode = false,
                previous = null,
                next = null,
            )

        /** Board PlSubsLong: 44 tracks, French the 18th line with "Off". */
        val LANGUAGES =
            listOf(
                "Arabic",
                "Bulgarian",
                "Chinese",
                "Croatian",
                "Czech",
                "Danish",
                "Dutch (Belgium)",
                "English",
                "English (SDH)",
                "Spanish (Spain)",
                "Spanish (Latin America)",
                "Danish (Forced)",
                "Dutch",
                "Estonian",
                "Finnish",
                "French (Canada)",
                "French",
                "German",
                "Hebrew",
                "Hungarian",
                "Icelandic",
                "Indonesian",
                "Italian",
                "Japanese",
                "Korean",
                "Latvian",
                "Lithuanian",
                "Malay",
                "Norwegian",
                "Polish",
                "Portuguese",
                "Portuguese (Brazil)",
                "Romanian",
                "Russian",
                "Serbian",
                "Slovak",
                "Slovenian",
                "Swedish",
                "Tamil",
                "Telugu",
                "Thai",
                "Turkish",
                "Ukrainian",
                "Vietnamese",
            )
    }
}

/** The same boards in French, to check that no French text is cut. */
@Config(qualifiers = "fr-$TV_1080P")
class PlayerBoardsFrenchScreenshotTest : PlayerBoardsScreenshotTest()
