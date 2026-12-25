package dev.naison.crossfin.konsist

import org.junit.Test

/** Rules on the text of the code, with comments and string literals left out. */
class TextRulesTest : Rules() {
    @Test
    fun `no not-null assertion`() =
        check(
            why = "`!!` crashes the app when the value is null.",
            instead = "`?:` with the value or the return for the null case, or a non-null type.",
            found = main.matches(Regex("""!!""")),
            known = setOf(),
        )

    @Test
    fun `no cast to Outcome-Success`() =
        check(
            why =
                "`as? Outcome.Success` drops the failure without handling it, and `as` crashes on it.",
            instead = "a `when` over the Outcome with a branch for each failure.",
            found = main.matches(Regex("""\bas\??\s+(\w+\.)?Success\b""")),
            known = setOf(),
        )

    @Test
    fun `a colour literal is written in the design tokens only`() =
        check(
            why = "A colour written in a screen is missing from the palette and from its changes.",
            instead = "a colour of `$TOKENS`; add it there when it is missing.",
            found =
                main
                    .slice { it.rel != "ui/app/src/commonMain/kotlin/dev/naison/crossfin/$TOKENS" }
                    .matches(Regex("""\bColor\s*\(""")),
            known = setOf(),
        )

    // Guard: no place breaks this rule today.
    @Test
    fun `no URL gets the access token`() =
        check(
            why = "A URL with the token gives access to the account, and URLs end up in logs.",
            instead =
                "the `authorization` of `Connection.Signed`, sent as the Authorization header; " +
                    "`withoutToken` of `JellyfinPlayback.kt` for a URL the server built.",
            found =
                main.matches(Regex("QUERY_ACCESS_TOKEN")) +
                    main
                        .slice { !it.path.endsWith("/JellyfinPlayback.kt") }
                        .matches(Regex("""(?i)api_?key"""), keepStrings = true),
        )

    @Test
    fun `no fully qualified name in code`() =
        check(
            why = "The rules on imports see what a file uses in its imports only.",
            instead = "an import and the short name.",
            found =
                main.matches(
                    Regex(
                        """^(?!import |package ).*?(?<![\w.])(java|javax|android|androidx|kotlin|kotlinx|org|com|dev|io|okhttp3|coil3)\.[a-z]\w*\.\w""",
                    ),
                ),
            known = setOf(),
        )

    // `src/serverTest` is left out: its tests are run by `:data:jellyfin:serverTest` only.
    @Test
    fun `tests read no environment variable and no local-properties, and skip nothing`() =
        check(
            why =
                "A test that reaches a real server, or is skipped without one, proves nothing in `check`.",
            instead =
                "a fake server (`TestJellyfin`); a test of a real server lives in `src/serverTest`.",
            found =
                tests
                    .slice { it.sourceSetName != "serverTest" }
                    .matches(
                        Regex(
                            """System\.get(env|Property)|\bProperties\(|\bAssume\b|\bassume[A-Z]\w*\(|\bIgnore\b|local\.properties""",
                        ),
                        keepStrings = true,
                    ),
        )

    // Guard: no place breaks this rule today.
    @Test
    fun `the English and the French strings have the same names`() {
        val names =
            listOf("values", "values-fr").map { folder ->
                val path = "$STRINGS/$folder/strings.xml"
                root.resolve(path).readLines().withIndex().mapNotNull { (index, line) ->
                    STRING_NAME.find(line)?.let { Place("$path ${it.value}", "$path:${index + 1}") }
                }
            }
        val (english, french) = names.map { all -> all.some("string").map { it.name }.toSet() }
        check(
            why = "A string missing in one language is shown in the other one, or not built.",
            instead = "the same `name` in both `strings.xml` files.",
            found =
                names[0].filter { it.name !in french } + names[1].filter { it.name !in english },
        )
    }

    private val Place.name
        get() = key.substringAfter(' ')

    private companion object {
        const val TOKENS = "ui/design/Tokens.kt"
        const val STRINGS = "ui/app/src/commonMain/composeResources"
        val STRING_NAME = Regex("""<(string|plurals) name="[^"]+"""")
    }
}
