package dev.naison.crossfin.lint

import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import org.junit.Test

class OldContentReadDetectorTest {
    private val project =
        kotlin(
                """
                package dev.naison.crossfin.ui.design
                import androidx.compose.runtime.Composable
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.focus.FocusRequester

                annotation class KeepsOldContent
                class Arrival
                class MutableIntState(var intValue: Int)
                object LocalMotion { val current = 0 }
                const val COLUMNS = 6

                @KeepsOldContent
                @Composable
                fun <T> Crossfade(
                    value: T,
                    key: (T) -> Any?,
                    modifier: Modifier = Modifier,
                    content: @Composable (T) -> Unit,
                ) {}

                /** Not annotated: its content may read anything. */
                @Composable fun <T> WindowHost(value: T, content: @Composable (T) -> Unit) {}

                enum class Page { Playback, Audio }
                data class State(val page: Page, val volume: Int)
                interface SettingsActions { fun back() }
                @Composable fun Playback(state: State, actions: SettingsActions) {}
                @Composable fun Audio(vararg shown: Any?) {}
                @Composable fun Button(onClick: () -> Unit, modifier: Modifier = Modifier) {}
                @Composable fun Box(content: @Composable () -> Unit) {}
                """,
            )
            .indented()

    private fun check(body: String) =
        check(
            OldContentReadDetector.ISSUE,
            project,
            kotlin(
                """
                package dev.naison.crossfin.ui
                import androidx.compose.runtime.*
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.focus.FocusRequester
                import dev.naison.crossfin.ui.design.*

                $body
                """,
            ),
        )

    @Test
    fun contentReadingTheStateItsValueComesFromIsReported() {
        check(
                """
                @Composable
                fun Settings(state: State, actions: SettingsActions) {
                    Crossfade(state.page, { it }) { page ->
                        when (page) {
                            Page.Playback -> Playback(state, actions)
                            Page.Audio -> Audio(state)
                        }
                    }
                }
                """,
            )
            .expectErrorCount(1)
            .expectContains("The content of Crossfade reads state of the enclosing function.")
            .expectContains("Do not suppress or baseline this without the owner's agreement.")
            .expectContains("Page.Playback -> Playback(state, actions)")
    }

    @Test
    fun contentReadingOnlyItsParameterIsClean() {
        check(
                """
                @Composable
                fun Settings(state: State, actions: SettingsActions) {
                    Crossfade(state, { it.page }) { shown ->
                        val volume = shown.volume
                        when (shown.page) {
                            Page.Playback -> Playback(shown, actions)
                            Page.Audio -> Audio(shown, volume)
                        }
                    }
                }
                """,
            )
            .expectClean()
    }

    @Test
    fun localsAndLambdaParametersOutsideTheContentAreReported() {
        check(
                """
                @Composable
                fun Settings(states: List<State>, volume: Int) {
                    val first = states.first()
                    val (page, level) = first
                    states.forEach { each ->
                        Crossfade(each.page, { it }) {
                            Box { Audio(remember { volume }, first, level, each) }
                        }
                    }
                }
                """,
            )
            .expectErrorCount(4)
            .expectContains("reads volume of")
            .expectContains("reads first of")
            .expectContains("reads level of")
            .expectContains("reads each of")
    }

    @Test
    fun aVariableIsReportedOncePerContent() {
        check(
                """
                @Composable
                fun Settings(state: State) {
                    Crossfade(state.page, { it }) {
                        Audio(state.page)
                        Audio(state.volume)
                    }
                }
                """,
            )
            .expectErrorCount(1)
    }

    @Test
    fun callbacksModifiersAndHoldersWithoutScreenDataAreClean() {
        check(
                """
                @Composable
                fun Settings(
                    state: State,
                    actions: SettingsActions,
                    arrival: Arrival,
                    modifier: Modifier,
                    onBack: () -> Unit,
                    onPick: ((Int) -> Unit)?,
                ) {
                    val requester = remember { FocusRequester() }
                    Crossfade(state, { it.page }) { shown ->
                        Playback(shown, actions)
                        Button(onBack, modifier)
                        Audio(arrival, requester, onPick, LocalMotion.current, COLUMNS, Page.Audio)
                    }
                }
                """,
            )
            .expectClean()
    }

