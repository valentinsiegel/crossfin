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
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Film
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.WatchState
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.film.testFilm
import dev.naison.crossfin.ui.home.FakeHome
import dev.naison.crossfin.ui.library.FakeLibrary
import dev.naison.crossfin.ui.player.FakePlayback
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.search.FakeSearch
import dev.naison.crossfin.ui.settings.FakeScreensaver
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.show.FakeDetailsRepository
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import kotlinx.coroutines.delay
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Film detail -> player at 30 min -> the player stops at 2 h 3 min, by Back or as the app goes to the background.
 * Resume on the detail starts from 2 h 3 min at once, whether the film asked again answers late or fails.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class FilmAfterPlayerTest {
    private val resolver get() = RuntimeEnvironment.getApplication().contentResolver

    /** The position the server holds; each film call answers it. */
    private var serverPosition = 30.minutes
    private var calls = 0

    /** For the film calls after the first: how long the server takes, and whether the call fails. */
    private var laterDelay = Duration.ZERO
    private var laterFails = false
    private val details = object : DetailsRepository by FakeDetailsRepository() {
        override suspend fun film(id: String): Outcome<Film> {
            if (calls++ > 0) {
                delay(laterDelay)
                if (laterFails) return Outcome.Failure(DataError.Unreachable)
            }
            return Outcome.Success(testFilm(WatchState(false, serverPosition, null, null)).copy(id = id))
        }
    }

    /** The stop the player sends as it closes: it reaches the server 200 ms later. */
    private fun stop() {
        PlayerStops.send("dune", 123.minutes) {
            delay(200.milliseconds)
            serverPosition = 123.minutes
        }
    }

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

    @Test(timeout = TEST_TIMEOUT)
    fun backThenSlowAnswer() = resumeAfter(background = false) { laterDelay = 5.seconds }

    @Test(timeout = TEST_TIMEOUT)
    fun backgroundThenSlowAnswer() = resumeAfter(background = true) { laterDelay = 5.seconds }

    @Test(timeout = TEST_TIMEOUT)
    fun backgroundThenFailedAnswer() = resumeAfter(background = true) { laterFails = true }

    /** Home, the film detail of "dune", OK (Resume at 30 min); the player closes; OK again 3.3 s later. */
    private fun resumeAfter(background: Boolean, server: () -> Unit) {
        val accounts = FakeAccounts().apply {
            last = ACCOUNT
            currentAccount.value = ACCOUNT
        }
        val home = FakeHome().apply { librariesAnswer.complete(Outcome.Success(listOf(FILMS))) }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    App(accounts, home, details, FakeImages, FakeSearch(), FakeLibrary(emptyList()), FakePlayback(), FakeSettings(), FakeScreensaver(), onExit = {})
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.draw()
            lateinit var stack: SnapshotStateList<Screen>
            scenario.onActivity { stack = backStackOf(it) }
            stack.add(Screen.Film("dune"))
            remote.draw()
            idle()
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            remote.draw()
            assertEquals(30.minutes, (stack.last() as Screen.Player).start)
            server()
            stop()
            if (background) {
                // As Android's screensaver: pause, stop 2.8 s later, back after 2 min.
                scenario.moveToState(Lifecycle.State.STARTED)
                idleFor(2800)
                scenario.moveToState(Lifecycle.State.CREATED)
                idleFor(120_000)
                scenario.moveToState(Lifecycle.State.RESUMED)
            } else {
                remote.press(KeyEvent.KEYCODE_BACK)
            }
            // Remote.draw idles 1 s, Remote.press 2 s: OK lands 3.3 s after the return, before the answer.
            remote.draw()
            idleFor(300)
            assertEquals(Screen.Film::class, stack.last()::class)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(123.minutes, (stack.last() as Screen.Player).start)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun backStackOf(activity: ComponentActivity): SnapshotStateList<Screen> {
        val store = activity.viewModelStore
        val vm: ViewModel = store.keys().map { store[it]!! }.single { it.javaClass.simpleName == "BackStack" }
        return vm.javaClass.getDeclaredMethod("getScreens").invoke(vm) as SnapshotStateList<Screen>
    }

    private fun idleFor(millis: Long) = shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(millis))
}
