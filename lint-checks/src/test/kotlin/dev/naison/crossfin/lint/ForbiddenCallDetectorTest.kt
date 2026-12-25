package dev.naison.crossfin.lint

import com.android.tools.lint.checks.infrastructure.TestFiles.kotlin
import org.junit.Test

class ForbiddenCallDetectorTest {
    private val source =
        """
        package dev.naison.crossfin.ui
        import android.util.Log
        import java.net.URL
        import kotlinx.coroutines.*

        fun forbidden(given: CoroutineScope) {
            runBlocking { }
            GlobalScope.launch { }
            CoroutineScope(Dispatchers.IO)
            MainScope()
            listOf(Dispatchers.Default, Dispatchers.Main, Dispatchers.Unconfined)
            println("text")
            print("text")
            Log.w("tag", "text")
            Thread.sleep(10)
            runCatching { }
            URL("https://example.org").openConnection()
        }
        """

    @Test
    fun eachNameOfTheTableIsReported() {
        check(ForbiddenCallDetector.ISSUE, kotlin(source).indented())
            .expectErrorCount(14)
            .expectContains("kotlinx.coroutines.runBlocking is not used here: it blocks")
            .expectContains(
                "kotlinx.coroutines.GlobalScope is not used here: use a scope that is given",
            )
            .expectContains("kotlinx.coroutines.CoroutineScope is not used here")
            .expectContains("kotlinx.coroutines.MainScope is not used here")
            .expectContains(
                "kotlinx.coroutines.Dispatchers.IO is not used here: take AppCoroutines",
            )
            .expectContains("kotlinx.coroutines.Dispatchers.Default is not used here")
            .expectContains(
                "kotlinx.coroutines.Dispatchers.Main is not used here: to wait on the main",
            )
            .expectContains("kotlinx.coroutines.Dispatchers.Unconfined is not used here")
            .expectContains(
                "kotlin.io.println is not used here: call log(message, cause) of module",
            )
            .expectContains("kotlin.io.print is not used here")
            .expectContains("android.util.Log is not used here")
            .expectContains("java.lang.Thread.sleep is not used here: it blocks")
            .expectContains("kotlin.runCatching is not used here: it also catches")
            .expectContains("java.net.URL.openConnection is not used here: network requests")
            .expectContains("Do not suppress or baseline this without the owner's agreement.")
    }

    @Test
    fun aNameUnderAnotherNameAndAReferenceToItAreReported() {
        check(
                ForbiddenCallDetector.ISSUE,
                kotlin(
                        """
                        package dev.naison.crossfin.ui
                        import android.util.Log
                        import kotlinx.coroutines.Dispatchers.IO as Background
                        import kotlinx.coroutines.GlobalScope as G
                        import kotlinx.coroutines.launch
                        import kotlinx.coroutines.Dispatchers

                        typealias Everywhere = kotlinx.coroutines.GlobalScope

                        fun hidden() {
                            listOf(Background)
                            G.launch { }
                            Everywhere.launch { }
                            val io = Dispatchers::IO
                            val print: (Any?) -> Unit = ::println
                            val log: (String, String) -> Int = Log::w
                        }
                        """,
                    )
                    .indented(),
            )
            .expectErrorCount(6)
            .expectContains("listOf(Background)")
            .expectContains("G.launch { }")
            .expectContains("Everywhere.launch { }")
            .expectContains("Dispatchers::IO")
            .expectContains("::println")
            .expectContains("Log::w")
    }

    @Test
    fun callsWithTheSameEffectAreReported() {
        check(
                ForbiddenCallDetector.ISSUE,
                kotlin(
                        """
                        package dev.naison.crossfin.ui

                        fun same(failure: Exception) {
                            System.out.println("text")
                            System.err.print("text")
                            failure.printStackTrace()
                            java.util.concurrent.TimeUnit.SECONDS.sleep(1)
                            java.net.URL("https://example.org").openStream()
                        }
                        """,
                    )
                    .indented(),
            )
            .expectErrorCount(5)
            .expectContains("java.io.PrintStream is not used here")
            .expectContains("java.lang.Throwable.printStackTrace is not used here")
            .expectContains("java.util.concurrent.TimeUnit.sleep is not used here")
            .expectContains("java.net.URL.openStream is not used here")
    }

