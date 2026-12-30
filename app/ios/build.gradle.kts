plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.aboutlibraries)
}

kotlin {
    // The framework the Xcode project of this folder links.
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "CrossfinKotlin"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
            implementation(project(":data:jellyfin"))
            implementation(project(":ui:app"))
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
            implementation(libs.compose.resources)
        }
    }
}

// Settings › About › Open-source licences: the plugin lists the dependencies of the device build,
// which are those of the simulator build, with their licences.
aboutLibraries {
    // The licence texts are in the repository: the build does not download them.
    offlineMode = true
    // The plugin reads the configurations named as those of the JVM unless it is told to read all.
    collect {
        all = true
        filterVariants.add("iosArm64CompileKlibraries")
    }
}

val licencesJson =
    licencesJson("exportLibraryDefinitions", "files/licences.json").also {
        it.configure {
            output = layout.buildDirectory.dir("generated/licences")
            // What the Swift package of the video player puts in the app, as its
            // docs/licensing.md lists it: the engine, the FFmpeg frameworks and their libraries.
            others =
                mapOf(
                    "AetherEngine" to "GNU LGPL 3.0 with an exception for app stores",
                    "Anime4K" to "MIT License",
                    "dav1d" to "BSD 2-Clause License",
                    "FFmpeg" to "GNU LGPL 2.1 or later",
                    "libdovi" to "MIT License",
                    "libzvbi" to "GNU LGPL 2.0 or later",
                    "libzvbi (ure.c)" to "MIT License",
                    "zimg" to "WTFPL",
                )
            texts.from(layout.projectDirectory.dir("licences"))
        }
    }

// The app reads the file as a Compose resource: the build puts these in the app.
compose.resources {
    packageOfResClass = "dev.naison.crossfin.resources"
    customDirectory("iosMain", licencesJson.flatMap { it.output })
}
