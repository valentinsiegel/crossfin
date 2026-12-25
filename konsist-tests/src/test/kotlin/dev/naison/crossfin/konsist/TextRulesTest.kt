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
            known =
                setOf(
                    "data/jellyfin/src/commonMain/kotlin/dev/naison/crossfin/data/jellyfin/ContinueWatching.kt continueWatching",
                    "data/jellyfin/src/commonMain/kotlin/dev/naison/crossfin/data/jellyfin/JellyfinBrowse.kt JellyfinHome",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Scrolling.kt RowScroller",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerViewModel.kt PlayerViewModel",
                ),
        )

    @Test
    fun `no cast to Outcome-Success`() =
        check(
            why =
                "`as? Outcome.Success` drops the failure without handling it, and `as` crashes on it.",
            instead = "a `when` over the Outcome with a branch for each failure.",
            found = main.matches(Regex("""\bas\??\s+(\w+\.)?Success\b""")),
            known =
                setOf(
                    "data/jellyfin/src/commonMain/kotlin/dev/naison/crossfin/data/jellyfin/JellyfinAccounts.kt JellyfinAccounts x2",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/home/HomeViewModel.kt HomeViewModel x2",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerViewModel.kt PlayerViewModel x4",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt ScreensaverModel",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/search/SearchViewModel.kt SearchViewModel",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/SettingsViewModel.kt SettingsViewModel x4",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/update/Updates.kt Updates x2",
                ),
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
            known =
                setOf(
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Buttons.kt LETTER",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Buttons.kt LETTER_EMPTY",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Cards.kt ContinueCard",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Cards.kt EpisodeCard",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Cards.kt QualityBadge",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Cards.kt badgeShadow",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Cards.kt PROGRESS_SHADE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/DetailParts.kt Backdrop",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/DetailParts.kt BACKDROP",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Settings.kt TOGGLE_OFF",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Settings.kt TOGGLE_OFF_FOCUSED",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Settings.kt SETTING_DIVIDER",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Settings.kt SETTING_FOCUSED_SECONDARY",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Settings.kt SETTING_DIMMED_NAME",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Settings.kt SETTING_DIMMED",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Settings.kt SETTING_TOGGLE_DIMMED",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Loading.kt BAND_STOPS",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Windows.kt MENU_DIMMED",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Windows.kt MENU_DETAIL_FOCUSED",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Windows.kt SWATCH_BORDER",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/home/HomeScreen.kt DOT",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/licences/LicencesScreen.kt SCROLL_TRACK",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt segmentColor x5",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt FullScreenCard x3",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt BAR_TRACK",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt BAR_SCRUB",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt PICTURE_BOX",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt FILL_DARK",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt DELAY_PANEL",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt RESET_OUTLINE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt RESET_TEXT_OFF",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerScreen.kt LOADING_VEIL",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerScreen.kt BUFFERING_VEIL",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerScreen.kt TOP_SHADE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerScreen.kt BOTTOM_SHADE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerScreen.kt BOTTOM_SHADE_MIDDLE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/SubtitleLook.kt subtitleColour x6",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/SubtitleLook.kt subtitleBackground x2",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/SubtitleLook.kt outline",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt CORNER_DARK",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt BOTTOM_DARK",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt BOTTOM_MIDDLE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/search/SearchScreen.kt LINE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Home.kt ROW_CURRENT",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Home.kt ARROW_UNUSABLE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt PREVIEW_FRAME",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt POSITION_BAR",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt PREVIEW_LABEL",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt CHECKER_LIGHT",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/Subtitles.kt CHECKER_DARK",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/signin/AddressScreen.kt TRIED_BACKGROUND",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/signin/QuickConnectScreen.kt CODE_STALE",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/signin/SignInParts.kt TILE_OUTLINE",
                ),
        )

    // Guard: no place breaks this rule today.
    @Test
    fun `the access token is put in a URL in JellyfinPlayback only`() =
        check(
            why = "A URL with the token gives access to the account: one place builds them.",
            instead = "a function of `JellyfinPlayback.kt` that returns the URL.",
            found =
                main
                    .slice { !it.path.endsWith("/JellyfinPlayback.kt") }
                    .matches(Regex("""QUERY_ACCESS_TOKEN|(?i)api_?key"""), keepStrings = true),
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
            known =
                setOf(
                    "app/android/src/main/kotlin/dev/naison/crossfin/AndroidUpdater.kt AndroidUpdater",
                    "ui/app/src/androidMain/kotlin/dev/naison/crossfin/ui/player/ExoPlayerEngine.kt EngineTrack",
                    "ui/app/src/androidMain/kotlin/dev/naison/crossfin/ui/player/ExoPlayerEngine.kt CueTimeline",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Clock.kt TimeFormat",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Images.kt ImageKind",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Loading.kt BAND_STOPS",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt SlidingPictures",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt centreShadow",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt FillButton",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerParts.kt DelayPanel",
                ),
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
