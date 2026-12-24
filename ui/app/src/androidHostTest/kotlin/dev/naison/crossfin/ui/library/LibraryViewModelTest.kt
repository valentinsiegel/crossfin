package dev.naison.crossfin.ui.library

import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.LetterStart
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Page
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.FILMS
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.SHOWS
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.item
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.played
import dev.naison.crossfin.ui.runQueued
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

/**
 * [LibraryRepository] over [items], sorted by sort name as the server does: the name, or the one
 * given in [sortNames] by item id. [failing]: start indexes that fail.
 */
class FakeLibrary(var items: List<Item>, private val sortNames: Map<String, String> = emptyMap()) :
    LibraryRepository {
    /** Pages wait for it: replace it with an uncompleted one to hold them. */
    var gate = CompletableDeferred(Unit)

    /** A page whose start index is here waits for its own answer too. */
    val pageGates = mutableMapOf<Int, CompletableDeferred<Unit>>()

    /** The rail waits for it. */
    var lettersGate = CompletableDeferred(Unit)
    var lettersFail = false
    val asked = mutableListOf<Int>()
    val askedLetters = mutableListOf<Char>()
    val failing = mutableSetOf<Int>()
    var unreachable = false

    override suspend fun items(
        libraryId: String,
        startIndex: Int,
        limit: Int,
    ): Outcome<Page<Item>> {
        asked += startIndex
        gate.await()
        pageGates[startIndex]?.await()
        if (unreachable || startIndex in failing) return Outcome.Failure(DataError.Unreachable)
        return Outcome.Success(Page(items.drop(startIndex).take(limit), startIndex, items.size))
    }

    /** As the server: the number of titles whose sort name sorts before the letter. */
    override suspend fun indexOfLetter(libraryId: String, letter: Char): Outcome<Int> {
        askedLetters += letter
        return if (unreachable) Outcome.Failure(DataError.Unreachable)
        else
            Outcome.Success(
                if (letter == '#') 0 else items.count { it.sortKey < letter.lowercase() },
            )
    }

    override suspend fun letterStarts(libraryId: String): Outcome<List<LetterStart>> =
        if (lettersGate.await() == Unit && (unreachable || lettersFail))
            Outcome.Failure(DataError.Unreachable)
        else
            Outcome.Success(
                (listOf('#') + ('A'..'Z')).map { letter ->
                    val names = items.map { it.sortKey }
                    if (letter == '#') LetterStart(letter, 0, names.any { !it.first().isLetter() })
                    else
                        LetterStart(
                            letter,
                            names.count { it < letter.lowercase() },
                            names.any { it.startsWith(letter.lowercase()) },
                        )
                },
            )

    private val Item.sortKey
        get() = (sortNames[id] ?: name).lowercase()
}

@RunWith(RobolectricTestRunner::class)
class LibraryViewModelTest {
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val store = ViewModelStore()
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
        kind: ItemKind = ItemKind.Movie,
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
    fun anEndedSignInOpensThePasswordForm() {
        val ended =
            object : LibraryRepository by library {
                override suspend fun items(
                    libraryId: String,
                    startIndex: Int,
                    limit: Int,
                ): Outcome<Page<Item>> = Outcome.Failure(DataError.Unauthorized)
            }
        newViewModel(store) {
            LibraryViewModel(
                ended,
                accounts,
                FakeImages,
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
                film(2, "americans", "The Americans", ItemKind.Series),
                film(3, "andor", "Andor", ItemKind.Series),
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
                                played = true,
                                position = kotlin.time.Duration.ZERO,
                                unplayedCount = null,
                                lastPlayed = null,
                            ),
                    ),
                film(1, "a show", kind = ItemKind.Series)
                    .copy(watch = WatchState(false, kotlin.time.Duration.ZERO, 4, null)),
                film(2, "b show", kind = ItemKind.Series)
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
