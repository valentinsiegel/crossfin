package dev.naison.crossfin.ui.search

import android.os.Looper
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Page
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.ui.ACCOUNT
import dev.naison.crossfin.ui.FakeAccounts
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.SERVER
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.item
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** [SearchRepository] whose calls wait until the test answers them. */
class FakeSearch : SearchRepository {
    val calls = mutableListOf<Pair<String, SearchKind>>()
    private val waiting = mutableListOf<Pair<Pair<String, SearchKind>, CompletableDeferred<Outcome<Page<Item>>>>>()

    override suspend fun search(text: String, kind: SearchKind, limit: Int): Outcome<Page<Item>> {
        calls += text to kind
        val answer = CompletableDeferred<Outcome<Page<Item>>>()
        waiting += (text to kind) to answer
        return answer.await()
    }

    /** Answers the calls waiting for [text], for every kind. */
    fun reply(text: String, answer: (SearchKind) -> Outcome<Page<Item>>) {
        waiting.removeAll { (call, deferred) -> (call.first == text).also { if (it) deferred.complete(answer(call.second)) } }
    }
}

fun page(vararg items: Item, total: Int = items.size): Outcome<Page<Item>> = Outcome.Success(Page(items.toList(), 0, total))

@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    private val search = FakeSearch()
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val store = ViewModelStore()
    private val opened = mutableListOf<Screen>()
    private var replaced: List<Screen>? = null

    private val vm = ViewModelProvider.create(
        store,
        viewModelFactory { initializer { SearchViewModel(search, accounts, FakeImages, { opened += it }, { replaced = it }) } },
    )[SearchViewModel::class]

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    private val state get() = vm.state.value

    private fun searched(text: String) = search.calls.filter { it.first == text }.map { it.second }

    /** A film for every kind but people, which find nobody. */
    private val oneFilm: (SearchKind) -> Outcome<Page<Item>> = { if (it == SearchKind.Movies) page(item("f1"), total = 8) else page() }

    @Test
    fun typingSearchesEveryKindAndDeletingSearchesAgain() {
        vm.type("b")
        vm.type("l")
        idle()
        assertEquals("bl", state.query)
        assertNull("searching", state.rows)
        assertEquals(SearchKind.entries, searched("bl"))
        search.reply("bl", oneFilm)
        idle()
        assertEquals(listOf(ResultRow(SearchKind.Movies, 8, listOf(ResultCard("f1", "f1", "url:f1", open = Screen.Film("f1"))))), state.rows)

        vm.delete()
        idle()
        assertEquals("b", state.query)
        assertNull(state.rows)
        assertEquals(2 * SearchKind.entries.size, searched("b").size)
    }

    @Test
    fun spacesAtTheEndsAreTypedButNotSearched() {
        vm.type(" ")
        idle()
        assertEquals(" ", state.query)
        assertTrue("nothing searched: the hint stays", search.calls.isEmpty())
        vm.type("a")
        vm.type(" ")
        idle()
        assertEquals(" a ", state.query)
        assertEquals(SearchKind.entries, searched("a"))
        assertEquals("the trailing space starts no search", SearchKind.entries.size, search.calls.size)
        vm.type("b")
        idle()
        assertEquals(SearchKind.entries, searched("a b"))
    }

    @Test
    fun aNewKeyPressCancelsTheSearchInFlight() {
        vm.type("b")
        idle()
        vm.type("l")
        idle()
        search.reply("b") { page(item("late")) }
        idle()
        assertNull("the answer for \"b\" is dropped: still searching \"bl\"", state.rows)
        search.reply("bl", oneFilm)
        idle()
        assertEquals(listOf("f1"), state.rows!!.flatMap { row -> row.cards.map { it.id } })
    }

    @Test
    fun aKindThatFailsIsLeftOut() {
        vm.type("x")
        idle()
        search.reply("x") {
            when (it) {
                SearchKind.Movies -> Outcome.Failure(DataError.Unreachable)
                SearchKind.Shows -> page(item("s1", ItemKind.Series, unplayed = 3), total = 3)
                else -> page()
            }
        }
        idle()
        assertFalse(state.unreachable)
        val row = state.rows!!.single()
        assertEquals(SearchKind.Shows, row.kind)
        assertEquals(3, row.cards.single().remaining)
    }

    @Test
    fun everyKindFailingShowsTheErrorThenTryAgainSearchesAgain() {
        vm.type("x")
        idle()
        search.reply("x") { Outcome.Failure(DataError.Unreachable) }
        idle()
        assertTrue(state.unreachable)

        vm.retry()
        idle()
        assertFalse(state.unreachable)
        assertNull(state.rows)
        assertEquals(2 * SearchKind.entries.size, searched("x").size)
    }

    @Test
    fun otherFailuresWithNoResultShowNoResultNotTheError() {
        vm.type("x")
        idle()
        search.reply("x") { Outcome.Failure(DataError.Unexpected) }
        idle()
        assertFalse(state.unreachable)
        assertEquals(emptyList<ResultRow>(), state.rows)
    }

    @Test
    fun anEndedSignInOpensThePasswordForm() {
        vm.type("x")
        idle()
        search.reply("x") { if (it == SearchKind.People) Outcome.Failure(DataError.Unauthorized) else page() }
        idle()
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER), Screen.Password(SERVER, "Alex", expired = true)), replaced)
    }

    @Test
    fun nothingFound() {
        vm.type("x")
        idle()
        search.reply("x") { page() }
        idle()
        assertEquals(emptyList<ResultRow>(), state.rows)
        assertFalse(state.unreachable)
    }

    @Test
    fun deletingEverythingGoesBackToTheHint() {
        vm.type("a")
        idle()
        vm.delete()
        idle()
        search.reply("a", oneFilm)
        idle()
        assertEquals("", state.query)
        assertEquals(emptyList<ResultRow>(), state.rows)
        vm.delete()
        idle()
        assertEquals("Delete on an empty text does nothing", SearchKind.entries.size, search.calls.size)
    }

    @Test
    fun okOpensFilmsShowsAndPeopleButNotEpisodes() {
        vm.type("x")
        idle()
        search.reply("x") {
            when (it) {
                SearchKind.Movies -> page(item("f1"))
                SearchKind.Shows -> page(item("s1", ItemKind.Series))
                SearchKind.Episodes -> page(item("e1", ItemKind.Episode, seriesId = "s1", season = 1, episode = 3))
                SearchKind.People -> page(item("p1", ItemKind.Person))
            }
        }
        idle()
        val cards = state.rows!!.map { it.cards.single() }
        cards.forEach(vm::open)
        assertEquals(listOf(Screen.Film("f1"), Screen.Show("s1"), Screen.Person("p1")), opened)
        val episode = cards[2]
        assertEquals(Triple(1, 3, "Show s1"), Triple(episode.season, episode.episode, episode.showName))
    }
}
