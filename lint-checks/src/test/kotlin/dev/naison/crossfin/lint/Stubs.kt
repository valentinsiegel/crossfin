package dev.naison.crossfin.lint

import com.android.tools.lint.checks.infrastructure.TestFile
import com.android.tools.lint.checks.infrastructure.TestFiles.java
import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import com.android.tools.lint.checks.infrastructure.TestLintResult
import com.android.tools.lint.checks.infrastructure.TestLintTask.lint
import com.android.tools.lint.detector.api.Issue

/** The parts of Compose, of the coroutines library and of Android that the test sources use. */
private val STUBS =
    arrayOf(
        kotlin(
                """
                package androidx.compose.runtime
                annotation class Composable
                inline fun <T> remember(calculation: () -> T): T = calculation()
                fun LaunchedEffect(key: Any?, block: suspend () -> Unit) {}
                """,
            )
            .indented(),
        kotlin(
                """
                package androidx.compose.ui
                interface Modifier { companion object : Modifier }
                """,
            )
            .indented(),
        kotlin(
                """
                package androidx.compose.ui.focus
                class FocusRequester
                """,
            )
            .indented(),
        kotlin(
                """
                package kotlinx.coroutines
                typealias CancellationException = java.util.concurrent.CancellationException
                interface CoroutineScope
                object GlobalScope : CoroutineScope
                fun CoroutineScope(context: Any?): CoroutineScope = TODO()
                fun MainScope(): CoroutineScope = TODO()
                object Dispatchers {
                    val IO = Any()
                    val Default = Any()
                    val Main = Any()
                    val Unconfined = Any()
                }
                fun <T> runBlocking(block: suspend () -> T): T = TODO()
                fun CoroutineScope.launch(block: suspend () -> Unit) {}
                suspend fun <T> withContext(context: Any?, block: suspend () -> T): T = block()
                suspend fun delay(millis: Long) {}
                suspend fun ensureActive() {}
                interface ChannelIterator<E> {
                    suspend operator fun hasNext(): Boolean
                    operator fun next(): E
                }
                interface Channel<E> { operator fun iterator(): ChannelIterator<E> }
                """,
            )
            .indented(),
        java(
                """
                package android.util;
                public class Log {
                    public static int w(String tag, String message) { return 0; }
                }
                """,
            )
            .indented(),
    )

/** Runs the check of [issue] on [files]. */
internal fun check(issue: Issue, vararg files: TestFile): TestLintResult =
    lint().allowMissingSdk().files(*STUBS, *files).issues(issue).run()
