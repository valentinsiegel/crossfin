plugins { alias(libs.plugins.kotlin.jvm) }

// The lint API version is the Android Gradle plugin version with 23 added to its major number.
val lint =
    libs.versions.agp.get().split(".").let { (major, minor, patch) ->
        "${major.toInt() + 23}.$minor.$patch"
    }

dependencies {
    compileOnly("com.android.tools.lint:lint-api:$lint")
    testImplementation("com.android.tools.lint:lint:$lint")
    testImplementation("com.android.tools.lint:lint-tests:$lint")
    testImplementation(libs.junit)
}
