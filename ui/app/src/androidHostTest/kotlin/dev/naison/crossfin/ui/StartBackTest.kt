package dev.naison.crossfin.ui

import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Animations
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
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Back on the start screen, in the whole app, with real key events. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class StartBackTest {
    private val resolver get() = RuntimeEnvironment.getApplication().contentResolver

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

    /** Back before Home is there does not quit: Home opens with "Leave the app?", the focus on Leave (ExitAsk). */
    @Test(timeout = TEST_TIMEOUT)
    fun backOnTheStartScreenAsksToLeaveOnceHomeShows() {
        val restored = CompletableDeferred<Account?>()
        val signedIn = FakeAccounts().apply { currentAccount.value = ACCOUNT }
        val accounts = object : AccountRepository by signedIn {
            override suspend fun lastAccount() = restored.await()
        }
        val exits = mutableListOf<String>()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    App(
                        accounts, FakeHome(), FakeDetailsRepository(), FakeImages, FakeSearch(), FakeLibrary(emptyList()), FakePlayback(),
                        FakeSettings(), FakeScreensaver(), onExit = { exits += "exit" },
                    )
                }
            }
            idle()
            val remote = Remote(scenario)
            remote.press(KeyEvent.KEYCODE_BACK)
            var quit = true
            scenario.onActivity { quit = it.isFinishing }
            assertFalse(quit)
            assertEquals(emptyList<String>(), exits)
            restored.complete(ACCOUNT)
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("exit"), exits)
        }
    }
}
