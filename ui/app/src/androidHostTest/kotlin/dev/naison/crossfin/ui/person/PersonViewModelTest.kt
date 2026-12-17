package dev.naison.crossfin.ui.person

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Person
import dev.naison.crossfin.core.PersonCredit
import dev.naison.crossfin.ui.ACCOUNT
import dev.naison.crossfin.ui.FakeAccounts
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.SERVER
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.item
import dev.naison.crossfin.ui.show.FakeDetailsRepository
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

fun testPerson(
    films: List<PersonCredit> = listOf(PersonCredit(item("f2"), "Eumaeus", listOf(CreditType.Actor)), PersonCredit(item("f1"), null, listOf(CreditType.Director))),
    shows: List<PersonCredit> = emptyList(),
    episodes: List<PersonCredit> = listOf(PersonCredit(item("e1", ItemKind.Episode, seriesId = "show", season = 1, episode = 1), "Kevin", listOf(CreditType.GuestStar))),
) = Person(
    id = "p",
    name = "John Leguizamo",
    birthDate = Date(1960, 7, 22),
    deathDate = null,
    birthPlace = "Bogotá, Colombia",
    overview = "Biography",
    image = null,
    films = films,
    shows = shows,
    episodes = episodes,
)

@RunWith(RobolectricTestRunner::class)
class PersonViewModelTest {
    private val details = FakeDetailsRepository()
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val opened = mutableListOf<Screen>()
    private var replaced: List<Screen>? = null

    private val vm = ViewModelProvider.create(
        ViewModelStore(),
        viewModelFactory { initializer { PersonViewModel(details, accounts, FakeImages, "p", { opened += it }, { replaced = it }, {}) } },
    )[PersonViewModel::class]

    private val state get() = vm.state.value

    @Test
    fun rowsWithCardsInTheServerOrder() {
        idle()
        assertNull(state.person)
        details.personAnswer.complete(Outcome.Success(testPerson()))
        idle()
        val rows = state.person!!.rows
        // No TV shows: no row.
        assertEquals(listOf(CreditRow.Films, CreditRow.Episodes), rows.map { it.first })
        assertEquals(listOf("f2", "f1"), rows[0].second.map { it.id })
        assertEquals("Eumaeus", rows[0].second[0].character)
        assertEquals(listOf(CreditType.Director), rows[0].second[1].roles)
        assertEquals(listOf("person p"), details.calls)
    }

    @Test
    fun okOpensFilmsAndShowsButNotEpisodes() {
        details.personAnswer.complete(Outcome.Success(testPerson(shows = listOf(PersonCredit(item("s1", ItemKind.Series), null, listOf(CreditType.Actor))))))
        idle()
        val rows = state.person!!.rows.toMap()
        vm.open(rows.getValue(CreditRow.Films).first())
        vm.open(rows.getValue(CreditRow.Shows).first())
        vm.open(rows.getValue(CreditRow.Episodes).first())
        assertEquals(listOf(Screen.Film("f2"), Screen.Show("s1")), opened)
    }

    @Test
    fun serverUnreachableThenTryAgain() {
        details.personAnswer.complete(Outcome.Failure(DataError.Unreachable))
        idle()
        assertTrue(state.unreachable)
        details.personAnswer = CompletableDeferred(Outcome.Success(testPerson()))
        vm.retry()
        idle()
        assertFalse(state.unreachable)
        assertEquals("John Leguizamo", state.person?.name)
    }

    @Test
    fun sessionEndedOpensThePasswordForm() {
        details.personAnswer.complete(Outcome.Failure(DataError.Unauthorized))
        idle()
        assertEquals(listOf(Screen.Servers, Screen.Users(SERVER), Screen.Password(SERVER, "Alex", expired = true)), replaced)
    }
}
