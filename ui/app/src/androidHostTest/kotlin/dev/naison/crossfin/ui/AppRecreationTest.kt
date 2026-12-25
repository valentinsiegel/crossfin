package dev.naison.crossfin.ui

import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.home.FakeHome
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The app after Android created its activity again (a change of the TV's language does it), with
 * real key events.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class AppRecreationTest {
    private val resolver
        get() = RuntimeEnvironment.getApplication().contentResolver

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        // The still start screen, as in the other tests of the whole app.
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After
    fun tearDown() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    /** Home is kept with its view model: "Leave" must end the new activity, not the old one. */
    @Test(timeout = TEST_TIMEOUT)
    fun leavingTheAppEndsTheActivityThatShowsIt() {
        val accounts =
            FakeAccounts().apply {
                last = ACCOUNT
                currentAccount.value = ACCOUNT
            }
        val home = FakeHome().apply { librariesAnswer.complete(Outcome.Success(listOf(FILMS))) }
        val repositories = FakeRepositories(accounts, home)
        val exits = mutableListOf<String>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            val remote = Remote(scenario)
            fun show(activity: String) {
                scenario.onActivity {
                    it.setContent { App(repositories, onExit = { exits += activity }) }
                }
                idle()
                remote.draw()
            }
            show("first")
            scenario.recreate()
            show("second")
            // Back on Home asks "Leave the app?", the focus on Leave.
            remote.press(KeyEvent.KEYCODE_BACK)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("second"), exits)
        }
    }
}
