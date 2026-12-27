package dev.naison.crossfin.ui.home

import android.os.Looper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.HomeSettings
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.FILMS
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.SHOWS
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.detail.WatchToast
import dev.naison.crossfin.ui.item
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.runQueued
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.show.FakeDetailsRepository
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import dev.naison.crossfin.ui.signin.SERVER
import dev.naison.crossfin.ui.starts
import dev.naison.crossfin.ui.testCoroutines
import dev.naison.crossfin.ui.update.FakeUpdater
import dev.naison.crossfin.ui.update.UpdateNews
import dev.naison.crossfin.ui.update.Updates
import dev.naison.crossfin.ui.update.release
import kotlin.time.AbstractLongTimeSource
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlin.time.toJavaDuration
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** Home view model with fake repositories, on the main looper as in the app. */
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    private val watchChanges = WatchChanges()
    private val playerStops = PlayerStops(testCoroutines(), watchChanges)
    private val home = FakeHome()
    private val details = FakeDetailsRepository()
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val store = ViewModelStore()
    private val settings = FakeSettings()
    private val opened = mutableListOf<Screen>()
    private var navigated: List<Screen>? = null
    private var exited = false

    private inline fun <reified VM : ViewModel> create(noinline make: () -> VM): VM =
        newViewModel(store, make)

    private fun homeViewModel() = create {
        HomeViewModel(
            home,
            details,
            accounts,
            FakeImages,
            settings,
            watchChanges,
            playerStops,
            { opened += it },
            { navigated = it },
            { exited = true },
            {},
            UPTIME,
            null,
            null,
        )
    }

    private fun wait(time: kotlin.time.Duration) =
        shadowOf(Looper.getMainLooper()).idleFor(time.toJavaDuration())

    /** Three slides, a film in progress and a next episode, one film row and an empty show row. */
    private fun loaded(): HomeViewModel {
        home.featuredAnswer =
            Outcome.Success(
                listOf(
                    featured(item("f1")),
                    featured(item("s1", ItemKind.Show)),
                    featured(item("f2")),
                ),
            )
        home.continueAnswer =
            Outcome.Success(
                listOf(
                    item("f3", position = 25.minutes),
                    item("e1", ItemKind.Episode, showId = "s2", season = 1, episode = 2),
                ),
            )
        home.latestAnswer = {
            if (it == FILMS.id) Outcome.Success(listOf(item("f4")))
            else Outcome.Success(emptyList())
        }
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS, SHOWS)))
        return homeViewModel().also { runQueued() }
    }

    @Test
    fun homeLoadsThenShowsEverything() {
        val vm = homeViewModel()
        runQueued()
        assertNull("loading", vm.state.value.content)
        home.featuredAnswer =
            Outcome.Success(listOf(featured(item("f1")), featured(item("s1", ItemKind.Show))))
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS, SHOWS)))
        runQueued()
        val content = vm.state.value.content!!
        assertEquals(listOf("f1", "s1"), content.slides!!.map { it.id })
        assertEquals(
            "film: meta line; show: none",
            listOf(true, false),
            content.slides.map { it.film != null },
        )
        assertEquals(listOf(FILMS, SHOWS), content.rows.map { it.library })
    }

    @Test
    fun continueWatchingInProgressAndNextEpisode() {
        val content = loaded().state.value.content!!
        val (film, episode) = content.continueWatching!!
        assertEquals(0.25f, film.progress)
        assertEquals("f3", film.title)
        assertNull("next episode: no bar", episode.progress)
        assertEquals("Show s2", episode.title)
        assertEquals(1 to 2, episode.season to episode.episode)
    }

    @Test
    fun holdOkWindowPlays() {
        val vm = loaded()
        val film = vm.state.value.content!!.continueWatching!!.first()
        vm.hold(film)
        assertEquals(film, vm.state.value.holding)
        vm.back()
        assertNull(vm.state.value.holding)
        assertFalse("Back closes the window only", vm.state.value.askExit)
        vm.hold(film)
        vm.apply(film, EpisodeAction.Resume)
        assertNull(vm.state.value.holding)
        vm.apply(film, EpisodeAction.StartOver)
        assertEquals(
            listOf("f3" to 25.minutes, "f3" to kotlin.time.Duration.ZERO),
            opened.starts(),
        )
    }

    @Test
    fun markAsWatchedShowsAtOnceThenAsksTheRowAgain() {
        val vm = loaded()
        vm.apply(vm.state.value.content!!.continueWatching!!.first(), EpisodeAction.MarkWatched)
        runQueued()
        assertEquals("watched f3 true", details.calls.last())
        assertNull("no bar", vm.state.value.content!!.continueWatching!!.first().progress)
        home.continueAnswer =
            Outcome.Success(
                listOf(item("e1", ItemKind.Episode, showId = "s2", season = 1, episode = 2)),
            )
        details.watchedAnswer.complete(Outcome.Success(Unit))
        runQueued()
        assertEquals(listOf("e1"), vm.state.value.content!!.continueWatching!!.map { it.id })
        assertNull(vm.state.value.toast)
    }

    @Test
    fun aRefusedMarkGoesBackWithAToast() {
        val vm = loaded()
        val before = vm.state.value.content!!.continueWatching!!
        vm.apply(before.first(), EpisodeAction.MarkWatched)
        details.watchedAnswer.complete(Outcome.Failure(DataError.Unreachable))
        runQueued()
        assertEquals(before, vm.state.value.content!!.continueWatching)
        assertEquals(HomeToast.Watch(WatchToast.CantMarkWatched), vm.state.value.toast)
    }

    @Test
    fun emptyContinueWatching() {
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        val vm = homeViewModel()
        runQueued()
        assertTrue(vm.state.value.content!!.continueWatching!!.isEmpty())
    }

    @Test
    fun loadFailureShowsTheErrorAndTryAgainReloads() {
        home.librariesAnswer.complete(Outcome.Failure(DataError.Unreachable))
        val vm = homeViewModel()
        runQueued()
        assertTrue(vm.state.value.unreachable)
        home.librariesAnswer = CompletableDeferred()
        vm.retry()
        runQueued()
        assertFalse(vm.state.value.unreachable)
        assertNull(vm.state.value.content)
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        runQueued()
        assertTrue(vm.state.value.content != null)
    }

    @Test
    fun signInEndedByTheServerOpensThePasswordForm() {
        home.librariesAnswer.complete(Outcome.Failure(DataError.Unauthorized))
        homeViewModel()
        runQueued()
        assertEquals(
            listOf(
                Screen.Servers,
                Screen.Users(SERVER),
                Screen.Password(SERVER, "Alex", expired = true),
            ),
            navigated,
        )
    }

    @Test
    fun carouselAdvancesEvery10SecondsWhileOnScreen() {
        val vm = loaded()
        wait(SLIDE_TIME * 2)
        assertEquals("not on screen yet", 0, vm.state.value.slide)
        vm.onShown()
        runQueued()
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
        runQueued()
        vm.onCarouselFocus(true)
        wait(SLIDE_TIME * 3)
        assertEquals(0, vm.state.value.slide)
        vm.onCarouselFocus(false)
        wait(SLIDE_TIME)
        assertEquals(1, vm.state.value.slide)
    }

    @Test
    fun aPauseKeepsTheTimeTheSlideHasShown() {
        val vm = loaded()
        vm.onShown()
        runQueued()
        wait(4.seconds)
        vm.onCarouselFocus(true)
        assertEquals(4.seconds, vm.state.value.slideShown)
        assertFalse(vm.state.value.carouselMoves)
        wait(SLIDE_TIME * 3)
        assertEquals(0, vm.state.value.slide)
        vm.onCarouselFocus(false)
        assertTrue(vm.state.value.carouselMoves)
        wait(SLIDE_TIME - 4.seconds - 1.seconds)
        assertEquals("the slide goes on from where it was", 0, vm.state.value.slide)
        wait(1.seconds)
        assertEquals(1, vm.state.value.slide)
        assertEquals(
            "the next slide starts from 0",
            kotlin.time.Duration.ZERO,
            vm.state.value.slideShown,
        )
    }

    @Test
    fun aSlideChosenWhilePausedStartsFromZero() {
        val vm = loaded()
        vm.onShown()
        runQueued()
        wait(4.seconds)
        vm.onCarouselFocus(true)
        vm.nextSlide()
        assertEquals(kotlin.time.Duration.ZERO, vm.state.value.slideShown)
        vm.onCarouselFocus(false)
        wait(SLIDE_TIME - 1.seconds)
        assertEquals(1, vm.state.value.slide)
        wait(1.seconds)
        assertEquals(2, vm.state.value.slide)
    }

    /**
     * Scrolled off screen, the carousel waits where it is: no frame, no picture for a slide no one
     * sees.
     */
    @Test
    fun carouselWaitsWhileOffScreen() {
        val vm = loaded()
        vm.onShown()
        runQueued()
        wait(4.seconds)
        vm.onCarouselOnScreen(false)
        assertFalse(vm.state.value.carouselMoves)
        assertEquals(4.seconds, vm.state.value.slideShown)
        wait(SLIDE_TIME * 3)
        assertEquals(0, vm.state.value.slide)
        vm.onCarouselOnScreen(true)
        wait(SLIDE_TIME - 4.seconds - 1.seconds)
        assertEquals(0, vm.state.value.slide)
        wait(1.seconds)
        assertEquals(1, vm.state.value.slide)
    }

    @Test
    fun leaveWindowPausesTheCarousel() {
        val vm = loaded()
        vm.onShown()
        runQueued()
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
        vm.onShown()
        watchChanges.add()
        home.continueGate = CompletableDeferred()
        vm.onHidden()
        vm.onShown()
        runQueued()
        home.librariesAnswer = CompletableDeferred()
        vm.retry()
        home.continueGate.complete(Unit)
        runQueued()
        assertNull("the reload does not end the loading", vm.state.value.content)
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        runQueued()
        assertEquals(listOf(FILMS), vm.state.value.content!!.libraries)
    }

    @Test
    fun logoOfASlide() {
        home.featuredAnswer =
            Outcome.Success(listOf(featured(item("f1"), logo = true), featured(item("f2"))))
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        val vm = homeViewModel()
        runQueued()
        assertEquals(listOf("url:f1", null), vm.state.value.content!!.slides!!.map { it.logo })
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
        vm.play(vm.state.value.content!!.continueWatching!!.first())
        assertEquals(listOf(("f3" to 25.minutes)), opened.starts())
    }

    @Test
    fun playOnAShowSlidePlaysItsStartEpisode() {
        val vm = loaded()
        details.showAnswer =
            CompletableDeferred(Outcome.Success(show("s1", episode("e7", 3.minutes))))
        vm.play(vm.state.value.content!!.slides!![1])
        runQueued()
        assertEquals(listOf(("e7" to 3.minutes)), opened.starts())
        vm.more(vm.state.value.content!!.slides!![1])
        assertEquals("s1", (opened.last() as Screen.Show).showId)
    }

    @Test
    fun aShowSlideHasYearsSeasonsWithoutSpecialsAndGenre() {
        details.seasonsAnswer = {
            Outcome.Success(
                listOf(0, 1, 2).map {
                    dev.naison.crossfin.core.Season(
                        "x$it",
                        if (it == 0) "Specials" else "Season $it",
                        it,
                        dev.naison.crossfin.ui.show.watch(),
                    )
                },
            )
        }
        val running =
            dev.naison.crossfin.core.FeaturedTitle(
                item("s1", ItemKind.Show).copy(year = 2019),
                null,
                listOf("Drama"),
                null,
                running = true,
            )
        val ended =
            dev.naison.crossfin.core.FeaturedTitle(
                item("s2", ItemKind.Show).copy(year = 2011, endYear = 2018),
                null,
                listOf("Comedy"),
                null,
            )
        home.featuredAnswer = Outcome.Success(listOf(running, ended))
        home.librariesAnswer.complete(Outcome.Success(listOf(SHOWS)))
        val vm = homeViewModel().also { runQueued() }
        // Board HoShowSlide; the counts come after the carousel, one request per show slide.
        val slides = vm.state.value.content!!.slides!!
        assertEquals(
            listOf(
                dev.naison.crossfin.ui.home.ShowSlideFacts(2019, null, true, 2, "Drama"),
                dev.naison.crossfin.ui.home.ShowSlideFacts(2011, 2018, false, 2, "Comedy"),
            ),
            slides.map { it.show },
        )
        assertEquals(listOf("seasons s1", "seasons s2"), details.calls)
        vm.more(slides[1])
        assertEquals("s2", (opened.single() as Screen.Show).showId)
        assertEquals("s2", (opened.single() as Screen.Show).known?.id)
    }

    @Test
    fun playOnAShowSlideFailsWithAToast() {
        val vm = loaded()
        details.showAnswer = CompletableDeferred(Outcome.Failure(DataError.Unreachable))
        vm.play(vm.state.value.content!!.slides!![1])
        runQueued()
        assertEquals(HomeToast.CantPlayEpisode, vm.state.value.toast)
        assertTrue(opened.isEmpty())
        vm.toastShown()
        assertNull(vm.state.value.toast)
    }

    @Test
    fun playOnAShowSlideAfterTheSignInEndedOpensThePasswordForm() {
        val vm = loaded()
        details.showAnswer = CompletableDeferred(Outcome.Failure(DataError.Unauthorized))
        vm.play(vm.state.value.content!!.slides!![1])
        runQueued()
        assertEquals(Screen.Password(SERVER, "Alex", expired = true), navigated?.last())
        assertNull("no toast", vm.state.value.toast)
    }

    @Test
    fun updateNewsShowsOnceAsAToast() {
        val updates = newViewModel {
            Updates(FakeUpdater(versionCode = 51).apply { installing = 51 })
        }
        val vm = create {
            HomeViewModel(
                home,
                details,
                accounts,
                FakeImages,
                settings,
                watchChanges,
                playerStops,
                {},
                {},
                {},
                {},
                UPTIME,
                updates,
                null,
            )
        }
        runQueued()
        assertEquals(HomeToast.Update(UpdateNews.Updated("0.2.51")), vm.state.value.toast)
        vm.toastShown()
        runQueued()
        assertNull(vm.state.value.toast)
        assertNull(updates.state.value.news)
    }

    @Test
    fun updateNewsDealtWithInSettingsIsNotShown() {
        val updates = newViewModel {
            Updates(
                FakeUpdater(latestAnswer = Outcome.Success(release(51))).apply {
                    automatic = false
                },
            )
        }
        val vm = create {
            HomeViewModel(
                home,
                details,
                accounts,
                FakeImages,
                settings,
                watchChanges,
                playerStops,
                {},
                {},
                {},
                {},
                UPTIME,
                updates,
                null,
            )
        }
        runQueued()
        assertEquals(HomeToast.Update(UpdateNews.Ready("0.2.51", 51)), vm.state.value.toast)
        // Home is not on screen: "Check for updates" in Settings opens the version found.
        updates.check()
        runQueued()
        assertNull(vm.state.value.toast)
    }

    @Test
    fun comingBackWithoutAWatchChangeAsksNothing() {
        val vm = loaded()
        vm.onShown()
        runQueued()
        val calls = home.calls.size
        vm.onHidden()
        vm.onShown()
        runQueued()
        assertEquals(
            "Library, Search, Settings or a detail screen: no request",
            calls,
            home.calls.size,
        )
    }

    @Test
    fun comingBackAfterAWatchChangeAsksThePartsAgainWithoutTheLoadingState() {
        val vm = loaded()
        vm.onShown()
        runQueued()
        home.calls.clear()
        home.continueAnswer = Outcome.Success(emptyList())
        home.continueGate = CompletableDeferred()
        watchChanges.add() // played, or marked watched on a detail screen
        vm.onHidden()
        vm.onShown()
        runQueued()
        assertEquals(
            "not the libraries",
            listOf("featured", "continue", "latest films", "latest shows"),
            home.calls,
        )
        assertTrue(
            "keeps showing the content",
            vm.state.value.content!!.continueWatching!!.isNotEmpty(),
        )
        home.continueGate.complete(Unit)
        runQueued()
        assertTrue(vm.state.value.content!!.continueWatching!!.isEmpty())
    }

    @Test
    fun aFailingPartAtReloadKeepsWhatIsShown() {
        val vm = loaded()
        vm.onShown()
        runQueued()
        home.continueAnswer = Outcome.Failure(DataError.Unreachable)
        watchChanges.add()
        vm.onHidden()
        vm.onShown()
        runQueued()
        assertEquals(2, vm.state.value.content!!.continueWatching!!.size)
        assertFalse(vm.state.value.unreachable)
    }

    @Test
    fun eachPartShowsAsItArrives() {
        home.continueGate = CompletableDeferred()
        home.featuredGate = CompletableDeferred()
        home.latestGate = CompletableDeferred()
        home.featuredAnswer = Outcome.Success(listOf(featured(item("f1"))))
        home.continueAnswer = Outcome.Success(listOf(item("f3", position = 25.minutes)))
        home.latestAnswer = { Outcome.Success(listOf(item("f4"))) }
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS, SHOWS)))
        val vm = homeViewModel()
        runQueued()
        val tabs = vm.state.value.content!!
        assertEquals("the tabs at once", listOf(FILMS, SHOWS), tabs.libraries)
        assertNull(tabs.slides)
        assertNull(tabs.continueWatching)
        assertEquals(listOf(null, null), tabs.rows.map { it.items })
        home.continueGate.complete(Unit)
        runQueued()
        assertEquals(listOf("f3"), vm.state.value.content!!.continueWatching!!.map { it.id })
        assertNull(vm.state.value.content!!.slides)
        home.latestGate.complete(Unit)
        runQueued()
        assertEquals(
            listOf(listOf("f4"), listOf("f4")),
            vm.state.value.content!!.rows.map { row -> row.items!!.map { it.id } },
        )
        home.featuredGate.complete(Unit)
        runQueued()
        assertEquals(listOf("f1"), vm.state.value.content!!.slides!!.map { it.id })
    }

    @Test
    fun aFailingPartIsLeftOutAndTheOthersShow() {
        home.featuredAnswer = Outcome.Failure(DataError.Unreachable)
        home.continueAnswer = Outcome.Failure(DataError.Unreachable)
        home.latestAnswer = {
            if (it == FILMS.id) Outcome.Failure(DataError.Unreachable)
            else Outcome.Success(listOf(item("s1", ItemKind.Show)))
        }
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS, SHOWS)))
        val vm = homeViewModel()
        runQueued()
        val content = vm.state.value.content!!
        assertFalse(vm.state.value.unreachable)
        assertEquals("no carousel", emptyList<Slide>(), content.slides)
        assertEquals(emptyList<ContinueEntry>(), content.continueWatching)
        assertEquals(
            listOf(emptyList(), listOf("s1")),
            content.rows.map { row -> row.items!!.map { it.id } },
        )
    }

    @Test
    fun aPartWhoseSignInEndedOpensThePasswordFormOnce() {
        var replaced = 0
        home.featuredAnswer = Outcome.Failure(DataError.Unauthorized)
        home.continueAnswer = Outcome.Failure(DataError.Unauthorized)
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS)))
        create {
            HomeViewModel(
                home,
                details,
                accounts,
                FakeImages,
                settings,
                watchChanges,
                playerStops,
                { opened += it },
                { replaced++ },
                {},
                {},
                updates = null,
                known = null,
            )
        }
        runQueued()
        assertEquals(1, replaced)
    }

    @Test
    fun carouselOffAsksNoSlidesAndTurnedOnAsksThemWhenHomeShowsAgain() {
        settings.home.value = HomeSettings(carousel = false)
        val vm = loaded()
        assertEquals(emptyList<Slide>(), vm.state.value.content!!.slides)
        assertFalse(vm.state.value.carousel)
        assertFalse("featured" in home.calls)
        vm.onShown()
        vm.onHidden()
        settings.home.value = HomeSettings(carousel = true)
        runQueued()
        assertNull("the carousel's place while it loads", vm.state.value.content!!.slides)
        vm.onShown()
        runQueued()
        assertEquals(3, vm.state.value.content!!.slides!!.size)
        settings.home.value = HomeSettings(carousel = false)
        runQueued()
        assertEquals("off at once", emptyList<Slide>(), vm.state.value.content!!.slides)
    }

    @Test
    fun rowsFollowTheirOrderAndHiddenRowsAreNotAsked() {
        settings.home.value =
            HomeSettings(
                rows =
                    listOf(
                        HomeRow(HomeRow.recentlyAdded(SHOWS.id)),
                        HomeRow(HomeRow.CONTINUE_WATCHING, shown = false),
                    ),
            )
        val vm = loaded()
        assertEquals(
            listOf(HomeRow.recentlyAdded(SHOWS.id), HomeRow.recentlyAdded(FILMS.id)),
            vm.state.value.content!!.order,
        )
        assertFalse("continue" in home.calls)
        settings.home.value = HomeSettings()
        runQueued()
        assertEquals(
            "at once",
            listOf(
                HomeRow.CONTINUE_WATCHING,
                HomeRow.recentlyAdded(FILMS.id),
                HomeRow.recentlyAdded(SHOWS.id),
            ),
            vm.state.value.content!!.order,
        )
        assertNull("its place while it loads", vm.state.value.content!!.continueWatching)
        vm.onShown()
        runQueued()
        assertEquals(2, vm.state.value.content!!.continueWatching!!.size)
    }

    @Test
    fun keepAShowAndHideWatchedGoToTheRequests() {
        val vm = loaded()
        assertEquals(365, home.keepDays)
        assertFalse(home.hideWatched)
        vm.onShown()
        runQueued()
        home.calls.clear()
        settings.home.value =
            HomeSettings(keepInContinueWatching = null, hideWatchedInRecentlyAdded = true)
        vm.onHidden()
        vm.onShown()
        runQueued()
        assertEquals(listOf("featured", "continue", "latest films", "latest shows"), home.calls)
        assertNull(home.keepDays)
        assertTrue(home.hideWatched)
    }

    @Test
    fun continueCardOpensItsDetailWhenNotPlayedDirectly() {
        settings.home.value = HomeSettings(playContinueWatchingDirectly = false)
        val vm = loaded()
        val (film, episode) = vm.state.value.content!!.continueWatching!!
        vm.play(film)
        vm.play(episode)
        assertEquals("f3", (opened[0] as Screen.Film).filmId)
        val show = opened[1] as Screen.Show
        assertEquals("s2" to "e1", show.showId to show.episodeId)
        assertTrue(opened.none { it is Screen.Player })
    }

    @Test
    fun backLeavesAtOnceWithoutAsking() {
        settings.home.value = HomeSettings(askBeforeLeaving = false)
        val vm = loaded()
        vm.back()
        assertFalse(vm.state.value.askExit)
        assertTrue(exited)
    }

    @Test
    fun aSettingChangeThatNeedsNoDataAsksNothing() {
        val vm = loaded()
        vm.onShown()
        runQueued()
        val calls = home.calls.size
        settings.home.value =
            HomeSettings(
                rows = listOf(HomeRow(HomeRow.recentlyAdded(SHOWS.id))),
                askBeforeLeaving = false,
            )
        vm.onHidden()
        vm.onShown()
        runQueued()
        assertEquals(calls, home.calls.size)
    }

    @Test
    fun aChangeOnTheServerAsksEverythingAgainWithoutTheLoadingState() {
        val vm = loaded()
        home.calls.clear()
        home.librariesAnswer = CompletableDeferred()
        home.latestAnswer = { Outcome.Success(listOf(item("new $it"), item("f4"))) }
        vm.refresh()
        runQueued()
        assertEquals(
            "the screen stays",
            listOf("f4"),
            vm.state.value.content!!.rows.first().items!!.map { it.id },
        )
        val added = Library("more", "Documentaries", LibraryKind.Films)
        home.librariesAnswer.complete(Outcome.Success(listOf(FILMS, SHOWS, added)))
        runQueued()
        val content = vm.state.value.content!!
        assertEquals(listOf(FILMS, SHOWS, added), content.libraries)
        assertEquals(listOf("new films", "f4"), content.rows.first().items!!.map { it.id })
        assertEquals(
            "a new library has its row",
            listOf("new more", "f4"),
            content.rows.last().items!!.map { it.id },
        )
        assertEquals(1, home.calls.count { it == "latest films" })
    }

    @Test
    fun aFailedRefreshKeepsHome() {
        val vm = loaded()
        val before = vm.state.value
        home.librariesAnswer = CompletableDeferred(Outcome.Failure(DataError.Unreachable))
        home.latestAnswer = { Outcome.Failure(DataError.Unreachable) }
        home.continueAnswer = Outcome.Failure(DataError.Unreachable)
        home.featuredAnswer = Outcome.Failure(DataError.Unreachable)
        vm.refresh()
        runQueued()
        assertEquals(before, vm.state.value)
    }
}

/** The test clock: what Robolectric's looper moves. */
private val UPTIME =
    object : AbstractLongTimeSource(DurationUnit.MILLISECONDS) {
        override fun read() = android.os.SystemClock.uptimeMillis()
    }
