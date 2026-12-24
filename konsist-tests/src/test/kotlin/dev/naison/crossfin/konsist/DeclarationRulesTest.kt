package dev.naison.crossfin.konsist

import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.ext.list.withAnnotationNamed
import com.lemonappdev.konsist.api.provider.KoLocationProvider
import com.lemonappdev.konsist.api.provider.KoNameProvider
import com.lemonappdev.konsist.api.provider.modifier.KoActualModifierProvider
import com.lemonappdev.konsist.api.provider.modifier.KoExpectModifierProvider
import org.junit.Test

/** Rules on declarations of the main sources. */
class DeclarationRulesTest : Rules() {
    /** A `val` that holds a mutable collection or a mutable flow is state like a `var`. */
    private val holder = Regex("""(=|by)\s*(mutable\w+Of\b|Mutable\w+[<(])""")

    @Test
    fun `no top-level var and no var in an object or an enum`() =
        check(
            why = "Such a var is state shared by the whole process: no owner, no lifetime.",
            instead = "a property of a class that the dependency graph creates.",
            found =
                main
                    .properties(includeNested = false)
                    .some("top-level property")
                    .filter { it.isVar || holder.containsMatchIn(it.text) }
                    .map { it.place(it.name) } +
                    (main.objects(includeNested = true) +
                            main.companionObjects(includeNested = true) +
                            main.classes(includeNested = true).filter { it.hasEnumModifier })
                        .some("object")
                        .flatMap { o ->
                            o.properties(includeNested = false)
                                .filter { it.isVar || holder.containsMatchIn(it.text) }
                                .map { it.place("${o.name}.${it.name}") }
                        }
                        .distinct(),
            known =
                setOf(
                    "app/android/src/main/kotlin/dev/naison/crossfin/MainActivity.kt repositories",
                    "ui/app/src/androidMain/kotlin/dev/naison/crossfin/ui/player/DeviceCapabilities.kt loaded",
                    "ui/app/src/androidMain/kotlin/dev/naison/crossfin/ui/player/VideoSurface.android.kt silentPlayback",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Motion.kt HeldKey.held",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Motion.kt Keys.arrowAt",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Motion.kt Keys.swallowUp",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Motion.kt Keys.presses",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Motion.kt Keys.rowSlidePress",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/WatchChanges.kt WatchChanges.count",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerViewModel.kt PlayerStops.last",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerViewModel.kt PlayerStops.positions",
                ),
        )

    private val coreInterfaces =
        core
            .interfaces(includeNested = true)
            .filterNot { it.hasSealedModifier }
            .some("core interface")

    @Test
    fun `core interfaces declare no var`() =
        check(
            why =
                "A var in an interface lets every caller change state that the implementation owns.",
            instead = "a `val` (a `StateFlow` when it changes) and a function that changes it.",
            found =
                coreInterfaces.flatMap { i ->
                    i.properties(includeNested = false)
                        .filter { it.isVar }
                        .map { it.place("${i.name}.${it.name}") }
                },
            known =
                setOf(
                    "core/src/commonMain/kotlin/dev/naison/crossfin/core/Updates.kt Updater.automatic",
                    "core/src/commonMain/kotlin/dev/naison/crossfin/core/Updates.kt Updater.announced",
                    "core/src/commonMain/kotlin/dev/naison/crossfin/core/Updates.kt Updater.installing",
                ),
        )

    /** Suspend functions of `:core` interfaces that are right not to return an `Outcome`. */
    private val notAnOutcomeByDesign =
        setOf(
            // Its result type names each way the connection fails.
            "core/src/commonMain/kotlin/dev/naison/crossfin/core/Accounts.kt AccountRepository.connect",
            // These two read what is kept on this device.
            "core/src/commonMain/kotlin/dev/naison/crossfin/core/Accounts.kt AccountRepository.lastAccount",
            "core/src/commonMain/kotlin/dev/naison/crossfin/core/Accounts.kt AccountRepository.trackOverride",
            // False when the TV refused; on success the app is replaced.
            "core/src/commonMain/kotlin/dev/naison/crossfin/core/Updates.kt Updater.install",
        )

    @Test
    fun `suspend functions of core interfaces return Outcome`() =
        check(
            why = "A call that can fail without saying so in its type gets no error handling.",
            instead = "`suspend fun name(...): Outcome<T>`.",
            found =
                coreInterfaces
                    .flatMap { i -> i.functions(includeNested = false).map { i to it } }
                    .filter { (_, f) -> f.hasSuspendModifier }
                    .some("suspend function of a core interface")
                    .filterNot { (_, f) -> f.returnType?.name.orEmpty().startsWith("Outcome<") }
                    .map { (i, f) -> f.place("${i.name}.${f.name}") },
            known =
                notAnOutcomeByDesign +
                    setOf(
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setHdr",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setAnimations",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setScreensaver",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setPlayback",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setSubtitles",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setAudio",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setHome",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setDisplay",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setSignIn",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Settings.kt SettingsRepository.setAdvanced",
                        "core/src/commonMain/kotlin/dev/naison/crossfin/core/Accounts.kt AccountRepository.changeTrackOverride",
                    ),
        )

