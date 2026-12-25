package dev.naison.crossfin.ui.player

import androidx.media3.common.MimeTypes
import androidx.media3.common.text.Cue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** How the engine finds the server's streams among Media3's tracks, and reads a subtitle file. */
@RunWith(RobolectricTestRunner::class)
class EngineTracksTest {
    private val english51 = EngineTrack("en", MimeTypes.AUDIO_E_AC3, 6, null)
    private val commentary = EngineTrack("en", MimeTypes.AUDIO_AC3, 2, "Commentary")
    private val french = EngineTrack("fr", MimeTypes.AUDIO_AC3, 6, null)

    @Test
    fun asManyTracksAsStreamsMatchByOrder() {
        assertEquals(1, matchTrack(1, 3, listOf(english51, commentary, french)) { false })
    }

    @Test
    fun aSkippedTrackMatchesOnLanguageCodecAndChannels() {
        // The server lists a DTS track Media3 could not read: the file shows one track fewer.
        val tracks = listOf(english51, french)
        assertEquals(
            1,
            matchTrack(2, 3, tracks) { it.matches("fre", MimeTypes.AUDIO_AC3, 6, null) },
        )
        assertEquals(
            0,
            matchTrack(0, 3, tracks) { it.matches("eng", MimeTypes.AUDIO_E_AC3, 6, null) },
        )
    }

    @Test
    fun theTitleTellsTwoTracksOfTheSameLanguageApart() {
        val tracks =
            listOf(english51, commentary, EngineTrack("en", MimeTypes.AUDIO_AC3, 2, "Director"))
        assertEquals(
            1,
            matchTrack(1, 4, tracks) { it.matches("eng", MimeTypes.AUDIO_AC3, 2, "Commentary") },
        )
    }

    @Test
    fun anAmbiguousOrMissingTrackIsNotGuessed() {
        val tracks = listOf(english51, EngineTrack("en", MimeTypes.AUDIO_E_AC3, 6, null))
        assertNull(matchTrack(0, 3, tracks) { it.matches("eng", MimeTypes.AUDIO_E_AC3, 6, null) })
        assertNull(matchTrack(0, 3, tracks) { it.matches("ger", null, null, null) })
        assertNull(matchTrack(-1, 2, tracks) { true })
    }

    @Test
    fun anAddedCaptionTrackIsSkipped() {
        // A TS file shows a CEA-608 track the server does not list.
        val tracks =
            listOf(
                EngineTrack(null, MimeTypes.APPLICATION_CEA608, null, null),
                EngineTrack("fr", MimeTypes.APPLICATION_SUBRIP, null, null),
            )
        assertEquals(
            1,
            matchTrack(0, 1, tracks) {
                it.matches("fre", MimeTypes.APPLICATION_SUBRIP, null, null)
            },
        )
    }

    @Test
    fun aSubtitleFileIsParsedAndItsCuesFoundAtATime() {
        val srt =
            "1\n00:00:01,000 --> 00:00:02,500\nHello\n\n2\n00:00:02,000 --> 00:00:04,000\nWorld\n"
                .toByteArray()
        val cues = parseSubtitles(srt, "srt")
        assertEquals(
            listOf<String>(),
            CueTimeline(cues).at(500_000).cues.map { it.text.toString() },
        )
        assertEquals(
            listOf("Hello"),
            CueTimeline(cues).at(1_000_000).cues.map { it.text.toString() },
        )
        assertEquals(
            listOf("Hello", "World"),
            CueTimeline(cues).at(2_200_000).cues.map { it.text.toString() },
        )
        assertEquals(
            listOf("World"),
            CueTimeline(cues).at(3_000_000).cues.map { it.text.toString() },
        )
        val shown = CueTimeline(cues).at(2_200_000)
        assertEquals(
            "the same cues until the first one ends",
            2_000_000L to 2_500_000L,
            shown.from to shown.until,
        )
        val vtt = "WEBVTT\n\n00:01.000 --> 00:02.000\nBonjour\n".toByteArray()
        assertEquals(
            listOf("Bonjour"),
            CueTimeline(parseSubtitles(vtt, "vtt")).at(1_500_000).cues.map { it.text.toString() },
        )
    }

    @Test
    fun cuesShownTogetherAtTheBottomAreStackedNotDrawnOverEachOther() {
        // A dialogue and the translation of a sign, at the same time.
        val srt =
            "1\n00:00:01,000 --> 00:00:03,000\nFalling objects\n\n2\n00:00:02,000 --> 00:00:04,000\nLet's go\n\n" +
                "3\n00:00:02,000 --> 00:00:04,000\n{\\an8}On top\n"
        val shown =
            stackCues(CueTimeline(parseSubtitles(srt.toByteArray(), "srt")).at(2_500_000).cues)
        assertEquals(
            listOf("On top", "Falling objects\nLet's go"),
            shown.map { it.text.toString() },
        )
        assertEquals(
            listOf("Alone"),
            stackCues(
                    CueTimeline(
                            parseSubtitles(
                                "1\n00:00:01,000 --> 00:00:02,000\nAlone\n".toByteArray(),
                                "srt",
                            ),
                        )
                        .at(1_500_000)
                        .cues,
                )
                .map { it.text.toString() },
        )
    }

    @Test
    fun webVttCuesWithNoLineAreAtTheBottomToo() {
        val vtt = "WEBVTT\n\n00:01.000 --> 00:03.000\nFirst\n\n00:02.000 --> 00:03.000\nSecond\n"
        val shown =
            stackCues(CueTimeline(parseSubtitles(vtt.toByteArray(), "vtt")).at(2_500_000).cues)
                .single()
        assertEquals(
            "the first one stays at the bottom, as Media3 places it",
            "Second\nFirst",
            shown.text.toString(),
        )
        assertEquals(Cue.DIMEN_UNSET, shown.line)
    }
}
