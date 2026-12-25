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
                class Api { suspend operator fun plus(other: Int): Int = other }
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
    fun aSuspendLambdaASuspendOperatorAndAChannelAreSuspendCalls() {
        check(
                """
                suspend fun lambda(block: suspend () -> Unit) {
                    try { block() } catch (e: Exception) { }
                }
                suspend fun operator(api: Api) {
                    try { api + 1 } catch (e: Exception) { }
                }
                suspend fun loop(channel: Channel<Int>) {
                    try { for (each in channel) parse("") } catch (e: Exception) { }
                }
                fun plain(block: () -> Unit, items: List<Int>) {
                    try { block(); 1 + 1; for (each in items) parse("") } catch (e: Exception) { }
                }
                """,
            )
            .expectErrorCount(3)
            .expectContains("try { block() }")
            .expectContains("try { api + 1 }")
            .expectContains("try { for (each in channel)")
    }

    @Test
    fun cancellationCaughtAndNotThrownAgainIsReported() {
        check(
                """
                suspend fun kept(): String =
                    try {
                        load()
                    } catch (e: CancellationException) {
                        ""
                    } catch (e: Exception) {
                        ""
                    }
                """,
            )
            .expectErrorCount(1)
            .expectContains("This catch of CancellationException also catches the cancellation")
            .expectContains("Write throw e in it.")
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
