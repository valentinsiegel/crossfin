package dev.naison.crossfin.ui.search

import androidx.lifecycle.ViewModelStore
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Page
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.item
import dev.naison.crossfin.ui.newViewModel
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

/** [SearchRepository] whose calls wait until the test answers them. */
class FakeSearch : SearchRepository {
    val calls = mutableListOf<Pair<String, SearchKind>>()
    private val waiting =
        mutableListOf<Pair<Pair<String, SearchKind>, CompletableDeferred<Outcome<Page<Item>>>>>()

    override suspend fun search(text: String, kind: SearchKind, limit: Int): Outcome<Page<Item>> {
        calls += text to kind
        val answer = CompletableDeferred<Outcome<Page<Item>>>()
        waiting += (text to kind) to answer
        return answer.await()
    }

    /** Answers the calls waiting for [text], for every kind. */
    fun reply(text: String, answer: (SearchKind) -> Outcome<Page<Item>>) {
        waiting.removeAll { (call, deferred) ->
            (call.first == text).also { if (it) deferred.complete(answer(call.second)) }
        }
    }
}

fun page(vararg items: Item, total: Int = items.size): Outcome<Page<Item>> =
    Outcome.Success(Page(items.toList(), 0, total))

@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    private val search = FakeSearch()
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val store = ViewModelStore()
    private val opened = mutableListOf<Screen>()
    private var replaced: List<Screen>? = null

    private val vm =
        newViewModel(store) {
            SearchViewModel(search, accounts, FakeImages, { opened += it }, { replaced = it }, {})
        }

    private val state
        get() = vm.state.value

    private fun searched(text: String) = search.calls.filter { it.first == text }.map { it.second }

    /** A film for every kind but people, which find nobody. */
    private val oneFilm: (SearchKind) -> Outcome<Page<Item>> = {
        if (it == SearchKind.Movies) page(item("f1"), total = 8) else page()
    }

    @Test
    fun typingSearchesEveryKindAndDeletingSearchesAgain() {
        vm.type("b")
        vm.type("l")
        runQueued()
        assertEquals("bl", state.query)
        assertNull("searching", state.rows)
        assertEquals(SearchKind.entries, searched("bl"))
        search.reply("bl", oneFilm)
        runQueued()
        assertEquals(
            listOf(
                ResultRow(
                    SearchKind.Movies,
                    8,
                    listOf(
                        ItemCard(
                            "f1",
                            "f1",
                            "url:f1",
                            ImageKind.Film,
                            open = Screen.Film("f1", known = item("f1")),
                        ),
                    ),
                ),
            ),
            state.rows,
        )

        vm.delete()
        runQueued()
        assertEquals("b", state.query)
        assertNull(state.rows)
        assertEquals(2 * SearchKind.entries.size, searched("b").size)
    }

    @Test
    fun spacesAtTheEndsAreTypedButNotSearched() {
        vm.type(" ")
        runQueued()
        assertEquals(" ", state.query)
        assertTrue("nothing searched: the hint stays", search.calls.isEmpty())
        vm.type("a")
        vm.type(" ")
        runQueued()
        assertEquals(" a ", state.query)
        assertEquals(SearchKind.entries, searched("a"))
        assertEquals(
            "the trailing space starts no search",
            SearchKind.entries.size,
            search.calls.size,
        )
        vm.type("b")
        runQueued()
        assertEquals(SearchKind.entries, searched("a b"))
    }

    @Test
    fun aNewKeyPressCancelsTheSearchInFlight() {
        vm.type("b")
        runQueued()
        vm.type("l")
        runQueued()
        search.reply("b") { page(item("late")) }
        runQueued()
        assertNull("the answer for \"b\" is dropped: still searching \"bl\"", state.rows)
        search.reply("bl", oneFilm)
        runQueued()
        assertEquals(listOf("f1"), state.rows!!.flatMap { row -> row.cards.map { it.id } })
    }

    @Test
    fun aKindThatFailsIsLeftOut() {
        vm.type("x")
        runQueued()
        search.reply("x") {
            when (it) {
                SearchKind.Movies -> Outcome.Failure(DataError.Unreachable)
                SearchKind.Shows -> page(item("s1", ItemKind.Series, unplayed = 3), total = 3)
                else -> page()
            }
        }
        runQueued()
        assertFalse(state.unreachable)
        val row = state.rows!!.single()
        assertEquals(SearchKind.Shows, row.kind)
        assertEquals(3, row.cards.single().remaining)
    }

    @Test
    fun everyKindFailingShowsTheErrorThenTryAgainSearchesAgain() {
        vm.type("x")
        runQueued()
        search.reply("x") { Outcome.Failure(DataError.Unreachable) }
        runQueued()
        assertTrue(state.unreachable)

        vm.retry()
        runQueued()
        assertFalse(state.unreachable)
        assertNull(state.rows)
        assertEquals(2 * SearchKind.entries.size, searched("x").size)
    }

    @Test
    fun everyKindFailingForAnotherReasonShowsCantSearchThenTheNextKeySearchesAgain() {
        vm.type("x")
        runQueued()
        search.reply("x") { Outcome.Failure(DataError.Unexpected) }
        runQueued()
        // Board SeErr, not the full-screen error.
        assertFalse(state.unreachable)
        assertTrue(state.failed)
        assertEquals(emptyList<ResultRow>(), state.rows)
        // A space leaves the text searched the same: it still searches again (HandNew14).
        vm.type(" ")
        runQueued()
        assertFalse(state.failed)
        assertNull(state.rows)
        assertEquals(SearchKind.entries + SearchKind.entries, searched("x"))
        search.reply("x", oneFilm)
        runQueued()
        assertEquals(1, state.rows?.size)
    }

    @Test
    fun someKindsFailingWithNoResultShowNoResult() {
        vm.type("x")
        runQueued()
        search.reply("x") {
            if (it == SearchKind.People) page() else Outcome.Failure(DataError.Unexpected)
        }
        runQueued()
        assertFalse(state.failed)
        assertEquals(emptyList<ResultRow>(), state.rows)
    }

    @Test
    fun anEndedSignInOpensThePasswordForm() {
        vm.type("x")
        runQueued()
        search.reply("x") {
            if (it == SearchKind.People) Outcome.Failure(DataError.Unauthorized) else page()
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
    fun nothingFound() {
        vm.type("x")
        runQueued()
        search.reply("x") { page() }
        runQueued()
        assertEquals(emptyList<ResultRow>(), state.rows)
        assertFalse(state.unreachable)
    }

    @Test
    fun deletingEverythingGoesBackToTheHint() {
        vm.type("a")
        runQueued()
        vm.delete()
        runQueued()
        search.reply("a", oneFilm)
        runQueued()
        assertEquals("", state.query)
        assertEquals(emptyList<ResultRow>(), state.rows)
        vm.delete()
        runQueued()
        assertEquals(
            "Delete on an empty text does nothing",
            SearchKind.entries.size,
            search.calls.size,
        )
    }

    @Test
    fun okOpensFilmsShowsPeopleAndEpisodesOnTheirShow() {
        vm.type("x")
        runQueued()
        search.reply("x") {
            when (it) {
                SearchKind.Movies -> page(item("f1"))
                SearchKind.Shows -> page(item("s1", ItemKind.Series))
                SearchKind.Episodes ->
                    page(
                        item(
                            "e1",
                            ItemKind.Episode,
                            seriesId = "s1",
                            season = 1,
                            episode = 3,
                            seasonId = "season1",
                        ),
                    )
                SearchKind.People -> page(item("p1", ItemKind.Person))
            }
        }
        runQueued()
        val cards = state.rows!!.map { it.cards.single() }
        cards.forEach(vm::open)
        // Each screen gets what the card knows (HandNew13); an episode opens its show on it
        // (HandNew14).
        val screens =
            listOf(
                Screen.Film("f1", knownAt = 0),
                Screen.Show("s1"),
                Screen.Show("s1", "e1", "season1", 1, logoKnown = false),
                Screen.Person("p1"),
            )
        assertEquals(screens, opened.map { it.withoutKnown() })
        assertEquals("f1", (opened[0] as Screen.Film).known?.id)
        assertEquals(Screen.Person("p1", "p1", "url:p1"), opened[3])
        val episode = cards[2]
        assertEquals(
            Triple(1, 3, "Show s1"),
            Triple(episode.season, episode.episode, episode.showName),
        )
    }

    @Test
    fun aChangeOnTheServerSearchesAgainWithoutTheLoadingState() {
        vm.type("b")
        runQueued()
        search.reply("b", oneFilm)
        runQueued()
        vm.refresh()
        runQueued()
        assertEquals("the results stay", listOf("f1"), state.rows!!.single().cards.map { it.id })
        search.reply("b") { if (it == SearchKind.Movies) page(item("f0"), item("f1")) else page() }
        runQueued()
        assertEquals(listOf("f0", "f1"), state.rows!!.single().cards.map { it.id })
        val before = state
        vm.refresh()
        runQueued()
        search.reply("b") { Outcome.Failure(DataError.Unreachable) }
        runQueued()
        assertEquals("a failure keeps them", before, state)
    }
}
