package dev.naison.crossfin.ui.show

import android.os.Looper
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Season
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.detail.WatchToast
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.player.PlayerStops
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
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class ShowViewModelTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)

    /** Season n: episode 1 watched, 2 in progress, 3 and 4 not watched. */
    private fun season(n: Int) =
        listOf(ep(n, 1, watched = true), ep(n, 2, position = 9.minutes), ep(n, 3), ep(n, 4))

    /** Answers waiting for the test, by season id; a season without one answers at once. */
    private val waiting = mutableMapOf<String, CompletableDeferred<Outcome<List<Episode>>>>()

    private val details =
        FakeDetailsRepository().apply {
            episodesAnswer = { id ->
                waiting.remove(id)?.await() ?: Outcome.Success(season(id.removePrefix("s").toInt()))
            }
        }
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val opened = mutableListOf<Screen>()
    private var replaced: List<Screen>? = null

    private fun vm(episodeId: String? = null, seasonId: String? = null, seasonNumber: Int? = null) =
        newViewModel {
            ShowViewModel(
                details,
                accounts,
                FakeImages,
                watchChanges,
                playerStops,
                "show",
                episodeId,
                seasonId,
                seasonNumber,
                null,
                true,
                { opened += it },
                { replaced = it },
                { opened += Screen.Home(ACCOUNT) },
            )
        }

    @Test
    fun specialsAreNotCountedInTheSeasons() {
        val vm = vm()
        val show = testShow(ep(1, 1))
        details.showAnswer.complete(
            Outcome.Success(
                show.copy(seasons = listOf(Season("s0", "Specials", 0, watch())) + show.seasons),
            ),
        )
        idle()
        assertEquals(2, vm.state.value.show?.seasonCount)
        assertEquals("Specials", vm.state.value.seasons.first().name)
    }

    @Test
    fun aShowWithSpecialsOnlyHasNoCount() {
        val vm = vm()
        details.showAnswer.complete(
            Outcome.Success(
                testShow(null).copy(seasons = listOf(Season("s0", "Specials", 0, watch()))),
            ),
        )
        idle()
        assertEquals(0, vm.state.value.show?.seasonCount)
    }

    @Test
    fun whatTheCardKnowsShowsWhileTheShowLoads() {
        val card =
            dev.naison.crossfin.ui
                .item("show", ItemKind.Show, name = "New Girl")
                .copy(year = 2011, endYear = 2018, officialRating = "TV-14")
        val vm = newViewModel {
            ShowViewModel(
                details,
                accounts,
                FakeImages,
                watchChanges,
                playerStops,
                "show",
                null,
                null,
                null,
                card,
                true,
                { opened += it },
                { replaced = it },
                {},
            )
        }
        idle()
        // Board SdLoadKnown.
        assertNull(vm.state.value.show)
        assertEquals(
            ShowFacts("New Girl", null, "url:show", 2011, 2018, 0, null, "TV-14"),
            vm.state.value.known,
        )
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals("New Girl", vm.state.value.show?.name)
    }

    @Test
    fun withoutItsSeasonIdAnEpisodeCardOpensTheSeasonOfItsNumber() {
        val vm = vm(episodeId = "s1e3", seasonNumber = 1)
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e3", vm.state.value.current?.id)
    }

    @Test
    fun theTitleKeepsItsPlaceholderWhenTheOpenerDoesNotKnowTheLogo() {
        val card = dev.naison.crossfin.ui.item("show", ItemKind.Show, name = "New Girl")
        fun known(item: dev.naison.crossfin.core.Item, logoKnown: Boolean) = newViewModel {
            ShowViewModel(
                details,
                accounts,
                FakeImages,
                watchChanges,
                playerStops,
                "show",
                null,
                null,
                null,
                item,
                logoKnown,
                {},
                {},
                {},
            )
        }
            .state
            .value
            .titleKnown
        assertTrue(known(card, logoKnown = true))
        assertFalse(known(card, logoKnown = false))
        assertFalse(known(card.copy(name = ""), logoKnown = true))
    }

    @Test
    fun backFromThePlayerClearsTheErrorOfASeasonThatLoadsThen() {
        val failing = wait("s2")
        val vm = vm()
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        failing.complete(Outcome.Failure(DataError.Unexpected))
        idle()
        assertTrue(vm.state.value.seasonFailed)
        vm.play(vm.state.value.current!!)
        vm.onShown()
        idle()
        assertFalse(vm.state.value.seasonFailed)
        assertEquals("s2e1", vm.ids?.first())
    }

    @Test
    fun aMarkMadeWhileTheSeasonIsAskedAgainIsKept() {
        val vm = loaded(ep(2, 3))
        vm.play(vm.state.value.current!!)
        val again = wait("s2")
        vm.onShown()
        idle()
        vm.apply(vm.state.value.episodes!!.last(), EpisodeAction.MarkWatched)
        again.complete(Outcome.Success(season(2)))
        idle()
        assertTrue(vm.state.value.episodes!!.last().watched)
    }

    @Test
    fun backFromThePlayerShowsWhereItStoppedAtOnceAndAfterAFailedRefresh() {
        val vm = loaded(ep(2, 3))
        vm.play(vm.state.value.current!!)
        // The player went on to the next episode and stopped there.
        playerStops.send("s2e4", 7.minutes) {}
        details.showAnswer = CompletableDeferred(Outcome.Failure(DataError.Unreachable))
        details.episodesAnswer = { Outcome.Failure(DataError.Unreachable) }
        vm.onShown()
        assertEquals(7.minutes, vm.state.value.episodes!!.last().position)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(10))
        // The load, then three tries.
        assertEquals(4, details.calls.count { it == "show show" })
        vm.play(vm.state.value.episodes!!.last())
        assertEquals("s2e4" to 7.minutes, opened.starts().last())
    }

    @Test
    fun anEpisodeCardOpensTheShowOnItsSeasonAndCard() {
        // OK on an episode in Search or on a cast page (HandNew14): its season selected, focus and
        // header on it.
        val vm = vm(episodeId = "s1e3", seasonId = "s1")
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e3", vm.state.value.rowFocus)
        assertEquals("s1e3", vm.state.value.current?.id)
        vm.play(vm.state.value.current!!)
        assertEquals(listOf("s1e3" to kotlin.time.Duration.ZERO), opened.starts())
    }

    private fun loaded(start: Episode?, seasons: Int = 2): ShowViewModel {
        val vm = vm()
        details.showAnswer.complete(Outcome.Success(testShow(start, seasons)))
        idle()
        return vm
    }

    private fun wait(seasonId: String) =
        CompletableDeferred<Outcome<List<Episode>>>().also { waiting[seasonId] = it }

    private val ShowViewModel.ids
        get() = state.value.episodes?.map { it.id }

    @Test
    fun loadingUntilTheShowAnswers() {
        val vm = vm()
        idle()
        assertNull(vm.state.value.show)
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals("New Girl", vm.state.value.show?.name)
    }

    @Test
    fun theHeaderShowsBeforeTheEpisodes() {
        val episodes = wait("s2")
        val vm = vm()
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals("s2e3", vm.state.value.current?.id)
        assertNull(vm.state.value.episodes)
        episodes.complete(Outcome.Success(season(2)))
        idle()
        assertEquals(4, vm.state.value.episodes?.size)
    }

    @Test
    fun opensOnTheStartEpisodeInItsSeason() {
        val vm = loaded(ep(2, 3))
        val state = vm.state.value
        assertEquals(1, state.season)
        assertEquals("s2e3", state.current?.id)
        assertEquals("s2e3", state.rowFocus)
        // The row starts one card before it (board Detail).
        assertEquals(1, state.rowStart)
        assertEquals(listOf("show show", "episodes s2"), details.calls)
        assertEquals(listOf("Season 1", "Season 2"), state.seasons.map { it.name })
        assertEquals(listOf("a1", "a2"), state.cast.map { it.personId })
    }

    @Test
    fun opensOnTheFirstEpisodeAtTheStartOfTheRow() {
        val state = loaded(ep(1, 1)).state.value
        assertEquals(0, state.season)
        assertEquals("s1e1", state.current?.id)
        assertEquals(0, state.rowStart)
    }

    @Test
    fun anEpisodeGivenToTheScreenWinsAndItsSeasonLoadsAtOnce() {
        val vm = vm(episodeId = "s1e4", seasonId = "s1")
        idle()
        // The episodes are asked with the show, not after it.
        assertEquals(listOf("episodes s1", "show show"), details.calls.sorted())
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e4", vm.state.value.current?.id)
        assertEquals(2, details.calls.size)
    }

    @Test
    fun noStartEpisodeGoesToTheFirstCardOfTheFirstSeason() {
        val state = loaded(null).state.value
        assertNull(state.current)
        assertEquals(0, state.season)
        assertEquals("s1e1", state.rowFocus)
    }

    @Test
    fun noSeasonAtAllShowsNoEpisode() {
        val state = loaded(null, seasons = 0).state.value
        assertEquals(emptyList<EpisodeEntry>(), state.episodes)
        assertNull(state.rowFocus)
        assertEquals(listOf("show show"), details.calls)
    }

    @Test
    fun theHeaderFollowsTheFocusAndStaysWhenASeasonOpens() {
        val vm = loaded(ep(2, 3))
        vm.focusEpisode(vm.state.value.episodes!![3])
        assertEquals("s2e4", vm.state.value.current?.id)
        vm.openSeason(0)
        idle()
        assertEquals("s2e4", vm.state.value.current?.id)
        assertEquals("s1e1", vm.ids?.first())
    }

    @Test
    fun aSeasonOpensAtItsFirstUnwatchedEpisodeAndIsNotAskedTwice() {
        val vm = loaded(ep(2, 3))
        vm.openSeason(0)
        idle()
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e2", vm.state.value.rowFocus)
        assertEquals(1, vm.state.value.rowStart)
        vm.openSeason(1)
        vm.openSeason(0)
        idle()
        assertEquals(listOf("show show", "episodes s2", "episodes s1"), details.calls)
    }

    @Test
    fun aSeasonThatFailsStaysSelectedWithTryAgain() {
        val vm = loaded(ep(2, 3))
        val failing = wait("s1")
        vm.openSeason(0)
        idle()
        assertEquals(0, vm.state.value.season)
        assertNull(vm.state.value.episodes)
        failing.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        // Board SdEpisodesErr: the screen stays, the season stays selected, no card.
        assertFalse(vm.state.value.unreachable)
        assertTrue(vm.state.value.seasonFailed)
        assertEquals(0, vm.state.value.season)
        assertEquals(emptyList<String>(), vm.ids)
        // The other seasons stay reachable, from the cache.
        vm.openSeason(1)
        assertFalse(vm.state.value.seasonFailed)
        assertEquals("s2e1", vm.ids?.first())
        // "Try again" asks the season again.
        val again = wait("s1")
        vm.openSeason(0)
        again.complete(Outcome.Failure(DataError.Unexpected))
        idle()
        assertTrue(vm.state.value.seasonFailed)
        vm.retrySeason()
        idle()
        assertFalse(vm.state.value.seasonFailed)
        assertEquals("s1e1", vm.ids?.first())
        assertEquals(3, details.calls.count { it == "episodes s1" })
    }

    @Test
    fun aLateAnswerForASeasonLeftIsIgnored() {
        val vm = loaded(ep(2, 3))
        val late = wait("s1")
        vm.openSeason(0)
        vm.openSeason(1) // back to the season already loaded, while season 1 loads
        late.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertEquals(1, vm.state.value.season)
        assertEquals("s2e1", vm.ids?.first())
        // A late success is kept for later but not shown.
        val second = wait("s1")
        vm.openSeason(0)
        vm.openSeason(1)
        second.complete(Outcome.Success(season(1)))
        idle()
        assertEquals("s2e1", vm.ids?.first())
    }

    @Test
    fun theOpeningSeasonThatFailsKeepsTheScreen() {
        details.episodesAnswer = { Outcome.Failure(DataError.Unreachable) }
        val vm = loaded(ep(1, 2))
        assertFalse(vm.state.value.unreachable)
        assertEquals(emptyList<EpisodeEntry>(), vm.state.value.episodes)
        assertEquals("s1e2", vm.state.value.current?.id)
    }

    @Test
    fun okPlaysAndAnEpisodeInProgressResumes() {
        val vm = loaded(ep(2, 3))
        val (watched, inProgress, new) = vm.state.value.episodes!!
        vm.play(inProgress)
        vm.play(new)
        vm.play(watched)
        assertEquals(
            listOf(("s2e2" to 9.minutes), ("s2e3" to Duration.ZERO), ("s2e1" to Duration.ZERO)),
            opened.starts(),
        )
    }

    @Test
    fun holdOkWindowActions() {
        val vm = loaded(ep(2, 3))
        val inProgress = vm.state.value.episodes!![1]
        vm.hold(inProgress)
        assertEquals(inProgress, vm.state.value.holding)
        vm.apply(inProgress, EpisodeAction.Resume)
        assertNull(vm.state.value.holding)
        vm.apply(inProgress, EpisodeAction.StartOver)
        vm.hold(inProgress)
        vm.closeWindow()
        assertNull(vm.state.value.holding)
        assertEquals(listOf(("s2e2" to 9.minutes), ("s2e2" to Duration.ZERO)), opened.starts())
    }

    @Test
    fun theTabletHeaderPlaysTheStartEpisodeThenTheOneTheShowGivesAfterThePlayer() {
        val vm = loaded(ep(2, 2, position = 9.minutes))
        val next = vm.state.value.next!!
        assertEquals("s2e2", next.id)
        // "Resume S2 E2", then "Start over".
        vm.play(next)
        vm.apply(next, EpisodeAction.StartOver)
        assertEquals(listOf(("s2e2" to 9.minutes), ("s2e2" to Duration.ZERO)), opened.starts())
        // Watched to its end: the show's start episode is the one after it.
        details.showAnswer = CompletableDeferred(Outcome.Success(testShow(ep(2, 3))))
        vm.onShown()
        idle()
        assertEquals("s2e3", vm.state.value.next?.id)
        // The TV's header stays on the episode that had the focus.
        assertEquals("s2e2", vm.state.value.current?.id)
    }

    @Test
    fun theTabletHeaderKeepsTheEpisodeTheScreenOpenedOnUntilSomethingIsPlayed() {
        val vm = vm(episodeId = "s1e3", seasonId = "s1")
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals("s1e3", vm.state.value.next?.id)
        vm.refresh()
        idle()
        assertEquals("s1e3", vm.state.value.next?.id)
        vm.play(vm.state.value.next!!)
        vm.onShown()
        idle()
        assertEquals("s2e3", vm.state.value.next?.id)
    }

    @Test
    fun theTabletHeaderShowsAMarkMadeOnItsEpisodeAndStaysWhenASeasonOpens() {
        val vm = loaded(ep(2, 2, position = 9.minutes))
        details.watchedAnswer.complete(Outcome.Success(Unit))
        vm.apply(vm.state.value.next!!, EpisodeAction.MarkWatched)
        idle()
        assertTrue(vm.state.value.next!!.watched)
        assertFalse(vm.state.value.next!!.inProgress)
        vm.openSeason(0)
        idle()
        assertEquals("s2e2", vm.state.value.next?.id)
    }

    @Test
    fun aWatchedEpisodeWithAPositionIsInProgress() {
        // The server keeps a resume position on an episode marked watched (issue #42).
        details.episodesAnswer = {
            Outcome.Success(
                listOf(ep(2, 1, watched = true, position = 11.minutes), ep(2, 2), ep(2, 3)),
            )
        }
        val vm = loaded(ep(2, 3))
        val episode = vm.state.value.episodes!![0]
        assertTrue(episode.inProgress)
        assertEquals(0.5f, episode.progress)
        vm.play(episode)
        assertEquals(listOf("s2e1" to 11.minutes), opened.starts())
        vm.apply(episode, EpisodeAction.MarkWatched)
        idle()
        assertTrue(vm.state.value.episodes!![0].watched)
        assertEquals(Duration.ZERO, vm.state.value.episodes!![0].position)
        assertEquals("watched s2e1 true", details.calls.last())
        // Refused: back to watched with its position.
        details.watchedAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(vm.state.value.episodes!![0].watched)
        assertEquals(11.minutes, vm.state.value.episodes!![0].position)
    }

    @Test
    fun markAsWatchedShowsAtOnce() {
        val vm = loaded(ep(2, 3))
        vm.apply(vm.state.value.current!!, EpisodeAction.MarkWatched)
        idle()
        assertTrue(vm.state.value.episodes!![2].watched)
        assertTrue(vm.state.value.current!!.watched)
        assertEquals("watched s2e3 true", details.calls.last())
        details.watchedAnswer.complete(Outcome.Success(Unit))
        idle()
        assertTrue(vm.state.value.episodes!![2].watched)
        assertNull(vm.state.value.toast)
    }

    @Test
    fun aRefusedMarkGoesBackWithItsPositionAndAToast() {
        val vm = loaded(ep(2, 3))
        val inProgress = vm.state.value.episodes!![1]
        vm.apply(inProgress, EpisodeAction.MarkWatched)
        idle()
        assertTrue(vm.state.value.episodes!![1].watched)
        // The user moves on meanwhile: that change stays.
        vm.focusEpisode(vm.state.value.episodes!![3])
        details.watchedAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertFalse(vm.state.value.episodes!![1].watched)
        assertEquals(9.minutes, vm.state.value.episodes!![1].position)
        assertEquals("s2e4", vm.state.value.current?.id)
        assertEquals(WatchToast.CantMarkWatched, vm.state.value.toast)
        vm.toastShown()
        assertNull(vm.state.value.toast)
    }

    @Test
    fun serverUnreachableThenTryAgain() {
        val vm = vm()
        details.showAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(vm.state.value.unreachable)
        details.showAnswer = CompletableDeferred(Outcome.Success(testShow(ep(1, 2))))
        vm.retry()
        idle()
        assertFalse(vm.state.value.unreachable)
        assertEquals("s1e2", vm.state.value.current?.id)
    }

    @Test
    fun sessionEndedOpensThePasswordForm() {
        vm()
        details.showAnswer.complete(Outcome.Failure(DataError.Unauthorized))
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
    fun backFromAnotherScreenAsksNothing() {
        val vm = loaded(ep(2, 3))
        vm.openPerson(vm.state.value.cast.first())
        vm.onShown()
        idle()
        assertEquals(listOf("show show", "episodes s2"), details.calls)
        assertEquals(listOf(Screen.Person("a1", "Name a1", "url:a1")), opened)
    }

    @Test
    fun backFromThePlayerAsksAgainWithoutTheLoadingState() {
        val vm = loaded(ep(2, 3))
        vm.play(vm.state.value.current!!)
        details.showAnswer = CompletableDeferred()
        details.episodesAnswer = {
            Outcome.Success(
                listOf(
                    ep(2, 1, watched = true),
                    ep(2, 2, watched = true),
                    ep(2, 3, position = 5.minutes),
                ),
            )
        }
        vm.onShown()
        idle()
        assertEquals("New Girl", vm.state.value.show?.name)
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals(5.minutes, vm.state.value.current?.position)
        // Both at once.
        assertEquals(listOf("episodes s2", "show show"), details.calls.drop(2).sorted())
        vm.onShown()
        idle()
        assertEquals(4, details.calls.size)
    }

    @Test
    fun theReloadAfterThePlayerDoesNotReplaceASeasonOpenedMeanwhile() {
        val vm = loaded(ep(2, 3))
        vm.openSeason(0)
        idle()
        vm.openSeason(1)
        vm.play(vm.state.value.current!!)
        val reload = wait("s2")
        vm.onShown()
        idle()
        vm.openSeason(0) // already loaded
        reload.complete(Outcome.Success(season(2)))
        idle()
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e1", vm.ids?.first())
    }

    @Test
    fun personOpensTheCastDetail() {
        val vm = loaded(ep(2, 3))
        vm.openPerson(vm.state.value.cast.first())
        assertEquals(listOf(Screen.Person("a1", "Name a1", "url:a1")), opened)
    }

    /** The show with [seasons], as the server answers once its content changed. */
    private fun changed(seasons: List<Season>) {
        details.showAnswer =
            CompletableDeferred(Outcome.Success(testShow(ep(1, 3)).copy(seasons = seasons)))
    }

    private fun season(id: String, number: Int) = Season(id, "Season $number", number, watch())

    @Test
    fun aSeasonAddedOnTheServerAppearsAndTheOpenOneStays() {
        val vm = vm()
        details.showAnswer.complete(Outcome.Success(testShow(ep(1, 3), seasons = 1)))
        idle()
        vm.focusEpisode(vm.state.value.episodes!![3])
        // Specials come first: the open season changes place.
        changed(listOf(season("s0", 0), season("s1", 1), season("s2", 2)))
        vm.refresh()
        idle()
        assertEquals(listOf("s0", "s1", "s2"), vm.state.value.seasons.map { it.id })
        assertEquals(1, vm.state.value.season)
        assertEquals("s1e4", vm.state.value.current?.id)
        assertEquals(2, vm.state.value.show?.seasonCount)
        vm.openSeason(2)
        idle()
        assertEquals("s2e1", vm.state.value.episodes!!.first().id)
    }

    @Test
    fun anEpisodeAddedOnTheServerAppears() {
        val vm = vm()
        details.showAnswer.complete(Outcome.Success(testShow(ep(1, 3))))
        idle()
        waiting["s1"] = CompletableDeferred(Outcome.Success(season(1) + ep(1, 5)))
        vm.refresh()
        idle()
        assertEquals(5, vm.state.value.episodes!!.size)
        assertEquals("s1e3", vm.state.value.current?.id)
        assertEquals("s1e3", vm.state.value.rowFocus)
    }

    @Test
    fun anEpisodeGoneFromTheServerGivesItsPlaceToTheNext() {
        val vm = vm()
        details.showAnswer.complete(Outcome.Success(testShow(ep(1, 3))))
        idle()
        waiting["s1"] = CompletableDeferred(Outcome.Success(season(1).filter { it.id != "s1e3" }))
        vm.refresh()
        idle()
        assertEquals("s1e4", vm.state.value.current?.id)
        assertEquals("s1e4", vm.state.value.rowFocus)
    }

    @Test
    fun theOpenSeasonGoneFromTheServerOpensTheStartEpisodesSeason() {
        val vm = vm(seasonId = "s2")
        details.showAnswer.complete(Outcome.Success(testShow(ep(1, 3))))
        idle()
        assertEquals(1, vm.state.value.season)
        changed(listOf(season("s1", 1)))
        vm.refresh()
        idle()
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e1", vm.state.value.episodes!!.first().id)
        assertFalse(vm.state.value.seasonFailed)
    }

    @Test
    fun theFirstSeasonOfAShowThatHadNone() {
        val vm = vm()
        details.showAnswer.complete(Outcome.Success(testShow(null, seasons = 0)))
        idle()
        assertEquals(emptyList<EpisodeEntry>(), vm.state.value.episodes)
        changed(listOf(season("s1", 1)))
        vm.refresh()
        idle()
        assertEquals(4, vm.state.value.episodes!!.size)
        assertEquals("the first not watched", "s1e2", vm.state.value.current?.id)
    }

    @Test
    fun aFailedRefreshKeepsTheShow() {
        val vm = vm()
        details.showAnswer.complete(Outcome.Success(testShow(ep(1, 3))))
        idle()
        val before = vm.state.value
        details.showAnswer = CompletableDeferred(Outcome.Failure(DataError.Unreachable))
        details.episodesAnswer = { Outcome.Failure(DataError.Unreachable) }
        vm.refresh()
        repeat(10) { idle() }
        assertEquals(before, vm.state.value)
    }

    @Test
    fun afterTheLastEpisodeTheNextSeasonOpensAtItsFirstOne() {
        val vm = loaded(ep(1, 4))
        val answer = CompletableDeferred<Outcome<List<Episode>>>()
        waiting["s2"] = answer
        // Not the last one: nothing.
        vm.openNextSeason(vm.state.value.episodes!![2])
        idle()
        assertFalse("episodes s2" in details.calls)
        val last = vm.state.value.episodes!!.last()
        vm.openNextSeason(last)
        vm.openNextSeason(last)
        idle()
        // The open season stays until the next one is there.
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e4", vm.state.value.episodes!!.last().id)
        assertEquals(1, details.calls.count { it == "episodes s2" })
        answer.complete(Outcome.Success(season(2)))
        idle()
        assertEquals(1, vm.state.value.season)
        // Its first episode, though watched.
        assertEquals("s2e1", vm.state.value.current?.id)
        assertEquals("s2e1", vm.state.value.rowFocus)
        assertEquals(0, vm.state.value.rowStart)
        // No season after the last one.
        vm.openNextSeason(vm.state.value.episodes!!.last())
        idle()
        assertEquals(1, vm.state.value.season)
    }

    @Test
    fun theNextSeasonDoesNotOpenWhenTheFocusLeftTheLastEpisode() {
        val vm = loaded(ep(1, 4))
        val answer = CompletableDeferred<Outcome<List<Episode>>>()
        waiting["s2"] = answer
        vm.openNextSeason(vm.state.value.episodes!!.last())
        vm.focusEpisode(vm.state.value.episodes!![2])
        answer.complete(Outcome.Success(season(2)))
        idle()
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e3", vm.state.value.current?.id)
    }

    @Test
    fun aNextSeasonThatFailsShowsItsError() {
        val vm = loaded(ep(1, 4))
        waiting["s2"] = CompletableDeferred(Outcome.Failure(DataError.Unexpected))
        vm.openNextSeason(vm.state.value.episodes!!.last())
        idle()
        assertEquals(1, vm.state.value.season)
        assertTrue(vm.state.value.seasonFailed)
    }

    @Test
    fun beforeTheFirstEpisodeThePreviousSeasonOpensAtItsLastOne() {
        val vm = loaded(ep(2, 1))
        // Not the first one: nothing.
        vm.openPreviousSeason(vm.state.value.episodes!![1])
        idle()
        assertEquals(1, vm.state.value.season)
        vm.openPreviousSeason(vm.state.value.episodes!!.first())
        idle()
        assertEquals(0, vm.state.value.season)
        assertEquals("s1e4", vm.state.value.current?.id)
        assertEquals("s1e4", vm.state.value.rowFocus)
        // No season before the first one.
        vm.focusEpisode(vm.state.value.episodes!!.first())
        vm.openPreviousSeason(vm.state.value.episodes!!.first())
        idle()
        assertEquals(0, vm.state.value.season)
    }
}
