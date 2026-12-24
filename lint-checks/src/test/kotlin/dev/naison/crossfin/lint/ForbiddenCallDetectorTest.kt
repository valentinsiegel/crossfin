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
            .expectContains("kotlinx.coroutines.GlobalScope is not used here: use a scope")
            .expectContains("kotlinx.coroutines.CoroutineScope is not used here")
            .expectContains("kotlinx.coroutines.MainScope is not used here")
            .expectContains("kotlinx.coroutines.Dispatchers.IO is not used here: take the")
            .expectContains("kotlinx.coroutines.Dispatchers.Default is not used here")
            .expectContains("kotlinx.coroutines.Dispatchers.Main is not used here")
            .expectContains("kotlinx.coroutines.Dispatchers.Unconfined is not used here")
            .expectContains("kotlin.io.println is not used here: call the project's logger.")
            .expectContains("kotlin.io.print is not used here")
            .expectContains("android.util.Log is not used here")
            .expectContains("java.lang.Thread.sleep is not used here: it blocks")
            .expectContains("kotlin.runCatching is not used here: it also catches")
            .expectContains("java.net.URL.openConnection is not used here: network requests")
            .expectContains("Do not suppress or baseline this without the owner's agreement.")
    }

    @Test
    fun aNameIsAllowedInTheFilesOfItsRule() {
        val request =
            """
            package dev.naison.crossfin
            fun request() = java.net.URL("https://example.org").openConnection()
            """
        check(
                ForbiddenCallDetector.ISSUE,
                kotlin("src/dev/naison/crossfin/data/jellyfin/Calls.kt", request).indented(),
                kotlin("src/dev/naison/crossfin/AndroidUpdater.kt", request).indented(),
            )
            .expectClean()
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
