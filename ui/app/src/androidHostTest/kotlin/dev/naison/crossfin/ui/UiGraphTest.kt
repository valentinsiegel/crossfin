package dev.naison.crossfin.ui

import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import kotlin.time.Duration.Companion.minutes
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the app's graph makes once and what it makes at each call. */
@RunWith(RobolectricTestRunner::class)
class UiGraphTest {
    private val graph =
        testGraph(FakeRepositories(FakeAccounts().apply { currentAccount.value = ACCOUNT }))

    @Test(timeout = TEST_TIMEOUT)
    fun theScreensShareTheStopsOfThePlayerAndTheCountOfWatchChanges() {
        assertSame(graph.playerStops, graph.playerStops)
        graph.playerStops.send("film", 12.minutes) {}
        // A film detail made after the stop knows that its card is older than this change.
        val film = newViewModel { graph.film.create("film", item("film"), null, 0, {}, {}, {}) }
        assertFalse(film.state.value.film!!.watchKnown)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun eachScreensaverHasItsOwnModel() {
        assertNotSame(graph.screensaver, graph.screensaver)
    }
}
