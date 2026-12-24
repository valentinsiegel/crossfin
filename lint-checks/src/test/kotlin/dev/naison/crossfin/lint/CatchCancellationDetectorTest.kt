package dev.naison.crossfin.lint

import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import org.junit.Test

class CatchCancellationDetectorTest {
    private fun check(body: String) =
        check(
            CatchCancellationDetector.ISSUE,
            kotlin(
                """
                package dev.naison.crossfin.data
                import kotlinx.coroutines.*

                suspend fun load(): String = ""
                fun parse(text: String) = text.length

                $body
                """,
            ),
        )

    @Test
    fun aWideCatchAroundASuspendCallIsReported() {
        check(
                """
                suspend fun size(): Int =
                    try {
                        parse(load())
                    } catch (e: Exception) {
                        0
                    }
                """,
            )
            .expectErrorCount(1)
            .expectContains("This catch of Exception also catches the cancellation")
            .expectContains("Do not suppress or baseline this without the owner's agreement.")
    }

    @Test
    fun everyWideTypeIsReportedAlsoInACoroutineLambda() {
        check(
                """
                fun start(scope: CoroutineScope) {
                    scope.launch {
                        try { load() } catch (e: Throwable) { }
                        try { load() } catch (e: RuntimeException) { }
                        try { listOf(1).forEach { delay(10) } } catch (e: IllegalStateException) { }
                    }
                }
                """,
            )
            .expectErrorCount(3)
            .expectContains("catch of Throwable")
            .expectContains("catch of RuntimeException")
            .expectContains("catch of IllegalStateException")
    }

    @Test
    fun cancellationCaughtFirstOrThrownAgainIsClean() {
        check(
                """
                suspend fun first(): String =
                    try {
                        load()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        ""
                    }

                suspend fun again(): String =
                    try {
                        load()
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        ""
                    }

                suspend fun active(): String =
                    try {
                        load()
                    } catch (e: Exception) {
                        ensureActive()
                        ""
                    }
                """,
            )
            .expectClean()
    }

    @Test
    fun aTryThatDoesNotSuspendIsClean() {
        check(
                """
                suspend fun size(scope: CoroutineScope): Int {
                    val text = load()
                    return try {
                        scope.launch { load() }
                        parse(text)
                    } catch (e: Exception) {
                        0
                    }
                }
                """,
            )
            .expectClean()
    }

    @Test
    fun aNarrowCatchIsClean() {
        check(
                """
                suspend fun text(): String =
                    try {
                        load()
                    } catch (e: java.io.IOException) {
                        ""
                    } catch (e: IllegalArgumentException) {
                        ""
                    }
                """,
            )
            .expectClean()
    }
}