    /** The annotations that make the dependency graph call a constructor or a function. */
    private val inject =
        listOf(
            "Inject",
            "AssistedInject",
            "ContributesBinding",
            "ContributesIntoSet",
            "ContributesIntoMap",
            "Provides",
        )

    @Test
    fun `an injected constructor or function has no default value, except with OptionalBinding`() =
        check(
            why =
                "A default value hides a dependency from the graph: the real one may never be given.",
            instead = "a binding in the dependency graph, and the fake passed by the tests.",
            found =
                main
                    .classes(includeNested = true)
                    .flatMap { c ->
                        c.constructors
                            .filter { k ->
                                inject.any {
                                    c.hasAnnotationWithName(it) || k.hasAnnotationWithName(it)
                                }
                            }
                            .map { c to it }
                    }
                    .some("injected constructor")
                    .map { (c, k) -> c.name to k.parameters }
                    .plus(
                        main.functions(includeNested = true).withAnnotationNamed(inject).map {
                            it.name to it.parameters
                        },
                    )
                    .flatMap { (owner, parameters) ->
                        parameters
                            .filter {
                                it.hasDefaultValue() && !it.hasAnnotationWithName("OptionalBinding")
                            }
                            .map { it.place("$owner.${it.name}") }
                    },
            known =
                setOf(
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/SettingsViewModel.kt SettingsViewModel.updates",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/SettingsViewModel.kt SettingsViewModel.version",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/SettingsViewModel.kt SettingsViewModel.imageCache",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/settings/SettingsViewModel.kt SettingsViewModel.push",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/home/HomeViewModel.kt HomeViewModel.updates",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/home/HomeViewModel.kt HomeViewModel.known",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/start/StartViewModel.kt StartViewModel.settingsRead",
                ),
        )

    private val composables =
        main
            .functions(includeNested = true, includeLocal = true)
            .withAnnotationNamed("Composable")
            .some("composable")

    @Test
    fun `a composable takes no core interface`() {
        val interfaces = Regex("""\b(${coreInterfaces.joinToString("|") { it.name }})\b""")
        check(
            why = "A composable that holds a repository can call the server while it draws.",
            instead = "call it in the view model and pass the composable values and callbacks.",
            found =
                composables.flatMap { f ->
                    f.parameters
                        .filter { interfaces.containsMatchIn(it.type.text) }
                        .map { it.place("${f.name}.${it.name}") } +
                        listOfNotNull(f.receiverType)
                            .filter { interfaces.containsMatchIn(it.text) }
                            .map { f.place("${f.name}.this") }
                },
            known =
                setOf(
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/App.kt App.repositories",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/App.kt App.updater",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/App.kt Screens.repositories",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt Screensaver.home",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt Screensaver.screensaver",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt Screensaver.settings",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt Screensaver.images",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/screensaver/Screensaver.kt SystemScreensaver.repositories",
                ),
        )
    }

    private val secret = Regex("(?i)token|password|passwd|pwd|secret|credential|api_?key")
    private val string = Regex("""\b(String|CharSequence)\b""")

    /**
     * [type] is null when it is not written: the declaration is then taken as a String when its
     * [text] holds a string literal. A function type is a callback, not a value.
     */
    private fun secret(name: String, type: String?, text: String) =
        secret.containsMatchIn(name) &&
            (type?.let { "->" !in it && string.containsMatchIn(it) } ?: ('"' in text))

    @Test
    fun `no String property or parameter is named like a secret`() =
        check(
            why = "A String secret is printed by any log line or toString that reaches it.",
            instead = "a dedicated type for secrets whose toString does not print the value.",
            found =
                (main
                        .properties(includeNested = true)
                        .some("property")
                        .filter { secret(it.name, it.type?.text, it.text) }
                        .map { p ->
                            val owner = p.containingDeclaration.takeIf { it !is KoFileDeclaration }
                            p.place(
                                listOfNotNull((owner as? KoNameProvider)?.name, p.name)
                                    .joinToString("."),
                            )
                        } +
                        main.functions(includeNested = true, includeLocal = true).flatMap { f ->
                            f.variables
                                .filter { secret(it.name, it.type?.text, it.text) }
                                .map { it.place("${f.name}.${it.name}") }
                        } +
                        (main.functions(includeNested = true, includeLocal = true).map {
                                it.name to it.parameters
                            } +
                                main.classes(includeNested = true).flatMap { c ->
                                    c.constructors.map { c.name to it.parameters }
                                })
                            .flatMap { (owner, parameters) ->
                                parameters
                                    .filter { secret(it.name, it.type.text, "") }
                                    .map { it.place("$owner.${it.name}") }
                            })
                    .distinct(),
            known =
                setOf(
                    "data/jellyfin/src/commonMain/kotlin/dev/naison/crossfin/data/jellyfin/AccountStore.kt StoredAccount.token",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/signin/PasswordViewModel.kt PasswordUiState.password",
                    "core/src/commonMain/kotlin/dev/naison/crossfin/core/Accounts.kt signIn.password",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/signin/PasswordScreen.kt PASSWORD",
                    "data/jellyfin/src/commonMain/kotlin/dev/naison/crossfin/data/jellyfin/Connection.kt api.token",
                    "data/jellyfin/src/commonMain/kotlin/dev/naison/crossfin/data/jellyfin/JellyfinAccounts.kt signIn.password",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/signin/PasswordViewModel.kt onPasswordChange.password",
                ),
        )

