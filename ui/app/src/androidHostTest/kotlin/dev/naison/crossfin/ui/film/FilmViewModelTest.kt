package dev.naison.crossfin.ui.film

import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Film
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.MediaFacts
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.detail.WatchToast
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.show.FakeDetailsRepository
import dev.naison.crossfin.ui.show.credit
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import dev.naison.crossfin.ui.signin.SERVER
import dev.naison.crossfin.ui.starts
import dev.naison.crossfin.ui.testCoroutines
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

fun testFilm(
    watch: WatchState = WatchState(false, Duration.ZERO, null, null),
    media: MediaFacts? = MEDIA,
) =
    Film(
        id = "film",
        name = "L'Odyssée",
        year = 2026,
        officialRating = "12",
        runtime = 172.minutes,
        genres = listOf("Adventure"),
        overview = "Summary",
        watch = watch,
        primaryImage = null,
        backdropImage = null,
        logo = null,
        media = media,
        directors = listOf(credit("d1", CreditType.Director)),
        cast = listOf(credit("a1"), credit("a2")),
    )

val MEDIA = MediaFacts(3840, 1600, HdrFormat.Hdr10, "dts", "DTS-HD MA", "5.1")

@RunWith(RobolectricTestRunner::class)
class FilmViewModelTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
    private val details = FakeDetailsRepository()
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val opened = mutableListOf<Screen>()
    private var replaced: List<Screen>? = null

    private val vm = newViewModel {
        FilmViewModel(
            details,
            accounts,
            FakeImages,
            watchChanges,
            playerStops,
            "film",
            null,
            null,
            0,
            { opened += it },
            { replaced = it },
            {},
        )
    }

    private val state
        get() = vm.state.value

    private fun load(watch: WatchState) {
        details.filmAnswer.complete(Outcome.Success(testFilm(watch)))
        idle()
    }

    @Test
    fun loadingThenTheFilmInOneCall() {
        idle()
        assertNull(state.film)
        load(WatchState(false, Duration.ZERO, null, null))
        assertEquals("L'Odyssée", state.film?.name)
        assertEquals(listOf("4K", "HDR10", "DTS-HD MA 5.1"), state.film?.badges)
        assertEquals(listOf("Name d1"), state.film?.directors)
        assertEquals(listOf("film film"), details.calls)
    }

    @Test
    fun whatTheCardKnowsShowsWhileTheFilmLoadsAndItsButtonsWork() {
        val card =
            dev.naison.crossfin.ui
                .item("film", name = "L'Odyssée", position = 60.minutes)
                .copy(officialRating = "12")
        val vm = newViewModel {
            FilmViewModel(
                details,
                accounts,
                FakeImages,
                watchChanges,
                playerStops,
                "film",
                card,
                "Summary",
                watchChanges.count,
                { opened += it },
                { replaced = it },
                {},
            )
        }
        idle()
        // Board FiLoadKnown: everything but the badges, the director and the cast.
        val known = vm.state.value.film!!
        assertFalse(known.complete)
        assertEquals(
            listOf("L'Odyssée", "12", "Summary", "url:film"),
            listOf(known.name, known.rating, known.overview, known.backdrop),
        )
        assertTrue(known.inProgress)
        // Resume works before the film is there: nothing waits on the request.
        vm.resume()
        assertEquals(listOf("film" to 60.minutes), opened.starts())
        details.filmAnswer.complete(
            Outcome.Success(testFilm(WatchState(false, 60.minutes, null, null))),
        )
        idle()
        assertTrue(vm.state.value.film!!.complete)
        assertEquals(listOf("Name d1"), vm.state.value.film?.directors)
    }

    private fun preview(knownAt: Int = watchChanges.count): FilmViewModel {
        val card = dev.naison.crossfin.ui.item("film", name = "L'Odyssée", position = 60.minutes)
        return newViewModel {
            FilmViewModel(
                details,
                accounts,
                FakeImages,
                watchChanges,
                playerStops,
                "film",
                card,
                null,
                knownAt,
                { opened += it },
                { replaced = it },
                {},
            )
        }
            .also { idle() }
    }

    @Test
    fun aMarkMadeWhileTheFilmLoadsIsKeptOverItsAnswer() {
        val vm = preview()
        vm.toggleWatched()
        assertTrue(vm.state.value.film!!.watched)
        // The film's answer was asked before the mark, and comes while the mark is still being
        // sent.
        details.filmAnswer.complete(
            Outcome.Success(testFilm(WatchState(false, 60.minutes, null, null))),
        )
        idle()
        assertTrue(vm.state.value.film!!.complete)
        assertTrue(vm.state.value.film!!.watched)
        details.watchedAnswer.complete(Outcome.Success(Unit))
        idle()
        assertTrue(vm.state.value.film!!.watched)
    }

    @Test
    fun aCardFromBeforeAWatchChangeWaitsForTheFilmBeforeItsButtons() {
        val vm = preview(knownAt = watchChanges.count - 1)
        assertFalse(vm.state.value.film!!.watchKnown)
        vm.resume()
        vm.play()
        vm.toggleWatched()
        assertEquals(emptyList<Screen>(), opened)
        assertFalse(details.calls.any { it.startsWith("watched") })
        details.filmAnswer.complete(
            Outcome.Success(testFilm(WatchState(false, 70.minutes, null, null))),
        )
        idle()
        assertTrue(vm.state.value.film!!.watchKnown)
        vm.resume()
        assertEquals(listOf("film" to 70.minutes), opened.starts())
    }

    @Test
    fun backFromAShortPlaybackStartedBeforeTheFilmArrivedAsksItAgain() {
        val vm = preview()
        vm.resume()
        vm.onShown()
        val before = details.calls.count { it == "film film" }
        details.filmAnswer.complete(
            Outcome.Success(testFilm(WatchState(false, 60.minutes, null, null))),
        )
        idle()
        assertEquals(before + 1, details.calls.count { it == "film film" })
    }

    @Test
    fun inProgressResumesOrStartsOver() {
        load(WatchState(false, 60.minutes, null, null))
        assertTrue(state.film!!.inProgress)
        vm.resume()
        vm.startOver()
        assertEquals(listOf(("film" to 60.minutes), ("film" to Duration.ZERO)), opened.starts())
    }

    @Test
    fun watchedPlaysFromTheStart() {
        load(WatchState(true, Duration.ZERO, null, null))
        assertFalse(state.film!!.inProgress)
        vm.play()
        assertEquals(listOf(("film" to Duration.ZERO)), opened.starts())
    }

    @Test
    fun watchedWithAPositionResumesAndMarkAsWatchedClearsThePosition() {
        // The server keeps a resume position on a film marked watched (issue #42).
        load(WatchState(true, 60.minutes, null, null))
        assertTrue(state.film!!.inProgress)
        assertTrue(state.film!!.marksWatched)
        vm.resume()
        assertEquals(listOf("film" to 60.minutes), opened.starts())
        vm.toggleWatched()
        idle()
        assertEquals(Duration.ZERO, state.film!!.position)
        assertTrue(state.film!!.watched)
        assertFalse(state.film!!.marksWatched)
        assertEquals("watched film true", details.calls.last())
        // Refused: back to watched with its position.
        details.watchedAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(state.film!!.watched)
        assertEquals(60.minutes, state.film!!.position)
        assertEquals(WatchToast.CantMarkWatched, state.toast)
    }

    @Test
    fun markAsWatchedChangesTheButtonsAtOnce() {
        load(WatchState(false, 60.minutes, null, null))
        vm.toggleWatched()
        idle()
        assertTrue(state.film!!.watched)
        assertFalse(state.film!!.inProgress)
        details.watchedAnswer.complete(Outcome.Success(Unit))
        idle()
        assertTrue(state.film!!.watched)
        assertNull(state.toast)
        assertEquals("watched film true", details.calls.last())
    }

    @Test
    fun markAsUnwatchedFailsGoesBackWithAToast() {
        load(WatchState(true, Duration.ZERO, null, null))
        vm.toggleWatched()
        idle()
        assertFalse(state.film!!.watched)
        details.watchedAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(state.film!!.watched)
        assertEquals(WatchToast.CantMarkUnwatched, state.toast)
        vm.toastShown()
        assertNull(state.toast)
    }

    @Test
    fun serverUnreachableThenTryAgain() {
        details.filmAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(state.unreachable)
        details.filmAnswer = CompletableDeferred(Outcome.Success(testFilm()))
        vm.retry()
        idle()
        assertFalse(state.unreachable)
        assertEquals("L'Odyssée", state.film?.name)
    }

    @Test
    fun sessionEndedOpensThePasswordForm() {
        details.filmAnswer.complete(Outcome.Failure(DataError.Unauthorized))
        idle()
        assertEquals(
            listOf(
                Screen.Servers,
                Screen.Users(SERVER),
                Screen.Password(SERVER, "Alex", expired = true),
            ),
            replaced,
        )
    }

    @Test
    fun personOpensTheCastDetail() {
        load(WatchState(false, Duration.ZERO, null, null))
        vm.openPerson(state.film!!.cast[1])
        assertEquals(listOf(Screen.Person("a2", "Name a2", "url:a2")), opened)
    }

    @Test
    fun backFromThePlayerAsksAgainOnlyThen() {
        load(WatchState(false, 60.minutes, null, null))
        vm.onShown()
        idle()
        assertEquals(1, details.calls.size)
        vm.resume()
        details.filmAnswer =
            CompletableDeferred(
                Outcome.Success(testFilm(WatchState(false, 70.minutes, null, null))),
            )
        vm.onShown()
        idle()
        assertEquals(70.minutes, state.film?.position)
        vm.onShown()
        idle()
        assertEquals(2, details.calls.size)
    }

    @Test
    fun resolutionAndHdrBadges() {
        assertEquals(emptyList<String>(), qualityBadges(null))
        assertEquals(
            listOf("4K", "HDR10+"),
            qualityBadges(MediaFacts(3840, 2160, HdrFormat.Hdr10Plus, null, null, null)),
        )
        assertEquals(listOf("1080p"), qualityBadges(MediaFacts(1920, 800, null, null, null, null)))
        assertEquals(
            listOf("720p", "Dolby Vision"),
            qualityBadges(MediaFacts(1280, 720, HdrFormat.DolbyVision, null, null, null)),
        )
        assertEquals(
            listOf("SD", "HLG"),
            qualityBadges(MediaFacts(720, 576, HdrFormat.Hlg, null, null, null)),
        )
    }

    /**
     * Codec, profile and layout as ffprobe gives them to the server, and the badge (server labels,
     * v12.4).
     */
    @Test
    fun soundBadge() {
        val cases =
            listOf(
                Triple("dts", "DTS-HD MA", "5.1(side)") to "DTS-HD MA 5.1",
                Triple("dts", "DTS-HD MA + DTS:X", "7.1") to "DTS-HD MA + DTS:X 7.1",
                Triple("dts", "DTS", "5.1") to "DTS 5.1",
                Triple("dca", null, "5.1") to "DTS 5.1",
                Triple("truehd", "Dolby TrueHD + Dolby Atmos", "7.1") to
                    "Dolby TrueHD + Dolby Atmos 7.1",
                Triple("truehd", null, "7.1") to "TRUEHD 7.1",
                Triple("eac3", "Dolby Digital Plus + Dolby Atmos", "5.1(side)") to
                    "Dolby Digital Plus + Dolby Atmos 5.1",
                Triple("eac3", null, "5.1") to "Dolby Digital+ 5.1",
                Triple("ac3", null, "5.1(side)") to "Dolby Digital 5.1",
                Triple("aac", "LC", "stereo") to "AAC 2.0",
                Triple("aac", "HE-AAC", "5.1") to "HE-AAC 5.1",
                Triple("mp3", null, "mono") to "MP3 1.0",
                Triple("flac", null, "quad") to "FLAC 4.0",
                Triple("opus", null, null) to "OPUS",
                Triple(null, null, "stereo") to "2.0",
                Triple("aac", "LC", "hexagonal") to "AAC",
            )
        cases.forEach { (stream, badge) ->
            val (codec, profile, layout) = stream
            assertEquals(
                stream.toString(),
                listOf(badge),
                qualityBadges(MediaFacts(null, null, null, codec, profile, layout)),
            )
        }
    }

    @Test
    fun aChangeOnTheServerAsksTheFilmAgain() {
        load(WatchState(false, Duration.ZERO, null, null))
        details.filmAnswer = kotlinx.coroutines.CompletableDeferred()
        vm.refresh()
        idle()
        assertEquals("the film stays", "L'Odyssée", state.film?.name)
        // Stopped at 30 min on another device.
        load(WatchState(false, 30.minutes, null, null))
        assertTrue(state.film!!.inProgress)
        val before = state
        details.filmAnswer =
            kotlinx.coroutines.CompletableDeferred(Outcome.Failure(DataError.NotFound))
        vm.refresh()
        repeat(10) { idle() }
        assertEquals("a failure keeps it", before, state)
    }
}
