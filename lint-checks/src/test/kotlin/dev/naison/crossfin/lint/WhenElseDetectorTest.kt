package dev.naison.crossfin.lint

import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import org.junit.Test

class WhenElseDetectorTest {
    private fun check(body: String) =
        check(
            WhenElseDetector.ISSUE,
            kotlin(
                """
                package dev.naison.crossfin.core

                enum class Motion { None, Minimal, Normal }
                sealed interface Outcome {
                    data object Done : Outcome
                    data class Failed(val why: String) : Outcome
                }
                class Plain

                $body
                """,
            ),
        )

    @Test
    fun elseOverAnEnumOfTheProjectIsReported() {
        check(
                """
                fun millis(motion: Motion) = when (motion) {
                    Motion.None -> 0
                    else -> 200
                }
                """,
            )
            .expectErrorCount(1)
            .expectContains("This when over Motion has an else branch")
            .expectContains("Do not suppress or baseline this without the owner's agreement.")
    }

    @Test
    fun elseOverASealedTypeOfTheProjectIsReported() {
        check(
                """
                fun text(outcome: Outcome?) = when (val known = outcome) {
                    is Outcome.Failed -> known.why
                    else -> ""
                }
                """,
            )
            .expectErrorCount(1)
            .expectContains("over Outcome")
    }

    @Test
    fun elseWithoutSubjectAndOverATypeParameterIsReported() {
        check(
                """
                fun millis(motion: Motion) = when {
                    motion == Motion.None || (motion == Motion.Minimal) -> 0
                    else -> 200
                }
                fun text(outcome: Outcome) = when {
                    outcome is Outcome.Failed -> outcome.why
                    else -> ""
                }
                fun <T : Motion> bound(motion: T) = when (motion) {
                    Motion.None -> 0
                    else -> 200
                }
                """,
            )
            .expectErrorCount(3)
            .expectContains("This when over Motion has an else branch")
            .expectContains("over Outcome")
    }

    @Test
    fun everyCaseListedIsClean() {
        check(
                """
                fun millis(motion: Motion?) = when (motion) {
                    Motion.None, null -> 0
                    Motion.Minimal -> 100
                    Motion.Normal -> 200
                }
                fun text(outcome: Outcome) = when (outcome) {
                    Outcome.Done -> ""
                    is Outcome.Failed -> outcome.why
                }
                """,
            )
            .expectClean()
    }

    @Test
    fun elseOverOtherTypesIsClean() {
        check(
                """
                fun name(count: Int, text: String, unit: java.util.concurrent.TimeUnit, plain: Any, motion: Motion) {
                    when (count) { 0 -> "none"; else -> "some" }
                    when (text) { "" -> "none"; else -> "some" }
                    when (unit) { java.util.concurrent.TimeUnit.DAYS -> "days"; else -> "other" }
                    when (plain) { is Plain -> "plain"; else -> "other" }
                    when { motion == Motion.None -> 0; count == 0 -> 1; else -> 2 }
                    when { count > 0 -> "some"; else -> "none" }
                    when { text == "" -> "none"; else -> "some" }
                    when { plain is Plain && count == 0 -> "plain"; else -> "other" }
                }
                """,
            )
            .expectClean()
    }
}
