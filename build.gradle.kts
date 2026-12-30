// The plugins bring in libraries at versions with a known vulnerability: at least the versions of
// the catalog's `patched` list are used, here for the build itself and below for every module.
buildscript {
    dependencies { constraints { libs.bundles.patched.get().forEach { add("classpath", it) } } }
}

plugins {
    base
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmpLibrary) apply false
    alias(libs.plugins.metro) apply false
    alias(libs.plugins.roborazzi) apply false
    alias(libs.plugins.ktfmt)
}

// Android Lint ids of the platform and of the libraries that fail the build here. Without these
// lists most of them are warnings or hints.
// Compose: state, recomposition, modifiers, names. Known only in a module with Compose.
val lintComposeErrors =
    listOf(
        "AutoboxingStateCreation",
        "AutoboxingStateValueProperty",
        "FrequentlyChangingValue",
        "MutableCollectionMutableState",
        "ProduceStateDoesNotAssignValue",
        "RememberInComposition",
        "OpaqueUnitKey",
        "ModifierParameter",
        "ModifierFactoryExtensionFunction",
        "ModifierFactoryReturnType",
        "ModifierFactoryUnreferencedReceiver",
        "UnnecessaryComposedModifier",
        "SuspiciousModifierThen",
        "SuspiciousCompositionLocalModifierRead",
        "ComposableNaming",
        "CompositionLocalNaming",
    )

val lintErrors =
    listOf(
        // An id of these lists that lint no longer knows, after an upgrade or a typing mistake.
        "UnknownIssueId",
        // Android.
        "UseKtx",
        "HardwareIds",
        "StaticFieldLeak",
        "Recycle",
        "ObsoleteSdkInt",
        "DiscouragedApi",
        "UnusedResources",
        // Android TV.
        "MissingTvBanner",
        "MissingLeanbackLauncher",
        "MissingLeanbackSupport",
        "PermissionImpliesUnsupportedHardware",
        "UnsupportedTvHardware",
        "ImpliedTouchscreenHardware",
    )

// Android Lint ids that are switched off. The reason of each is in SuppressionsTest.
val lintDisabled =
    listOf(
        "GradleDependency",
        "NewerVersionAvailable",
        "AndroidGradlePluginVersion",
        "InsecureBaseConfiguration",
        "VectorPath",
    )

fun com.android.build.api.dsl.Lint.configure(module: Project) {
    error += lintErrors
    module.pluginManager.withPlugin("org.jetbrains.kotlin.plugin.compose") {
        error += lintComposeErrors
        // Only the Layout Inspector reads these properties.
        disable += "ModifierNodeInspectableProperties"
    }
    disable += lintDisabled
}

// The fast checks to run before reporting a change: format, Android Lint in every Android module,
// the tests of the project's own lint checks, and the rules of :konsist-tests.
val staticCheck =
    tasks.register("staticCheck") {
        dependsOn(allprojects.map { "${it.path.removeSuffix(":")}:ktfmtCheck" })
        dependsOn(":lint-checks:test", ":konsist-tests:test")
    }

subprojects {
    // Android Lint runs in every Android module, with the project's own checks (:lint-checks).
    pluginManager.withPlugin("com.android.kotlin.multiplatform.library") {
        apply(plugin = "com.android.lint")
        extensions.configure<org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension> {
            targets
                .withType<com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget>()
                .configureEach { lint.configure(project) }
        }
    }
    pluginManager.withPlugin("com.android.application") {
        extensions.configure<com.android.build.api.dsl.ApplicationExtension> {
            lint.configure(project)
        }
    }
    listOf("com.android.lint", "com.android.application").forEach { id ->
        pluginManager.withPlugin(id) {
            dependencies.add("lintChecks", project(":lint-checks"))
            val lint = "$path:lint"
            staticCheck { dependsOn(lint) }
        }
    }

    // A compiler warning fails the build, in main and test code.
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
        compilerOptions.allWarningsAsErrors = true
    }
}

allprojects {
    configurations.configureEach {
        if (isCanBeDeclared) {
            libs.bundles.patched.get().forEach { project.dependencies.constraints.add(name, it) }
        }
    }
}

// Format check of every module's Kotlin sources and Gradle scripts, part of `check`.
// Applied after the module's own plugins: ktfmt skips the android* source sets when it is applied
// before the Android KMP library plugin.
allprojects {
    afterEvaluate {
        apply(plugin = "com.ncorti.ktfmt.gradle")
        extensions.configure<com.ncorti.ktfmt.gradle.KtfmtExtension> { kotlinLangStyle() }
    }
}

// buildSrc is a build of its own, which the format tasks of the modules do not see.
val buildSrcSources = fileTree("buildSrc") { include("*.kts", "src/**/*.kt") }
val ktfmtCheckBuildSrc =
    tasks.register<com.ncorti.ktfmt.gradle.tasks.KtfmtCheckTask>("ktfmtCheckBuildSrc") {
        source = buildSrcSources
    }
val ktfmtFormatBuildSrc =
    tasks.register<com.ncorti.ktfmt.gradle.tasks.KtfmtFormatTask>("ktfmtFormatBuildSrc") {
        source = buildSrcSources
    }

tasks.ktfmtCheck { dependsOn(ktfmtCheckBuildSrc) }

tasks.ktfmtFormat { dependsOn(ktfmtFormatBuildSrc) }

// A test that hangs or eats memory fails its task, with its name in the log, instead of the CI
// runner dying.
val onCi = providers.environmentVariable("CI").isPresent

subprojects {
    tasks.withType<Test>().configureEach {
        timeout = java.time.Duration.ofMinutes(20)
        maxHeapSize = "1g"
        if (onCi) {
            testLogging {
                events("started", "passed", "skipped", "failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }
    }
}
