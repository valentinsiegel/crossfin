package dev.naison.crossfin.ui.show

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.ACCOUNT
import dev.naison.crossfin.ui.FakeAccounts
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.SERVER
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.idle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

@RunWith(RobolectricTestRunner::class)
class ShowViewModelTest {
    private val details = FakeDetailsRepository().apply {
        episodesAnswer = { season ->
            val n = season.removePrefix("s").toInt()
            Outcome.Success(
                listOf(ep(n, 1, played = true), ep(n, 2, position = 9.minutes), ep(n, 3), ep(n, 4)),
            )
        }
    }
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val opened = mutableListOf<Screen>()
    private var replaced: List<Screen>? = null

    private fun vm(openOn: Episode? = null) = ViewModelProvider.create(
        ViewModelStore(),
        viewModelFactory {
            initializer { ShowViewModel(details, accounts, FakeImages, "show", openOn, { opened += it }, { replaced = it }, { opened += Screen.Home }) }
        },
    )[ShowViewModel::class]

    private fun loaded(start: Episode?, openOn: Episode? = null): ShowViewModel {
        val vm = vm(openOn)
        details.showAnswer.complete(Outcome.Success(testShow(start)))
        idle()
        return vm
    }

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
        val vm = vm(openOn = ep(1, 4))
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
    fun noEpisodeAtAll() {
        val state = loaded(null, null).state.value
        assertNull(state.current)
        assertEquals(0, state.season)
    }

    @Test
    fun theHeaderFollowsTheFocusAndStaysWhenASeasonOpens() {
        val vm = loaded(ep(2, 3))
        val shark = vm.state.value.episodes!![3]
        vm.focusEpisode(shark)
        assertEquals("s2e4", vm.state.value.current?.id)
        vm.openSeason(0)
        idle()
        assertEquals("s2e4", vm.state.value.current?.id)
        assertEquals("s1e1", vm.state.value.episodes!!.first().id)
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
    fun okPlaysAndAnEpisodeInProgressResumes() {
        val vm = loaded(ep(2, 3))
        val (watched, inProgress, new) = vm.state.value.episodes!!
        vm.play(inProgress)
        vm.play(new)
        vm.play(watched)
        assertEquals(
            listOf(Screen.Player("s2e2", 9.minutes), Screen.Player("s2e3", Duration.ZERO), Screen.Player("s2e1", Duration.ZERO)),
            opened,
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
        assertEquals(listOf(Screen.Player("s2e2", 9.minutes), Screen.Player("s2e2", Duration.ZERO)), opened)
    }

    @Test
    fun markAsWatchedShowsAtOnce() {
        val vm = loaded(ep(2, 3))
        val episode = vm.state.value.current!!
        vm.apply(episode, EpisodeAction.MarkWatched)
        idle()
        assertTrue(vm.state.value.episodes!![2].played)
        assertTrue(vm.state.value.current!!.played)
        assertEquals("watched s2e3 true", details.calls.last())
        details.watchedAnswer.complete(Outcome.Success(Unit))
        idle()
        assertTrue(vm.state.value.episodes!![2].played)
        assertNull(vm.state.value.toast)
    }

    @Test
    fun markAsUnwatchedFailsGoesBackWithAToast() {
        val vm = loaded(ep(2, 3))
        val watched = vm.state.value.episodes!![0]
        vm.apply(watched, EpisodeAction.MarkUnwatched)
        idle()
        assertFalse(vm.state.value.episodes!![0].played)
        details.watchedAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(vm.state.value.episodes!![0].played)
        assertEquals(ShowToast.CantMarkUnwatched, vm.state.value.toast)
        vm.toastShown()
        assertNull(vm.state.value.toast)
    }

    @Test
    fun serverUnreachableThenTryAgain() {
        val vm = vm()
        details.showAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(vm.state.value.unreachable)
        details.showAnswer = kotlinx.coroutines.CompletableDeferred(Outcome.Success(testShow(ep(1, 2))))
        vm.retry()
        idle()
        assertFalse(vm.state.value.unreachable)
        assertEquals("s1e2", vm.state.value.current?.id)
    }

    @Test
    fun seasonThatFailsShowsTheError() {
        details.episodesAnswer = { Outcome.Failure(DataError.Unreachable) }
        val vm = loaded(ep(1, 2))
        assertTrue(vm.state.value.unreachable)
    }

    @Test
    fun sessionEndedOpensThePasswordForm() {
        vm()
        details.showAnswer.complete(Outcome.Failure(DataError.Unauthorized))
        idle()
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER), Screen.Password(SERVER, "Alex", expired = true)), replaced)
    }

    @Test
    fun comingBackAsksAgainWithoutTheLoadingState() {
        val vm = loaded(ep(2, 3))
        vm.onShown()
        idle()
        assertEquals(2, details.calls.size)
        vm.onHidden()
        details.showAnswer = kotlinx.coroutines.CompletableDeferred()
        details.episodesAnswer = { Outcome.Success(listOf(ep(2, 1, played = true), ep(2, 2, played = true), ep(2, 3, position = 5.minutes))) }
        vm.onShown()
        idle()
        assertEquals("New Girl", vm.state.value.show?.name)
        details.showAnswer.complete(Outcome.Success(testShow(ep(2, 3))))
        idle()
        assertEquals(5.minutes, vm.state.value.current?.position)
        // Both at once.
        assertEquals(listOf("episodes s2", "show show"), details.calls.drop(2).sorted())
    }

    @Test
    fun personOpensTheCastDetail() {
        val vm = loaded(ep(2, 3))
        vm.openPerson(vm.state.value.cast.first())
        assertEquals(listOf(Screen.Person("a1")), opened)
    }
}
