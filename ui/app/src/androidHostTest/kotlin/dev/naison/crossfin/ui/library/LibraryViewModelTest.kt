package dev.naison.crossfin.ui.library

import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryFilters
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.LibrarySort
import dev.naison.crossfin.core.LibraryView
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Page
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.FILMS
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.SHOWS
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.item
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.runQueued
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import dev.naison.crossfin.ui.signin.SERVER
import dev.naison.crossfin.ui.withoutKnown
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LibraryViewModelTest {
    private val watchChanges = WatchChanges()
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val store = ViewModelStore()
    private val settings = FakeSettings()
    private val opened = mutableListOf<Screen>()
    private var replaced: List<Screen>? = null

    /** 1000 films "a000" to "z…", sorted; the sort names start with a, b, c… in turn. */
    private val sortNames = mutableMapOf<String, String>()
    private val films =
        (0 until 1000).map { film(it, "${'a' + it * 26 / 1000}${it.toString().padStart(3, '0')}") }
    private val library = FakeLibrary(films, sortNames)

    private fun film(
        i: Int,
        sortName: String,
        name: String = sortName,
        kind: ItemKind = ItemKind.Film,
    ): Item {
        sortNames["f$i"] = sortName
        return item("f$i", kind).copy(name = name)
    }

    private fun create(id: String = FILMS.id): LibraryViewModel =
        newViewModel(store) {
            LibraryViewModel(
                library,
                accounts,
                FakeImages,
                watchChanges,
                settings,
                id,
                listOf(FILMS, SHOWS),
                { opened += it },
                { replaced = it },
                {},
            )
        }

    private val LibraryViewModel.posters
        get() = state.value.posters!!

    private fun loadedRange(vm: LibraryViewModel) =
        vm.posters.indices.filter { vm.posters[it] != null }.let { it.first()..it.last() }

    @Test
    fun firstPageThenTheNextOnesAsTheGridShowsThem() {
        library.gate = CompletableDeferred()
        library.lettersGate = CompletableDeferred()
        val vm = create()
        runQueued()
        assertNull("loading", vm.state.value.posters)
        assertEquals("the tabs are there at once", listOf(FILMS, SHOWS), vm.state.value.libraries)
        library.gate.complete(Unit)
        runQueued()
        assertNull("the grid shows before the rail", vm.state.value.letters)
        library.lettersGate.complete(Unit)
        runQueued()
        assertEquals('X', vm.state.value.letters!!.letterAt(900))
        assertEquals(1000, vm.posters.size)
        assertEquals(0 until PAGE, loadedRange(vm))
        assertEquals(listOf(0), library.asked)

        vm.show(0, 23)
        runQueued()
        assertEquals("the first screen is in the first page", listOf(0), library.asked)
        vm.show(56, 79)
        runQueued()
        assertEquals("the next page before the grid reaches it", listOf(0, PAGE), library.asked)
        assertEquals(0 until 2 * PAGE, loadedRange(vm))
        vm.show(56, 79)
        runQueued()
        assertEquals("nothing asked twice", listOf(0, PAGE), library.asked)
    }

    @Test
    fun aFailedPageShowsTheToastThenIsAskedAgain() {
        library.failing += PAGE
        val vm = create()
        runQueued()
        vm.show(56, 79)
        runQueued()
        assertTrue(vm.state.value.nextPageFailed)
        assertNull(vm.posters[PAGE])
        vm.toastShown()
        assertFalse(vm.state.value.nextPageFailed)

        library.failing.clear()
        vm.show(56, 79)
        runQueued()
        assertEquals(
            "the grid moving does not ask a failed page again",
            listOf(0, PAGE),
            library.asked,
        )
        vm.need(PAGE)
        runQueued()
        assertEquals("the focus reaching it does", listOf(0, PAGE, PAGE), library.asked)
        assertEquals(0 until 2 * PAGE, loadedRange(vm))
        assertFalse(vm.state.value.nextPageFailed)
    }

    @Test
    fun emptyLibrary() {
        library.items = emptyList()
        val vm = create()
        runQueued()
        assertEquals(emptyList<ItemCard?>(), vm.posters)
        assertTrue(LETTERS.all { vm.state.value.letters!!.isEmpty(it) })
        vm.show(0, 0)
        runQueued()
        assertEquals(listOf(0), library.asked)
    }

    @Test
    fun unreachableThenRetry() {
        library.unreachable = true
        val vm = create()
        runQueued()
        assertTrue(vm.state.value.unreachable)
        library.unreachable = false
        vm.retry()
        assertFalse(vm.state.value.unreachable)
        runQueued()
        assertEquals(1000, vm.posters.size)
    }

    @Test
    fun aSortIsAskedAgainWithoutTheRailAndKept() {
        val vm = create()
        runQueued()
        vm.openSort()
        vm.openSort(SortPage.Sort)
        library.gate = CompletableDeferred()
        vm.sortBy(LibrarySort.Rating)
        assertEquals("back to the lines", SortPage.Main, vm.state.value.sortPage)
        assertNull("the grid starts again", vm.state.value.posters)
        library.gate.complete(Unit)
        runQueued()
        assertEquals(LibraryView(LibrarySort.Rating), library.askedViews.last())
        assertNull(vm.state.value.letters)
        assertEquals("no rail asked for it", listOf(LibraryView()), library.askedRails)
        vm.show(56, 79)
        runQueued()
        assertEquals(
            "the next pages too",
            LibraryView(LibrarySort.Rating),
            library.askedViews.last(),
        )
        vm.closeSort()
        assertNull(vm.state.value.sortPage)

        store.clear()
        library.askedViews.clear()
        val again = create()
        runQueued()
        assertEquals("kept for the next time", LibrarySort.Rating, again.state.value.view.sort)
        assertEquals(listOf(LibraryView(LibrarySort.Rating)), library.askedViews)
    }

    @Test
    fun filtersAddUpAndTheWindowStaysOnItsCheckboxes() {
        library.matching = { view -> if ("Drama" in view.genres) films.take(10) else films }
        val vm = create()
        runQueued()
        vm.openSort(SortPage.Genre)
        vm.toggleGenre("Drama")
        vm.toggleGenre("Comedy")
        vm.toggleGenre("Comedy")
        vm.toggleDecade(1990)
        assertEquals(SortPage.Genre, vm.state.value.sortPage)
        vm.filterWatched(false)
        runQueued()
        val view = LibraryView(watched = false, genres = setOf("Drama"), decades = setOf(1990))
        assertEquals(view, vm.state.value.view)
        assertEquals("one a line of the window", 3, view.filterCount)
        assertEquals(10, vm.posters.size)
        assertEquals("the letters follow the filters", view, library.askedRails.last())
        assertTrue(vm.state.value.letters!!.isEmpty('S'))
    }

    @Test
    fun resetTheFiltersKeepsTheSortAndResetDoesNot() {
        library.matching = { view -> if (view.filterCount > 0) emptyList() else films }
        val vm = create()
        runQueued()
        vm.sortBy(LibrarySort.ReleaseDate)
        vm.toggleGenre("Drama")
        runQueued()
        assertTrue(vm.state.value.noMatch)
        vm.resetFilters()
        runQueued()
        assertEquals(LibraryView(LibrarySort.ReleaseDate), vm.state.value.view)
        assertFalse(vm.state.value.noMatch)
        vm.resetView()
        runQueued()
        assertEquals(LibraryView(), vm.state.value.view)
        assertTrue("the rail is back", vm.state.value.letters != null)
    }

    @Test
    fun eachLibraryHasItsOwnSortAndFilters() {
        val vm = create()
        runQueued()
        vm.toggleGenre("Drama")
        runQueued()
        vm.openLibrary(SHOWS)
        assertEquals("the badge goes with its library", 0, vm.state.value.view.filterCount)
        runQueued()
        assertEquals(LibraryView(), library.askedViews.last())
        vm.openLibrary(FILMS)
        runQueued()
        assertEquals(LibraryView(genres = setOf("Drama")), library.askedViews.last())
    }

    @Test
    fun theWindowAsksTheGenresAndOffersNoneWhenTheyFail() {
        library.filters = Outcome.Failure(DataError.Unreachable)
        val vm = create()
        runQueued()
        assertNull("only once it opens", vm.state.value.filters)
        vm.openSort()
        runQueued()
        assertEquals(LibraryFilters(), vm.state.value.filters)
        assertFalse(vm.state.value.unreachable)
        vm.closeSort()
        library.filters = Outcome.Success(LibraryFilters(listOf("Drama"), listOf(1990)))
        vm.openSort()
        runQueued()
        assertEquals(LibraryFilters(listOf("Drama"), listOf(1990)), vm.state.value.filters)
    }

    @Test
    fun anUnreachableServerClosesTheWindow() {
        val vm = create()
        runQueued()
        vm.openSort()
        library.unreachable = true
        vm.toggleGenre("Drama")
        runQueued()
        assertTrue(vm.state.value.unreachable)
        assertNull(vm.state.value.sortPage)
        library.unreachable = false
        vm.retry()
        runQueued()
        assertEquals(setOf("Drama"), library.askedViews.last().genres)
    }

    @Test
    fun anEndedSignInOpensThePasswordForm() {
        val ended =
            object : LibraryRepository by library {
                override suspend fun items(
                    library: Library,
                    view: LibraryView,
                    startIndex: Int,
                    limit: Int,
                ): Outcome<Page<Item>> = Outcome.Failure(DataError.Unauthorized)
            }
        newViewModel(store) {
            LibraryViewModel(
                ended,
                accounts,
                FakeImages,
                watchChanges,
                settings,
                FILMS.id,
                listOf(FILMS, SHOWS),
                {},
                { replaced = it },
                {},
            )
        }
        runQueued()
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
    fun aLetterFarAwayLoadsOnlyItsPageThenPagingWorksBothWays() {
        val vm = create()
        runQueued()
        val letters = vm.state.value.letters!!
        val atS = letters.indexOf('S')
        assertEquals(films.indexOfFirst { it.name.startsWith("s") }, atS)
        val page = atS / PAGE
        // The grid jumps: its screen starts at the row of the letter's first title.
        val first = atS - atS % 8
        vm.show(first, first + 23)
        runQueued()
        assertTrue(page * PAGE in library.asked)
        // The page before it may come with it, loaded ahead; none of the others in between.
        assertTrue("no page in between", library.asked.none { it in PAGE until (page - 1) * PAGE })
        assertTrue(vm.posters[atS] != null)

        // Up from there: the page before; down: the page after.
        vm.show(page * PAGE - 8, page * PAGE + 15)
        runQueued()
        assertTrue((page - 1) * PAGE in library.asked)
        vm.show((page + 1) * PAGE - 16, (page + 1) * PAGE + 7)
        runQueued()
        assertTrue((page + 1) * PAGE in library.asked)
        assertTrue(((page - 1) * PAGE until (page + 2) * PAGE).all { vm.posters[it] != null })
        assertEquals("pages asked once each", library.asked.distinct(), library.asked)
    }

    @Test
    fun theMarkedLetterComesFromTheServersOrder() {
        library.items =
            listOf(
                film(0, "007 spectre", "007 Spectre"),
                film(1, "12 angry men", "12 Angry Men"),
                film(2, "americans", "The Americans", ItemKind.Show),
                film(3, "andor", "Andor", ItemKind.Show),
                film(4, "matrix", "The Matrix"),
                film(5, "zodiac", "Zodiac"),
            )
        val vm = create()
        runQueued()
        val letters = vm.state.value.letters!!
        assertEquals(listOf('#', '#', 'A', 'A', 'M', 'Z'), (0..5).map { letters.letterAt(it) })
        assertEquals("“The Americans” is under A", 2, letters.indexOf('A'))
        assertEquals(listOf('#', 'A', 'M', 'Z'), LETTERS.filterNot { letters.isEmpty(it) })
        assertEquals(
            "a letter with no title points at the next one",
            letters.indexOf('M'),
            letters.indexOf('B'),
        )
    }

    @Test
    fun noDigitTitleLeavesHashEmpty() {
        library.items = listOf(film(0, "abyss"), film(1, "zodiac"))
        val vm = create()
        runQueued()
        val letters = vm.state.value.letters!!
        assertTrue(letters.isEmpty('#'))
        assertEquals('A', letters.letterAt(0))
        assertEquals('Z', letters.letterAt(1))
    }

    @Test
    fun postersOpenTheirDetailAndShowTheirMarks() {
        library.items =
            listOf(
                film(0, "a film")
                    .copy(
                        watch =
                            WatchState(
                                watched = true,
                                position = kotlin.time.Duration.ZERO,
                                unwatchedCount = null,
                                lastPlayed = null,
                            ),
                    ),
                film(1, "a show", kind = ItemKind.Show)
                    .copy(watch = WatchState(false, kotlin.time.Duration.ZERO, 4, null)),
                film(2, "b show", kind = ItemKind.Show)
                    .copy(watch = WatchState(true, kotlin.time.Duration.ZERO, 0, null)),
            )
        val vm = create()
        runQueued()
        val (film, show, seen) = vm.posters.map { it!! }
        assertTrue(film.watched)
        assertEquals(4, show.remaining)
        assertEquals(
            "all watched: the check mark, no count",
            null to true,
            seen.remaining to seen.watched,
        )
        vm.open(film)
        vm.open(show)
        assertEquals(
            listOf(Screen.Film("f0", knownAt = 0), Screen.Show("f1")),
            opened.map { it.withoutKnown() },
        )
    }

    @Test
    fun aTabOpensItsLibraryInTheSameScreen() {
        val vm = create()
        runQueued()
        library.asked.clear()
        library.gate = CompletableDeferred()
        vm.openLibrary(SHOWS)
        assertEquals(SHOWS.id, vm.state.value.libraryId)
        assertNull("loading", vm.state.value.posters)
        assertEquals("the tabs stay", listOf(FILMS, SHOWS), vm.state.value.libraries)
        library.gate.complete(Unit)
        runQueued()
        assertEquals(listOf(0), library.asked)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun aPageOfTheLibraryLeftIsDropped() {
        val vm = create()
        runQueued()
        val late = CompletableDeferred<Unit>()
        library.pageGates[PAGE] = late
        vm.show(56, 79) // the second page of Films, still loading
        runQueued()
        library.items = films.take(10).map { it.copy(id = "s" + it.id) }
        vm.openLibrary(SHOWS)
        runQueued()
        late.complete(Unit)
        runQueued()
        assertEquals("only the Séries titles", 10, vm.posters.size)
        assertTrue(vm.posters.all { it!!.id.startsWith("s") })
    }

    @Test
    fun aFailedRailLeavesTheGridAndAsksEachLetterWhenPressed() {
        library.lettersFail = true
        val vm = create()
        runQueued()
        assertFalse("no full-screen error", vm.state.value.unreachable)
        assertTrue(vm.state.value.lettersFailed)
        assertNull(vm.state.value.letters)
        assertEquals(1000, vm.posters.size)
        val atS = kotlinx.coroutines.runBlocking { vm.indexOfLetter('S') }
        assertEquals(films.indexOfFirst { it.name.startsWith("s") }, atS)
        assertEquals(listOf('S'), library.askedLetters)
    }

    @Test
    fun theRailAnswersFromItsStartsWhenItHasThem() {
        val vm = create()
        runQueued()
        val atS = kotlinx.coroutines.runBlocking { vm.indexOfLetter('S') }
        assertEquals(films.indexOfFirst { it.name.startsWith("s") }, atS)
        assertTrue(library.askedLetters.isEmpty())
    }

    @Test
    fun aTitleAddedOnTheServerAppearsAndThePagesFarAwayAreAskedOnceNear() {
        val vm = create()
        runQueued()
        for (page in 1..4) vm.show(page * PAGE, page * PAGE + 23)
        vm.show(0, 23)
        runQueued()
        library.asked.clear()
        library.items = listOf(film(5000, "a")) + films
        library.gate = CompletableDeferred()
        vm.refresh()
        runQueued()
        assertEquals("the titles stay", "f0", vm.posters[0]?.id)
        library.gate.complete(Unit)
        runQueued()
        assertEquals(1001, vm.posters.size)
        assertEquals(listOf("f5000", "f0"), vm.posters.take(2).map { it?.id })
        assertEquals("only the page on screen", listOf(0), library.asked)
        assertEquals(
            "the letters follow",
            library.items.indexOfFirst { it.name.startsWith("s") },
            vm.state.value.letters!!.indexOf('S'),
        )
        vm.show(4 * PAGE, 4 * PAGE + 23)
        runQueued()
        assertEquals(library.items[4 * PAGE].id, vm.posters[4 * PAGE]?.id)
    }

    @Test
    fun titlesRemovedOnTheServerGo() {
        val vm = create()
        runQueued()
        vm.show(900, 923)
        runQueued()
        library.items = films.take(500)
        vm.refresh()
        runQueued()
        assertEquals(500, vm.posters.size)
        vm.show(480, 499)
        runQueued()
        assertEquals("f499", vm.posters.last()?.id)
    }

    @Test
    fun theFirstTitleOfAnEmptyLibraryAppears() {
        library.items = emptyList()
        val vm = create()
        runQueued()
        library.items = films.take(1)
        vm.refresh()
        runQueued()
        assertEquals(listOf("f0"), vm.posters.map { it?.id })
    }

    @Test
    fun aFailedRefreshKeepsTheTitlesWithoutToast() {
        val vm = create()
        runQueued()
        val before = vm.state.value
        library.unreachable = true
        vm.refresh()
        runQueued()
        assertEquals(before, vm.state.value)
    }
}
