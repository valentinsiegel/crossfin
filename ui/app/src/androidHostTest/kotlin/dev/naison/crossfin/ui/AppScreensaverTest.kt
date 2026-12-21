package dev.naison.crossfin.ui

import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.home.FakeHome
import dev.naison.crossfin.ui.library.FakeLibrary
import dev.naison.crossfin.ui.player.FakePlayback
import dev.naison.crossfin.ui.search.FakeSearch
import dev.naison.crossfin.ui.settings.FakeScreensaver
import dev.naison.crossfin.ui.settings.FakeSettings
import dev.naison.crossfin.ui.show.FakeDetailsRepository
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration

/**
 * When the in-app screensaver starts and how a key closes it, in the whole app, with real key events.
 * The screensaver is there while it asks for pictures: [FakeScreensaver.requests] grows.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class AppScreensaverTest {
    private val resolver get() = RuntimeEnvironment.getApplication().contentResolver
    private val saver = FakeScreensaver()
    private val accounts = FakeAccounts()
    private val exits = mutableListOf<String>()

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        // The still start screen: its animation asks for frames without end, and the test clock then never moves on.
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After
    fun tearDown() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    /** "Start after" is 5 minutes by default; a key starts the count again; the key that closes it goes no further. */
    @Test(timeout = TEST_TIMEOUT)
    fun startsAfterFiveMinutesWithNoKeyAndTheClosingKeyGoesNoFurther() = signedIn { scenario, remote ->
        wait(Duration.ofMinutes(4))
        remote.press(KeyEvent.KEYCODE_DPAD_DOWN)
        wait(Duration.ofMinutes(2))
        assertEquals("A key starts the count again", 0, saver.requests.size)
        wait(Duration.ofMinutes(4))
        assertTrue("Shown after 5 minutes with no key", saver.requests.isNotEmpty())
        // Back on Home asks "Leave the app?", the focus on Leave: OK would then leave.
        remote.press(KeyEvent.KEYCODE_BACK)
        remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(emptyList<String>(), exits)
        var finishing = true
        scenario.onActivity { finishing = it.isFinishing }
        assertEquals(false, finishing)
    }

    @Test(timeout = TEST_TIMEOUT)
    fun notWhileTheAppIsNotInFront() = signedIn { scenario, remote ->
        scenario.moveToState(Lifecycle.State.CREATED)
        wait(Duration.ofMinutes(6))
        scenario.moveToState(Lifecycle.State.RESUMED)
        remote.draw()
        wait(Duration.ofMinutes(4))
        assertEquals("The count starts again on return", 0, saver.requests.size)
        wait(Duration.ofMinutes(2))
        assertTrue(saver.requests.isNotEmpty())
    }

    @Test(timeout = TEST_TIMEOUT)
    fun notWhileNobodyIsSignedIn() = launch { _, _ ->
        wait(Duration.ofMinutes(6))
        assertEquals(0, saver.requests.size)
    }

    private fun signedIn(test: (ActivityScenario<ComponentActivity>, Remote) -> Unit) {
        accounts.last = ACCOUNT
        accounts.currentAccount.value = ACCOUNT
        launch(test)
    }

    private fun launch(test: (ActivityScenario<ComponentActivity>, Remote) -> Unit) {
        val home = FakeHome().apply { librariesAnswer.complete(Outcome.Success(listOf(FILMS))) }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    App(
                        accounts, home, FakeDetailsRepository(), FakeImages, FakeSearch(), FakeLibrary(emptyList()), FakePlayback(),
                        FakeSettings(), saver, onExit = { exits += "exit" },
                    )
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.draw()
            test(scenario, remote)
        }
    }

    private fun wait(time: Duration) = shadowOf(Looper.getMainLooper()).idleFor(time)
}