    @Test
    fun aNameIsAllowedInTheFilesOfItsRule() {
        val request =
            """
            package dev.naison.crossfin
            fun request() = java.net.URL("https://example.org").openConnection()
            """
        val sink =
            """
            package dev.naison.crossfin.core
            fun sink() = android.util.Log.d("tag", "text")
            """
        val coroutines =
            """
            package dev.naison.crossfin
            import kotlinx.coroutines.*
            val app = listOf(CoroutineScope(SupervisorJob() + Dispatchers.Main), Dispatchers.IO)
            """
        val wait =
            """
            package dev.naison.crossfin.ui.design
            import kotlinx.coroutines.*
            suspend fun mainDelay(millis: Long) = withContext(Dispatchers.Main) { delay(millis) }
            """
        check(
                ForbiddenCallDetector.ISSUE,
                kotlin("src/dev/naison/crossfin/data/jellyfin/Calls.kt", request).indented(),
                kotlin("src/dev/naison/crossfin/AndroidUpdater.kt", request).indented(),
                kotlin("src/dev/naison/crossfin/core/Log.android.kt", sink).indented(),
                kotlin("src/dev/naison/crossfin/CrossfinApp.kt", coroutines).indented(),
                kotlin("src/dev/naison/crossfin/ui/design/Motion.kt", wait).indented(),
            )
            .expectClean()
    }

    @Test
    fun aRequestIsReportedInAFileWhosePathOnlyLooksLikeAnAllowedOne() {
        val request =
            """
            package dev.naison.crossfin.ui
            fun request() = java.net.URL("https://example.org").openStream()
            """
        check(
                ForbiddenCallDetector.ISSUE,
                kotlin("src/dev/naison/crossfin/ui/update/UpdaterBadge.kt", request).indented(),
                kotlin("src/dev/naison/crossfin/ui/home/data/Covers.kt", request).indented(),
            )
            .expectErrorCount(2)
    }

    @Test
    fun theFileThatWaitsOnTheMainThreadNamesNoOtherDispatcherAndNoScope() {
        val other =
            """
            package dev.naison.crossfin.ui.design
            import kotlinx.coroutines.*
            val other = listOf(Dispatchers.IO, MainScope())
            """
        check(
                ForbiddenCallDetector.ISSUE,
                kotlin("src/dev/naison/crossfin/ui/design/Motion.kt", other).indented(),
            )
            .expectErrorCount(2)
    }

    @Test
    fun namesThatOnlyLookAlikeAreClean() {
        check(
                ForbiddenCallDetector.ISSUE,
                kotlin(
                        """
                        package dev.naison.crossfin.ui
                        import kotlinx.coroutines.CoroutineScope
                        import kotlinx.coroutines.launch

                        object Dispatchers { val IO = 1 }
                        enum class Screen { Main, Default }
                        class Printer { fun println(text: String) {} }
                        fun <T> runCatchingRequest(block: () -> T) = block()
                        fun sleep(millis: Long) {}

                        fun allowed(given: CoroutineScope, own: Printer) {
                            given.launch { }
                            own.println("text")
                            runCatchingRequest { Dispatchers.IO }
                            sleep(10)
                            listOf(Screen.Main, Screen.Default)
                        }
                        """,
                    )
                    .indented(),
            )
            .expectClean()
    }

    @Test
    fun testSourcesAreNotChecked() {
        check(
                ForbiddenCallDetector.ISSUE,
                kotlin("test/dev/naison/crossfin/ui/SomeTest.kt", source).indented(),
            )
            .expectClean()
    }
}
