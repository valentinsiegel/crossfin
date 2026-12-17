package dev.naison.crossfin.ui

import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.home.HomeToast
import dev.naison.crossfin.ui.home.HomeViewModel
import dev.naison.crossfin.ui.home.SLIDE_TIME
import dev.naison.crossfin.ui.settings.SettingsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.time.Duration.Companion.minutes
import kotlin.time.toJavaDuration

/** Home and Settings view models with fake repositories, on the main looper as in the app. */
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private val home = FakeHome()
    private val details = FakeDetails()
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val store = ViewModelStore()
    private val opened = mutableListOf<Screen>()
    private var navigated: List<Screen>? = null
    private var exited = false

    private inline fun <reified VM : ViewModel> create(noinline make: () -> VM): VM =
        ViewModelProvider.create(store, viewModelFactory { initializer { make() } })[VM::class]

    private fun homeViewModel() = create { HomeViewModel(home, details, accounts, FakeImages, { opened += it }, { navigated = it }, { exited = true }) }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private fun wait(time: kotlin.time.Duration) = shadowOf(Looper.getMainLooper()).idleFor(time.toJavaDuration())

    /** Three slides, a film in progress and a next episode, one film row and an empty show row. */
    private fun loaded(): HomeViewModel {
        home.featuredAnswer = Outcome.Success(listOf(featured(item("f1")), featured(item("s1", ItemKind.Series)), featured(item("f2"))))
        home.continueAnswer = Outcome.Success(
            listOf(
                item("f3", position = 25.minutes),
                item("e1", ItemKind.Episode, seriesId = "s2", season = 1, episode = 2),
            ),
        )
        home.latestAnswer = { if (it == FILMS.id) Outcome.Success(listOf(item("f4"))) else Outcome.Success(emptyList()) }
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS, SHOWS)))
        return homeViewModel().also { idle() }
    }

    @Test
    fun homeLoadsThenShowsEverything() {
        val vm = homeViewModel()
        idle()
        assertNull("loading", vm.state.value.content)
        home.featuredAnswer = Outcome.Success(listOf(featured(item("f1")), featured(item("s1", ItemKind.Series))))
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS, SHOWS)))
        idle()
        val content = vm.state.value.content!!
        assertEquals(listOf("f1", "s1"), content.slides.map { it.id })
        assertEquals("film: meta line; show: none", listOf(true, false), content.slides.map { it.film != null })
        assertEquals(listOf(FILMS, SHOWS), content.rows.map { it.library })
    }

    @Test
    fun continueWatchingInProgressAndNextEpisode() {
        val content = loaded().state.value.content!!
        val (film, episode) = content.continueWatching
        assertEquals(0.25f, film.progress)
        assertEquals("f3", film.title)
        assertNull("next episode: no bar", episode.progress)
        assertEquals("Show s2", episode.title)
        assertEquals(1 to 2, episode.season to episode.episode)
    }

    @Test
    fun emptyContinueWatching() {
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        val vm = homeViewModel()
        idle()
        assertTrue(vm.state.value.content!!.continueWatching.isEmpty())
    }

    @Test
    fun loadFailureShowsTheErrorAndTryAgainReloads() {
        home.librariesAnswer.complete(Outcome.Failure(DataError.Unreachable))
        val vm = homeViewModel()
        idle()
        assertTrue(vm.state.value.unreachable)
        home.librariesAnswer = kotlinx.coroutines.CompletableDeferred()
        vm.retry()
        idle()
        assertFalse(vm.state.value.unreachable)
        assertNull(vm.state.value.content)
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        idle()
        assertTrue(vm.state.value.content != null)
    }

    @Test
    fun signInEndedByTheServerOpensThePasswordForm() {
        home.librariesAnswer.complete(Outcome.Failure(DataError.Unauthorized))
        homeViewModel()
        idle()
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER), Screen.Password(SERVER, "Alex", expired = true)), navigated)
    }

    @Test
    fun carouselAdvancesEvery10SecondsWhileOnScreen() {
        val vm = loaded()
        wait(SLIDE_TIME * 2)
        assertEquals("not on screen yet", 0, vm.state.value.slide)
        vm.onShown()
        idle()
        wait(SLIDE_TIME - 1.minutes / 60)
        assertEquals(0, vm.state.value.slide)
        wait(1.minutes / 60)
        assertEquals(1, vm.state.value.slide)
        wait(SLIDE_TIME * 2)
        assertEquals("wraps to the first", 0, vm.state.value.slide)
        vm.onHidden()
        wait(SLIDE_TIME * 3)
        assertEquals(0, vm.state.value.slide)
    }

    @Test
    fun carouselPausesWhileTheFocusIsOnTheHero() {
        val vm = loaded()
        vm.onShown()
        idle()
        vm.onHeroFocus(true)
        wait(SLIDE_TIME * 3)
        assertEquals(0, vm.state.value.slide)
        vm.onHeroFocus(false)
        wait(SLIDE_TIME)
        assertEquals(1, vm.state.value.slide)
    }

    @Test
    fun leaveWindowPausesTheCarousel() {
        val vm = loaded()
        vm.onShown()
        idle()
        vm.back()
        wait(SLIDE_TIME * 3)
        assertEquals(0, vm.state.value.slide)
        vm.back()
        wait(SLIDE_TIME)
        assertEquals(1, vm.state.value.slide)
    }

    @Test
    fun tryAgainCancelsAReloadInProgress() {
        val vm = loaded()
        val reload = kotlinx.coroutines.CompletableDeferred<Outcome<List<dev.naison.crossfin.core.Library>>>()
        home.librariesAnswer = reload
        vm.onShown()
        idle()
        home.librariesAnswer = kotlinx.coroutines.CompletableDeferred()
        vm.retry()
        reload.complete(Outcome.Success(listOf(FILMS, SHOWS)))
        idle()
        assertNull("the reload does not end the loading", vm.state.value.content)
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        idle()
        assertEquals(listOf(FILMS), vm.state.value.content!!.libraries)
    }

    @Test
    fun logoOfASlide() {
        home.featuredAnswer = Outcome.Success(listOf(featured(item("f1"), logo = true), featured(item("f2"))))
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        val vm = homeViewModel()
        idle()
        assertEquals(listOf("url:f1", null), vm.state.value.content!!.slides.map { it.logo })
    }

    @Test
    fun dotsWrapAround() {
        val vm = loaded()
        vm.previousSlide()
        assertEquals(2, vm.state.value.slide)
        vm.nextSlide()
        assertEquals(0, vm.state.value.slide)
    }

    @Test
    fun backAsksBeforeLeaving() {
        val vm = loaded()
        vm.back()
        assertTrue(vm.state.value.askExit)
        vm.back()
        assertFalse("Back closes the window", vm.state.value.askExit)
        vm.back()
        vm.leave()
        assertTrue(exited)
    }

    @Test
    fun continueCardPlaysWhereItStopped() {
        val vm = loaded()
        vm.play(vm.state.value.content!!.continueWatching.first())
        assertEquals(listOf(Screen.Player("f3", 25.minutes)), opened)
    }

    @Test
    fun playOnAShowSlidePlaysItsStartEpisode() {
        val vm = loaded()
        details.showAnswer = Outcome.Success(show("s1", episode("e7", 3.minutes)))
        vm.play(vm.state.value.content!!.slides[1])
        idle()
        assertEquals(listOf(Screen.Player("e7", 3.minutes)), opened)
        vm.more(vm.state.value.content!!.slides[1])
        assertEquals(Screen.Show("s1"), opened.last())
    }

    @Test
    fun playOnAShowSlideFailsWithAToast() {
        val vm = loaded()
        details.showAnswer = Outcome.Failure(DataError.Unreachable)
        vm.play(vm.state.value.content!!.slides[1])
        idle()
        assertEquals(HomeToast.CantPlayEpisode, vm.state.value.toast)
        assertTrue(opened.isEmpty())
        vm.toastShown()
        assertNull(vm.state.value.toast)
    }

    @Test
    fun comingBackReloadsWithoutTheLoadingState() {
        val vm = loaded()
        vm.onShown()
        idle()
        assertEquals(2, home.loads)
        home.continueAnswer = Outcome.Success(emptyList())
        home.librariesAnswer = kotlinx.coroutines.CompletableDeferred()
        vm.onHidden()
        vm.onShown()
        idle()
        assertTrue("keeps showing the content", vm.state.value.content!!.continueWatching.isNotEmpty())
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        idle()
        assertTrue(vm.state.value.content!!.continueWatching.isEmpty())
    }

    @Test
    fun signOutOpensWhoIsWatchingOnTheSameServer() {
        val vm = create { SettingsViewModel(accounts) { navigated = it } }
        assertEquals("Alex", vm.state.value.userName)
        vm.signOut()
        assertTrue(vm.state.value.askSignOut)
        vm.confirmSignOut()
        idle()
        assertEquals(1, accounts.signOuts)
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER)), navigated)
    }

    @Test
    fun signOutFailureShowsAToast() {
        accounts.signOutAnswer = Outcome.Failure(DataError.Unreachable)
        val vm = create { SettingsViewModel(accounts) { navigated = it } }
        vm.signOut()
        vm.confirmSignOut()
        idle()
        assertFalse(vm.state.value.askSignOut)
        assertTrue(vm.state.value.signOutFailed)
        assertNull(navigated)
    }

    @Test
    fun switchUserKeepsTheAccount() {
        val vm = create { SettingsViewModel(accounts) { navigated = it } }
        vm.switchUser()
        assertEquals(0, accounts.signOuts)
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER)), navigated)
    }
}
