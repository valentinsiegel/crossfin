package dev.naison.crossfin.ui

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.test.core.app.ActivityScenario
import dev.naison.crossfin.core.QuickConnectState
import dev.naison.crossfin.core.Secret
import dev.naison.crossfin.core.User
import dev.naison.crossfin.ui.design.Board
import dev.naison.crossfin.ui.design.IMAGE
import dev.naison.crossfin.ui.design.ProvideTouch
import dev.naison.crossfin.ui.design.ServerError
import dev.naison.crossfin.ui.design.registerActivity
import dev.naison.crossfin.ui.design.tap
import dev.naison.crossfin.ui.film.FilmActions
import dev.naison.crossfin.ui.film.FilmBoardsScreenshotTest
import dev.naison.crossfin.ui.film.FilmScreen
import dev.naison.crossfin.ui.film.FilmUiState
import dev.naison.crossfin.ui.library.LibraryActions
import dev.naison.crossfin.ui.library.LibraryBoards
import dev.naison.crossfin.ui.library.LibraryScreen
import dev.naison.crossfin.ui.library.LibraryUiState
import dev.naison.crossfin.ui.licences.LicenceScreen
import dev.naison.crossfin.ui.licences.LicencesScreen
import dev.naison.crossfin.ui.person.PersonActions
import dev.naison.crossfin.ui.person.PersonBoardsScreenshotTest
import dev.naison.crossfin.ui.person.PersonScreen
import dev.naison.crossfin.ui.person.PersonUiState
import dev.naison.crossfin.ui.player.PlayerActions
import dev.naison.crossfin.ui.player.PlayerBoardsScreenshotTest
import dev.naison.crossfin.ui.player.PlayerScreen
import dev.naison.crossfin.ui.player.PlayerTitle
import dev.naison.crossfin.ui.player.PlayerUiState
import dev.naison.crossfin.ui.search.SearchActions
import dev.naison.crossfin.ui.search.SearchBoardsScreenshotTest
import dev.naison.crossfin.ui.search.SearchScreen
import dev.naison.crossfin.ui.search.SearchUiState
import dev.naison.crossfin.ui.settings.SettingsActions
import dev.naison.crossfin.ui.settings.SettingsScreen
import dev.naison.crossfin.ui.settings.SettingsUiState
import dev.naison.crossfin.ui.settings.TouchSettingsScreenshotTest
import dev.naison.crossfin.ui.show.ShowActions
import dev.naison.crossfin.ui.show.ShowScreen
import dev.naison.crossfin.ui.show.ShowUiState
import dev.naison.crossfin.ui.show.TouchShowScreenshotTest
import dev.naison.crossfin.ui.signin.AddressMessage
import dev.naison.crossfin.ui.signin.AddressScreen
import dev.naison.crossfin.ui.signin.AddressUiState
import dev.naison.crossfin.ui.signin.PasswordScreen
import dev.naison.crossfin.ui.signin.PasswordUiState
import dev.naison.crossfin.ui.signin.QuickConnectScreen
import dev.naison.crossfin.ui.signin.UserTile
import dev.naison.crossfin.ui.signin.UsersScreen
import dev.naison.crossfin.ui.signin.UsersUiState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * A tap on the Back button of each screen leaves it: nothing lies over the button and keeps the
 * touches from it. On a phone, Home in the island does it for a library and for Search.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchBackTest {
    private var backs = 0
    private val back: () -> Unit = { backs++ }

    @Test(timeout = LONG_TEST_TIMEOUT)
    @Config(qualifiers = PHONE_PORTRAIT)
    fun phone() = eachScreenGoesBack(phone = true)

    @Test(timeout = LONG_TEST_TIMEOUT)
    @Config(qualifiers = PHONE_LANDSCAPE)
    fun phoneInLandscape() = eachScreenGoesBack(phone = true)

    @Test(timeout = LONG_TEST_TIMEOUT)
    @Config(qualifiers = TABLET_PORTRAIT)
    fun tabletInPortrait() = eachScreenGoesBack(phone = false)

    @Test(timeout = LONG_TEST_TIMEOUT)
    @Config(qualifiers = TABLET_LANDSCAPE)
    fun tabletInLandscape() = eachScreenGoesBack(phone = false)

    /** A category open on a phone: Back returns to the list, then leaves. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = PHONE_PORTRAIT)
    fun aCategoryOfThePhoneSettingsGoesBackToTheList() =
        show({ Settings() }) {
            press("Subtitles")
            Remote(this).draw()
            press("Back")
            Remote(this).draw()
            assertEquals("from the category to the list", 0, backs)
            press("Back")
            assertEquals(1, backs)
        }

    /** The rows of the player are up, over the video. */
    @Test(timeout = TEST_TIMEOUT)
    @Config(qualifiers = PHONE_LANDSCAPE)
    fun thePlayerWithItsRowsUp() =
        show({ Player(PlayerBoardsScreenshotTest.PLAYING) }) {
            tap(400, 320)
            idle()
            press("Back")
            assertEquals(1, backs)
        }

    private fun eachScreenGoesBack(phone: Boolean) {
        val failed =
            (screens + if (phone) emptyMap() else tabletScreens)
                .filterNot { (_, screen) -> goesBack("Back", screen) }
                .keys +
                if (phone) tabletScreens.filterNot { (_, it) -> goesBack("Home", it) }.keys
                else emptySet()
        assertEquals("screens whose Back button does nothing", emptySet<String>(), failed)
    }

    private fun goesBack(label: String, screen: @Composable () -> Unit): Boolean {
        backs = 0
        show(screen) { press(label) }
        return backs == 1
    }

    private val screens =
        mapOf<String, @Composable () -> Unit>(
            "address" to { Address(AddressUiState("")) },
            "address not found" to
                {
                    val tried = listOf("https://192.168.1.20", "http://192.168.1.20:8096")
                    Address(
                        AddressUiState(
                            "192.168.1.20",
                            AddressMessage.NotFound("192.168.1.20", tried),
                        ),
                    )
                },
            "address connecting" to
                {
                    Address(AddressUiState("192.168.1.20", connecting = true))
                },
            "password" to { Password(PasswordUiState("Alex", askUserName = false)) },
            "credentials" to
                {
                    Password(
                        PasswordUiState("sam", askUserName = true, password = Secret("bluesky42")),
                    )
                },
            "password, no server" to
                {
                    Password(PasswordUiState("Alex", askUserName = false, unreachable = true))
                },
            "users" to { Users(UsersUiState.Loaded(TWENTY_USERS)) },
            "users loading" to { Users(UsersUiState.Loading) },
            "no users" to { Users(UsersUiState.Loaded(emptyList())) },
            "users, no server" to { Users(UsersUiState.Unreachable) },
            "Quick Connect opening" to { QuickConnectScreen(null, {}, back) },
            "Quick Connect" to
                {
                    QuickConnectScreen(QuickConnectState.Waiting("271904"), {}, back)
                },
            "Quick Connect expired" to
                {
                    QuickConnectScreen(QuickConnectState.Expired("271904"), {}, back)
                },
            "film" to { Film(FilmUiState(FilmBoardsScreenshotTest.ODYSSEY)) },
            "film loading" to { Film(FilmUiState()) },
            "film, no server" to { Film(FilmUiState(unreachable = true)) },
            "show" to { Show(TouchShowScreenshotTest.NEW_GIRL) },
            "show loading" to
                {
                    Show(ShowUiState(known = TouchShowScreenshotTest.NEW_GIRL.show))
                },
            "person" to { Person(PersonUiState(PersonBoardsScreenshotTest.LEGUIZAMO)) },
            "person loading" to { Person(PersonUiState()) },
            "settings" to { Settings() },
            "licences" to { LicencesScreen(TouchSettingsScreenshotTest.PROJECTS, {}, back) },
            "licence" to { LicenceScreen(TouchSettingsScreenshotTest.PROJECTS[0], back) },
            "server error" to { ServerError({}, back) },
            "player" to { Player(PlayerBoardsScreenshotTest.PLAYING) },
            "player paused" to { Player(PlayerBoardsScreenshotTest.PLAYING.copy(playing = false)) },
            "player waiting" to
                {
                    Player(PlayerBoardsScreenshotTest.PLAYING.copy(buffering = true))
                },
            "player loading" to
                {
                    Player(PlayerUiState(PlayerTitle("Black Sails", "VI.", 1, 6), IMAGE))
                },
        )

    /** Back at the top on a tablet, Home in the island on a phone. */
    private val tabletScreens =
        mapOf<String, @Composable () -> Unit>(
            "library" to { Library(LibraryBoards.FILMS_STATE) },
            "library loading" to { Library(LibraryBoards.FILMS_OPENING) },
            "search" to { Search(SearchUiState("black", SearchBoardsScreenshotTest.ROWS)) },
            "search, nothing typed" to { Search(SearchUiState()) },
            "searching" to { Search(SearchUiState("black", null)) },
        )

    @Composable
    private fun Address(state: AddressUiState) = AddressScreen(state, {}, {}, {}, {}, back)

    @Composable
    private fun Password(state: PasswordUiState) =
        PasswordScreen(state, {}, {}, {}, {}, {}, {}, back)

    @Composable
    private fun Users(state: UsersUiState) = UsersScreen("Home", state, {}, {}, {}, back)

    @Composable
    private fun Film(state: FilmUiState) =
        FilmScreen(
            state,
            object : FilmActions {
                override fun back() = this@TouchBackTest.back()
            },
        )

    @Composable
    private fun Show(state: ShowUiState) =
        ShowScreen(
            state,
            object : ShowActions {
                override fun back() = this@TouchBackTest.back()
            },
        )

    @Composable
    private fun Person(state: PersonUiState) =
        PersonScreen(
            state,
            object : PersonActions {
                override fun back() = this@TouchBackTest.back()
            },
        )

    @Composable
    private fun Library(state: LibraryUiState) =
        LibraryScreen(
            state,
            object : LibraryActions {
                override fun back() = this@TouchBackTest.back()
            },
        )

    @Composable
    private fun Search(state: SearchUiState) =
        SearchScreen(
            state,
            object : SearchActions {
                override fun back() = this@TouchBackTest.back()
            },
        )

    @Composable
    private fun Settings() =
        SettingsScreen(
            SettingsUiState("Alex", "Home"),
            object : SettingsActions {
                override fun back() = this@TouchBackTest.back()
            },
        )

    @Composable
    private fun Player(state: PlayerUiState) =
        PlayerScreen(
            state,
            object : PlayerActions {
                override fun leavePlayer() = this@TouchBackTest.back()
            },
            position = { PlayerBoardsScreenshotTest.PLAYING_POSITION },
            skipFill = { 0f },
            upNextFill = { 0f },
        )

    private fun show(
        content: @Composable () -> Unit,
        test: ActivityScenario<ComponentActivity>.() -> Unit,
    ) {
        registerActivity()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { it.setContent { ProvideTouch(true) { Board { content() } } } }
            idle()
            scenario.test()
        }
    }

    /** A tap in the middle of the element that shows or says [label]. */
    private fun ActivityScenario<ComponentActivity>.press(label: String) {
        val middle = checkNotNull(find(label)) { "no \"$label\" on the screen" }
        tap((middle.x / 2).toInt(), (middle.y / 2).toInt())
        idle()
    }

    private fun ActivityScenario<ComponentActivity>.find(label: String): Offset? {
        var middle: Offset? = null
        onActivity { activity ->
            fun roots(view: View): List<ViewRootForTest> =
                when {
                    view is ViewRootForTest -> listOf(view)
                    view is ViewGroup ->
                        (0 until view.childCount).flatMap { roots(view.getChildAt(it)) }
                    else -> emptyList()
                }
            fun find(node: SemanticsNode): SemanticsNode? {
                val said = node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
                val shown = node.config.getOrNull(SemanticsProperties.Text).orEmpty()
                return if (label in said || shown.any { it.text == label }) node
                else node.children.firstNotNullOfOrNull { find(it) }
            }
            middle =
                roots(activity.window.decorView)
                    .firstNotNullOfOrNull { find(it.semanticsOwner.unmergedRootSemanticsNode) }
                    ?.boundsInRoot
                    ?.center
        }
        return middle
    }

    private companion object {
        val TWENTY_USERS = List(20) { UserTile(User("$it", "User $it")) }
    }
}