    // Guard: no place breaks this rule today.
    @Test
    fun `no import gives another name to a declaration that a rule looks for`() {
        val names =
            inject +
                coreInterfaces.map { it.name } +
                listOf("Composable", "Stable", "Immutable", "OptionalBinding", "Color", "Outcome")
        check(
            why = "The rules find these declarations by their name: under another one they pass.",
            instead = "the name of the declaration.",
            found =
                main.imports
                    .filter { it.alias != null && it.name.substringAfterLast('.') in names }
                    .map { it.place(it.name) },
        )
    }

    @Test
    fun `an actual declaration is in the package of its expect, in a file named like it - Name-platform-kt`() {
        val declarations =
            main.files.flatMap { file ->
                file.declarations(includeNested = false, includeLocal = false).map { file to it }
            }
        val expected =
            declarations
                .filter { (_, d) -> d is KoExpectModifierProvider && d.hasExpectModifier }
                .some("expect declaration")
                .map { (file, d) ->
                    Triple(file.packagee?.name, file.name, (d as KoNameProvider).name)
                }
        check(
            why = "An actual is found by the name of its file, next to its expect.",
            instead = "`Name.android.kt` in androidMain, in the same package as the expect.",
            found =
                declarations
                    .filter { (_, d) -> d is KoActualModifierProvider && d.hasActualModifier }
                    .some("actual declaration")
                    .filterNot { (file, d) ->
                        val platform = ".${file.sourceSetName.removeSuffix("Main")}"
                        file.name.endsWith(platform) &&
                            Triple(
                                file.packagee?.name,
                                file.name.removeSuffix(platform),
                                (d as KoNameProvider).name,
                            ) in expected
                    }
                    .map { (_, d) -> (d as KoLocationProvider).place((d as KoNameProvider).name) },
            known =
                setOf(
                    "ui/app/src/androidMain/kotlin/dev/naison/crossfin/ui/player/LanguageName.android.kt languageName",
                    "ui/app/src/androidMain/kotlin/dev/naison/crossfin/ui/player/VideoSurface.android.kt rememberEngineFactory",
                    "ui/app/src/androidMain/kotlin/dev/naison/crossfin/ui/player/VideoSurface.android.kt VideoSurface",
                    "ui/app/src/androidMain/kotlin/dev/naison/crossfin/ui/player/VideoSurface.android.kt Subtitles",
                ),
        )
    }

    private val state = Regex("""\bby\s+\w+StateOf\b""")

    @Test
    fun `a Stable or Immutable type has no var, except private or held by Compose state`() =
        check(
            why =
                "Compose skips a composable whose stable arguments are equal: it misses the change.",
            instead = "`var x by mutableStateOf(...)`, a private var, or a `val`.",
            found =
                (main.classes(includeNested = true) + main.interfaces(includeNested = true))
                    .withAnnotationNamed("Stable", "Immutable")
                    .some("Stable or Immutable type")
                    .flatMap { c ->
                        c.properties(includeNested = false)
                            .filter {
                                it.isVar &&
                                    !it.hasPrivateModifier &&
                                    !state.containsMatchIn(it.text)
                            }
                            .map { it.place("${c.name}.${it.name}") }
                    },
            known =
                setOf(
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/home/Carousel.kt HeroLayer.zoomJob",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/home/Carousel.kt HeroMotion.changes",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Crossfade.kt Shown.changes",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Loading.kt Arrival.open",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Loading.kt Arrival.motion",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Loading.kt Leave.motion",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Loading.kt Leave.lastDelay",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Cards.kt Mark.lastProgress",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/design/Cards.kt Mark.marks",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerMotion.kt Presence.instantIn",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerMotion.kt Presence.value",
                    "ui/app/src/commonMain/kotlin/dev/naison/crossfin/ui/player/PlayerMotion.kt Presence.leaving",
                ),
        )
}
