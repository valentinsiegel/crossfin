package dev.naison.crossfin.ui.person

import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Person
import dev.naison.crossfin.core.PersonCredit
import dev.naison.crossfin.ui.FakeImages
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.item
import dev.naison.crossfin.ui.newViewModel
import dev.naison.crossfin.ui.show.FakeDetailsRepository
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

fun testPerson(
    films: List<PersonCredit> =
        listOf(
            PersonCredit(item("f2"), "Eumaeus", listOf(CreditType.Actor)),
            PersonCredit(item("f1"), null, listOf(CreditType.Director)),
        ),
    shows: List<PersonCredit> = emptyList(),
    episodes: List<PersonCredit> =
        listOf(
            PersonCredit(
                item("e1", ItemKind.Episode, seriesId = "show", season = 1, episode = 1),
                "Kevin",
                listOf(CreditType.GuestStar),
            ),
        ),
) =
    Person(
        id = "p",
        name = "John Leguizamo",
        birthDate = Date(1960, 7, 22),
        birthPlace = "Bogotá, Colombia",
        overview = "Biography",
        image = null,
        films = films,
        shows = shows,
        episodes = episodes,
    )

@RunWith(RobolectricTestRunner::class)
class PersonViewModelTest {
    private val watchChanges = WatchChanges()
    private val details = FakeDetailsRepository()
    private val accounts = FakeAccounts().apply { currentAccount.value = ACCOUNT }
    private val opened = mutableListOf<Screen>()
    private var replaced: List<Screen>? = null

    private val vm = newViewModel {
        PersonViewModel(
            details,
            accounts,
            FakeImages,
            watchChanges,
            "p",
            null,
            null,
            { opened += it },
            { replaced = it },
            {},
        )
    }

    private val state
        get() = vm.state.value

    @Test
    fun rowsWithCardsInTheServerOrder() {
        idle()
        assertNull(state.person)
        details.personAnswer.complete(Outcome.Success(testPerson()))
        idle()
        val rows = state.person!!.rows
        // No TV shows: no row.
        assertEquals(listOf(CreditRow.Films, CreditRow.Episodes), rows.map { it.first })
        assertEquals(listOf("f2", "f1"), rows[0].second.map { it.card.id })
        assertEquals("Eumaeus", rows[0].second[0].character)
        assertEquals(listOf(CreditType.Director), rows[0].second[1].roles)
        assertEquals(listOf("person p"), details.calls)
    }

    @Test
    fun okOpensFilmsShowsAndEpisodesOnTheirShow() {
        details.personAnswer.complete(
            Outcome.Success(
                testPerson(
                    shows =
                        listOf(
                            PersonCredit(
                                item("s1", ItemKind.Series),
                                null,
                                listOf(CreditType.Actor),
                            ),
                        ),
                ),
            ),
        )
        idle()
        val rows = state.person!!.rows.toMap()
        vm.open(rows.getValue(CreditRow.Films).first().card)
        vm.open(rows.getValue(CreditRow.Shows).first().card)
        vm.open(rows.getValue(CreditRow.Episodes).first().card)
        // The fixture episode has no season id: its season number stands for it.
        val screens =
            listOf(
                Screen.Film("f2", knownAt = 0),
                Screen.Show("s1"),
                Screen.Show("show", "e1", null, 1, logoKnown = false),
            )
        assertEquals(screens, opened.map { it.withoutKnown() })
    }

    @Test
    fun theNameAndPhotoTheCardKnowsShowWhileThePersonLoads() {
        val vm = newViewModel {
            PersonViewModel(
                details,
                accounts,
                FakeImages,
                watchChanges,
                "p",
                "John Leguizamo",
                "url:p",
                { opened += it },
                { replaced = it },
                {},
            )
        }
        idle()
        // Board CaLoadKnown.
        assertNull(vm.state.value.person)
        assertEquals("John Leguizamo" to "url:p", vm.state.value.name to vm.state.value.image)
        details.personAnswer.complete(Outcome.Success(testPerson()))
        idle()
        assertEquals("John Leguizamo", vm.state.value.person?.name)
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
    fun aChangeOnTheServerAsksThePersonAgain() {
        details.personAnswer.complete(Outcome.Success(testPerson()))
        idle()
        val films =
            listOf(PersonCredit(item("f3"), null, listOf(CreditType.Actor))) + testPerson().films
        details.personAnswer =
            kotlinx.coroutines.CompletableDeferred(Outcome.Success(testPerson(films = films)))
        vm.refresh()
        idle()
        assertEquals(
            listOf("f3", "f2", "f1"),
            state.person!!.rows.first().second.map { it.card.id },
        )
        val before = state
        details.personAnswer =
            kotlinx.coroutines.CompletableDeferred(Outcome.Failure(DataError.Unreachable))
        vm.refresh()
        idle()
        assertEquals("a failure keeps them", before, state)
    }
}
