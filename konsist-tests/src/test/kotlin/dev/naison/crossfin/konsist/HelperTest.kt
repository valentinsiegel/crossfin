package dev.naison.crossfin.konsist

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests of the helpers, and of what Konsist read. */
class HelperTest {
    private val found = listOf(Place("A.kt a", "A.kt:3"), Place("B.kt b", "B.kt:7"))

    private fun problem(known: Set<String>) = problem("rule", "why", "instead", found, known)

    @Test fun `places that are all known pass`() = assertNull(problem(setOf("A.kt a", "B.kt b")))

    @Test
    fun `a place that is not known fails with the whole message`() =
        assertEquals(
            "Rule: rule.\nWhy: why\nWrite instead: instead\n" +
                "Places that break the rule:\n  B.kt:7  b\n$ASK",
            problem(setOf("A.kt a")),
        )

    @Test
    fun `a known place that no longer breaks the rule fails`() =
        assertTrue(
            problem(setOf("A.kt a", "B.kt b", "C.kt c"))!!.contains(
                "remove from the list:\n  C.kt c",
            ),
        )

    @Test
    fun `a second place with the key of a known one fails`() {
        val twice = found + Place("A.kt a", "A.kt:9")
        assertTrue(
            problem("rule", "why", "instead", twice, setOf("A.kt a", "B.kt b"))!!.contains(
                "Places that break the rule:\n  A.kt:3,9  a x2\n",
            ),
        )
        assertNull(problem("rule", "why", "instead", twice, setOf("A.kt a x2", "B.kt b")))
    }

    @Test
    fun `comments and string contents are left out, code in a template is kept`() {
        val text = "a // b\n/* c\n */ d \"e \${f(\"g\")} h\" 'i' \"\"\"j\"k\"\"\" l"
        assertEquals(
            "a     \n    \n    d \"  \${f(\" \")}  \" 'i' \"\"\"   \"\"\" l",
            text.codeOnly(),
        )
        assertEquals(
            "a     \n    \n    d " + text.substringAfter("d "),
            text.codeOnly(keepStrings = true),
        )
    }

    @Test
    fun `no rule of this module is skipped`() =
        assertEquals(
            emptyList<String>(),
            root
                .resolve("konsist-tests/src")
                .walk()
                .filter { it.isFile && Regex("""\bIgnore\b""") in it.readText().codeOnly() }
                .map { it.name }
                .toList(),
        )

    @Test
    fun `every scope of the rules holds files`() =
        mapOf("main" to main, "tests" to tests, "core" to core, "data" to data, "ui" to ui)
            .forEach { (name, scope) ->
                assertTrue(
                    "The scope `$name` is empty: its rules check nothing.",
                    scope.files.isNotEmpty(),
                )
            }

    @Test
    fun `Konsist read every Kotlin file of the modules`() =
        assertEquals(
            "Kotlin files on disk that Konsist did not read, or the reverse",
            modules
                .flatMap {
                    root.resolve("$it/src").walk().filter { file -> file.extension == "kt" }
                }
                .map { it.relativeTo(root).path }
                .sorted(),
            all.files.map { it.rel }.sorted(),
        )
}
