package dev.naison.crossfin.ui.licences

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import dev.naison.crossfin.ui.Remote
import dev.naison.crossfin.ui.TEST_TIMEOUT
import dev.naison.crossfin.ui.TV_1080P
import dev.naison.crossfin.ui.cardBounds
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.captureBoard
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.idle
import dev.naison.crossfin.ui.rememberFocusMemory
import dev.naison.crossfin.ui.settings.SettingsActions
import dev.naison.crossfin.ui.settings.SettingsPage
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.settings.SettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * "Open-source licences" (boards SetLic, SetLicText), with real key events. OK tells what has the
 * focus.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = TV_1080P)
class LicencesTest {
    private val opened = mutableListOf<String>()
    private var left = 0

    @Before
    fun setUp() {
        registerActivity()
        InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
    }

    @Test(timeout = TEST_TIMEOUT) fun setLic() = captureBoard { LicencesScreen(PROJECTS, {}, {}) }

    @Test(timeout = TEST_TIMEOUT)
    fun setLicEnd() = captureBoard {
        LicencesScreen(PROJECTS, {}, {}, rememberFocusMemory(PROJECTS.last().name))
    }

    @Test(timeout = TEST_TIMEOUT)
    fun setLicText() = captureBoard { LicenceScreen(PROJECTS.first(), {}) }

    @Test(timeout = TEST_TIMEOUT)
    fun setAbout() = captureBoard {
        SettingsScreen(
            SettingsUiState("Alex", "Home", SettingsPage.About, version = "0.2.60"),
            object : SettingsActions {},
            rememberFocusMemory("licences"),
        )
    }

    @Test(timeout = TEST_TIMEOUT)
    fun aLineGivesItsLicenceAndProjectsShareTheTexts() {
        val json =
            """{"projects":[{"name":"Coil","licence":"Apache","text":1},{"name":"Font","licence":"OFL","text":0},{"name":"Okio","licence":"Apache","text":1}],"texts":[["font"],["a","b"]]}"""
        assertEquals(
            listOf(
                LicensedProject("Coil", "Apache", listOf("a", "b")),
                LicensedProject("Font", "OFL", listOf("font")),
                LicensedProject("Okio", "Apache", listOf("a", "b")),
            ),
            parseLicences(json),
        )
    }

    /** The screen then shows no licence; the app goes on. */
    @Test(timeout = TEST_TIMEOUT)
    fun aFileThatIsNotAsTheBuildWritesItGivesNoLicence() {
        val noText = """{"projects":[{"name":"Coil","licence":"Apache","text":1}],"texts":[]}"""
        listOf("", "{", noText).forEach { json ->
            assertEquals(
                json,
                emptyList<LicensedProject>(),
                LicencesReader { parseLicences(json) }.readOrEmpty(),
            )
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun theLicencesRowOfAboutOpensThem() {
        val actions =
            object : SettingsActions {
                override fun openLicences() {
                    opened += "licences"
                }
            }
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board {
                        SettingsScreen(
                            SettingsUiState("Alex", "Home", SettingsPage.About),
                            actions,
                            rememberFocusMemory("version"),
                        )
                    }
                }
            }
            idle()
            Remote(scenario).press(KeyEvent.KEYCODE_DPAD_DOWN)
            Remote(scenario).press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf("licences"), opened)
        }
    }

    /** The list arrives after the screen: the focus then goes to its first line. */
    @Test(timeout = TEST_TIMEOUT)
    fun theFocusStartsOnTheFirstLineAndGoesDownToTheLastAndUpToBack() {
        var projects by mutableStateOf(emptyList<LicensedProject>())
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent {
                    Board { LicencesScreen(projects, { opened += it.name }, { left++ }) }
                }
            }
            idle()
            val remote = Remote(scenario)
            projects = PROJECTS
            idle()
            remote.draw()
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            remote.press(KeyEvent.KEYCODE_DPAD_DOWN, times = PROJECTS.size + 2)
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(listOf(PROJECTS.first().name, PROJECTS.last().name), opened)
            remote.draw()
            assertTrue("the last line shows whole", remote.focusedBounds()!!.bottom <= 1080f)
            repeat(PROJECTS.size) {
                remote.press(KeyEvent.KEYCODE_DPAD_UP)
                remote.draw()
            }
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(1, left)
        }
    }

    @Test(timeout = TEST_TIMEOUT)
    fun upAndDownScrollTheTextAndTheFocusStaysOnBack() {
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity {
                it.setContent { Board { LicenceScreen(PROJECTS.first()) { left++ } } }
            }
            idle()
            val remote = Remote(scenario)
            fun top(): Float {
                remote.draw()
                var top = 0f
                scenario.onActivity { top = it.cardBounds(TEXT[5])!!.top }
                return top
            }
            val start = top()
            remote.press(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(start, top())
            remote.press(KeyEvent.KEYCODE_DPAD_DOWN, times = 2)
            assertEquals(start - 380f, top())
            remote.press(KeyEvent.KEYCODE_DPAD_UP)
            assertEquals(start - 190f, top())
            remote.press(KeyEvent.KEYCODE_DPAD_CENTER)
            assertEquals(1, left)
        }
    }

    private companion object {
        val TEXT =
            listOf("Apache License\nVersion 2.0, January 2004") +
                List(20) { "$it. " + "You may obtain a copy of the License. ".repeat(6) }
        val PROJECTS =
            listOf(
                    "Accompanist",
                    "AndroidX",
                    "AndroidX Media3",
                    "Coil",
                    "Compose Multiplatform",
                    "Guava",
                    "Jellyfin SDK for Kotlin",
                    "Kotlin",
                    "kotlinx.coroutines",
                    "Noto Sans",
                    "OkHttp",
                    "Quicksand",
                )
                .map { LicensedProject(it, "Apache License 2.0", TEXT) }
    }
}
