package dev.naison.crossfin.ui

import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.home.FakeHome
import dev.naison.crossfin.ui.show.FakeDetailsRepository
import dev.naison.crossfin.ui.show.ep
import dev.naison.crossfin.ui.show.testShow
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The app when the server announces a change: the screen shown asks again, the ones below once they
 * show again.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class ServerChangesTest {
    private val resolver
        get() = RuntimeEnvironment.getApplication().contentResolver

    private val home = FakeHome().apply { librariesAnswer.complete(Outcome.Success(listOf(FILMS))) }
    private val details =
        FakeDetailsRepository().apply {
            showAnswer.complete(Outcome.Success(testShow(ep(1, 2), seasons = 1)))
            episodesAnswer = { Outcome.Success((1..3).map { ep(1, it) }) }
        }
    private val repositories =
        FakeRepositories(
            FakeAccounts().apply {
                last = ACCOUNT
                currentAccount.value = ACCOUNT
            },
            home,
            details,
        )
    private val graph = testGraph(repositories)

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After
    fun tearDown() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    private fun changed() {
        repositories.changes.changes.tryEmit(Unit)
        idle()
        idle()
    }

    private fun app(
        test: Remote.(ActivityScenario<ComponentActivity>, SnapshotStateList<Screen>) -> Unit,
    ) {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { App(graph, onExit = {}) } }
            idle()
            val remote = Remote(scenario)
            remote.draw()
            lateinit var stack: SnapshotStateList<Screen>
            scenario.onActivity { stack = backStackOf(it) }
            assertEquals(Screen.Home, stack.last())
            remote.test(scenario, stack)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aNewSeasonShowsOnTheDetailAndHomeIsAskedOnBack() = app { scenario, stack ->
        assertEquals("opening asks once", 1, home.calls.count { it == "latest films" })
        stack.add(Screen.Show("show"))
        draw()
        draw()
        home.calls.clear()
        scenario.onActivity { assertNull("one season: no pills", it.cardBounds("Season 1")) }
        details.showAnswer = CompletableDeferred(Outcome.Success(testShow(ep(1, 2), seasons = 2)))
        changed()
        draw()
        scenario.onActivity { assertNotNull(it.cardBounds("Season 2")) }
        assertEquals("Home is hidden", emptyList<String>(), home.calls)
        press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(
            "the focus stayed on its episode",
            "s1e2",
            (stack.last() as Screen.Player).itemId,
        )
        stack.removeAt(stack.lastIndex)
        draw()
        stack.removeAt(stack.lastIndex)
        draw()
        assertEquals(1, home.calls.count { it == "latest films" })
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theAppBackInFrontAsksAgain() = app { scenario, _ ->
        home.calls.clear()
        scenario.moveToState(Lifecycle.State.CREATED)
        changed()
        assertEquals("nothing in the background", emptyList<String>(), home.calls)
        scenario.moveToState(Lifecycle.State.RESUMED)
        draw()
        assertEquals(1, home.calls.count { it == "latest films" })
        assertEquals(1, home.calls.count { it == "libraries" })
    }

    @Test(timeout = TEST_TIMEOUT)
    fun changesInARowAreAskedOnce() = app { _, _ ->
        home.calls.clear()
        repeat(5) {
            repositories.changes.changes.tryEmit(Unit)
            shadowOf(Looper.getMainLooper()).idle()
        }
        idle()
        idle()
        assertEquals(
            "at once, then for all the others",
            2,
            home.calls.count { it == "latest films" },
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun backStackOf(activity: ComponentActivity): SnapshotStateList<Screen> {
        val store = activity.viewModelStore
        val vm: ViewModel =
            store.keys().map { store[it]!! }.single { it.javaClass.simpleName == "BackStack" }
        return vm.javaClass.getDeclaredMethod("getScreens").invoke(vm) as SnapshotStateList<Screen>
    }
}