    @Test
    fun readsInsideACallbackAreClean() {
        check(
                """
                @Composable
                fun Settings(state: State, save: (Int) -> Unit) {
                    val retried = intArrayOf(0)
                    Crossfade(state, { it.page }) { shown ->
                        Button({ retried[0] = shown.volume; save(state.volume) })
                        LaunchedEffect(shown) { save(state.volume) }
                    }
                }
                """,
            )
            .expectClean()
    }

    @Test
    fun aLambdaDeclaredInTheEnclosingFunctionIsReported() {
        check(
                """
                @Composable
                fun Settings(state: State) {
                    val volume = { state.volume }
                    Crossfade(state, { it.page }) { Audio(volume()) }
                }
                """,
            )
            .expectErrorCount(1)
            .expectContains("reads volume of")
    }

    @Test
    fun aLocalFunctionAndAComposableParameterOfTheEnclosingFunctionAreReported() {
        check(
                """
                @Composable
                fun Settings(state: State, body: @Composable () -> Unit) {
                    fun volume() = state.volume
                    @Composable fun Inner() { Audio(state) }
                    Crossfade(state, { it.page }) {
                        Audio(volume())
                        Inner()
                        body()
                    }
                }
                """,
            )
            .expectErrorCount(3)
            .expectContains("reads volume of")
            .expectContains("reads Inner of")
            .expectContains("reads body of")
    }

    @Test
    fun aContentInParenthesesOrUnderALabelIsChecked() {
        check(
                """
                @Composable
                fun Settings(state: State) {
                    Crossfade(state.page, { it }, content = ({ Audio(state) }))
                    Crossfade(state.page, { it }, content = here@{ Audio(state) })
                }
                """,
            )
            .expectErrorCount(2)
            .expectContains("reads state of")
    }

    @Test
    fun aContentThatIsNotALambdaIsReported() {
        check(
                """
                @Composable
                fun Settings(state: State, wide: Boolean) {
                    val content: @Composable (Page) -> Unit = { Audio(state) }
                    Crossfade(state.page, { it }, content = content)
                    Crossfade(state.page, { it }, content = if (wide) content else content)
                }

                @Composable
                fun <T> Wrapper(value: T, content: @Composable (T) -> Unit) {
                    Crossfade(value, { it }, content = content)
                }
                """,
            )
            .expectErrorCount(3)
            .expectContains("The content of Crossfade is not written as a lambda here")
    }

    @Test
    fun anAnnotatedFunctionPassesItsContentOnAndItsCallersAreChecked() {
        check(
                """
                @KeepsOldContent
                @Composable
                fun <T> Wrapper(value: T, content: @Composable (T) -> Unit) {
                    Crossfade(value, { it }, content = content)
                    Crossfade(value, { it }) { content(it) }
                }

                @Composable
                fun Settings(state: State) {
                    Wrapper(state.page) { Audio(state) }
                }
                """,
            )
            .expectErrorCount(1)
            .expectContains("The content of Wrapper reads state of the enclosing function.")
    }

    @Test
    fun aStateHolderOfTheEnclosingFunctionIsReported() {
        check(
                """
                @Composable
                fun Library(state: State) {
                    val poster = remember { MutableIntState(0) }
                    Crossfade(state, { it.page }) { shown -> Audio(shown, poster) }
                }
                """,
            )
            .expectErrorCount(1)
            .expectContains("reads poster of")
    }

    @Test
    fun aComposableWithoutTheAnnotationIsNotChecked() {
        check(
                """
                @Composable
                fun Settings(state: State) {
                    WindowHost(state.page) { Audio(state) }
                }
                """,
            )
            .expectClean()
    }
}
