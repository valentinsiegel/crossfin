package dev.naison.crossfin.ui

import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.geometry.Rect
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.core.Account
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.HomeRow
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SignInSettings
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.design.Tv
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.home.FakeHome
import dev.naison.crossfin.ui.signin.ACCOUNT
import dev.naison.crossfin.ui.signin.FakeAccounts
import dev.naison.crossfin.ui.signin.SERVER
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Switching user from Home and Settings in the whole app, by remote and by touch. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SwitchUserTest {
    private val sam = Account(SERVER, User("s", "Sam"))
    private val accounts =
        FakeAccounts().apply {
            last = ACCOUNT
            currentAccount.value = ACCOUNT
            saved = listOf(sam, ACCOUNT)
        }
    private val home = FakeHome().apply { librariesAnswer.complete(Outcome.Success(listOf(FILMS))) }
    private val repositories = FakeRepositories(accounts, home)
    private val resolver
        get() = RuntimeEnvironment.getApplication().contentResolver

    @Before
    fun setUp() {
        registerActivity()
        // The still start screen, as in the other tests of the whole app.
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @After
    fun tearDown() {
        Settings.Global.putFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }

    /** The focus is on the user signed in: Right goes to the other one. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TV_1080P)
    fun onTvAnotherUserOpensTheirHome() = tv { stack ->
        openUsers()
        assertEquals(listOf(Screen.Home(ACCOUNT), Screen.Users(SERVER)), stack.toList())
        home.calls.clear()
        go(KeyEvent.KEYCODE_DPAD_RIGHT)
        go(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf<Screen>(Screen.Home(sam)), stack.toList())
        assertEquals("Home loads again", 1, home.calls.count { it == HomeRow.LATEST_FILMS })
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TV_1080P)
    fun onTvTheUserSignedInAndBackReturnToHome() = tv { stack ->
        val opened = accounts.opened.toList()
        openUsers()
        go(KeyEvent.KEYCODE_DPAD_CENTER)
        assertEquals(listOf<Screen>(Screen.Home(ACCOUNT)), stack.toList())
        openUsers()
        go(KeyEvent.KEYCODE_BACK)
        assertEquals(listOf<Screen>(Screen.Home(ACCOUNT)), stack.toList())
        assertEquals("nobody is signed in again", opened, accounts.opened)
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun byTouchAnotherUserOpensTheirHome() = touch { stack ->
        tapUser()
        assertNotNull(textAt("Switch user"))
        assertEquals("a window, not a screen", listOf(Screen.Home(ACCOUNT)), stack.toList())
        home.calls.clear()
        tapText("Sam")
        assertEquals(listOf<Screen>(Screen.Home(sam)), stack.toList())
        assertEquals("Home loads again", 1, home.calls.count { it == HomeRow.LATEST_FILMS })
        assertNull(textAt("Switch user"))
        tapUser()
        assertNotNull("opens again", textAt("Switch user"))
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun byTouchThePasswordFormOpensWithoutTheWindow() {
        touch { stack ->
            repositories.settings.signIn.value = SignInSettings(alwaysAskPassword = true)
            tapUser()
            tapText("Sam")
            assertEquals(
                listOf(Screen.Home(ACCOUNT), Screen.Password(SERVER, "Sam")),
                stack.toList(),
            )
            assertNull(textAt("Switch user"))
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun byTouchAnotherAccountOpensTheSignInForm() = touch { stack ->
        tapUser()
        tapText("Another account")
        assertEquals(Screen.Password(SERVER, null), stack.last())
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun byTouchAServerThatDoesNotAnswerKeepsTheUser() = touch { stack ->
        accounts.openAnswer = Outcome.Failure(DataError.Unreachable)
        tapUser()
        tapText("Sam")
        assertEquals(listOf<Screen>(Screen.Home(ACCOUNT)), stack.toList())
        assertNull(textAt("Switch user"))
        assertNotNull(textAt("Can’t switch user"))
    }

    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun byTouchATapOutsideClosesTheWindow() = touch { _ ->
        tapUser()
        tapAt(20, 750)
        assertNull(textAt("Switch user"))
    }

    /** Up to the top bar, then to its last button. */
    private fun Tv.openUsers() {
        go(KeyEvent.KEYCODE_DPAD_UP)
        repeat(5) { go(KeyEvent.KEYCODE_DPAD_RIGHT) }
        go(KeyEvent.KEYCODE_DPAD_CENTER)
    }

    private fun Tv.go(code: Int) {
        press(code)
        wait(500)
    }

    /** Where the text [text] is laid out, in px; null when it is not on screen. */
    private fun ActivityScenario<ComponentActivity>.textAt(text: String): Rect? {
        var bounds: Rect? = null
        onActivity { bounds = it.cardBounds(text) }
        return bounds
    }

    private fun ActivityScenario<ComponentActivity>.tapText(text: String) {
        val at = checkNotNull(textAt(text)) { "$text is not on screen" }.center
        tapAt((at.x / 2).toInt(), (at.y / 2).toInt())
    }

    /** The user button is the last one of the top bar, at the margin of 64 dp. */
    private fun ActivityScenario<ComponentActivity>.tapUser() = tapAt(1192, 60)

    private fun ActivityScenario<ComponentActivity>.tapAt(x: Int, y: Int) {
        tap(x, y)
        idle()
        Remote(this).draw()
    }

    private fun tv(test: Tv.(SnapshotStateList<Screen>) -> Unit) {
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
        val graph = testGraph(repositories)
        Tv(null) { App(graph, onExit = {}) }
            .use { tv ->
                tv.wait(500)
                tv.test(tv.withActivity(::backStackOf))
            }
    }

    private fun touch(
        test: ActivityScenario<ComponentActivity>.(SnapshotStateList<Screen>) -> Unit,
    ) {
        val graph = testGraph(repositories)
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { App(graph, touch = true, onExit = {}) } }
            idle()
            Remote(scenario).draw()
            lateinit var stack: SnapshotStateList<Screen>
            scenario.onActivity { stack = backStackOf(it) }
            assertEquals(listOf<Screen>(Screen.Home(ACCOUNT)), stack.toList())
            scenario.test(stack)
        }
    }
}
