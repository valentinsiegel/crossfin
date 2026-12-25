import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.aboutlibraries)
}

// versionCode: one more for each pull request merged on main (they are squash-merged).
// A shallow clone counts only its own commits: the release workflow checks out the full history.
val commitCount: Int =
    providers
        .exec { commandLine("git", "rev-list", "--count", "HEAD") }
        .standardOutput
        .asText
        .get()
        .trim()
        .toInt()

android {
    namespace = "dev.naison.crossfin"
    compileSdk {
        version =
            release(libs.versions.androidCompileSdk.get().toInt()) {
                minorApiLevel = libs.versions.androidCompileSdkMinor.get().toInt()
            }
    }

    defaultConfig {
        applicationId = "dev.naison.crossfin"
        minSdk = libs.versions.androidMinSdk.get().toInt()
        targetSdk = libs.versions.androidTargetSdk.get().toInt()
        versionCode = commitCount
        versionName = "${providers.gradleProperty("crossfin.version").get()}.$commitCount"
        // Where updates come from. -Pcrossfin.updateUrl=https://... gives another server to a test
        // build; the updater asks nothing of an address that is not https.
        val updateUrl =
            providers.gradleProperty("crossfin.updateUrl").getOrElse("https://api.github.com")
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
    }

    buildFeatures { buildConfig = true }

    // The release key stays on the machine that builds: local.properties gives its file and
    // passwords. Without them the release APK is built unsigned.
    val local =
        Properties().apply {
            rootProject.file("local.properties").takeIf { it.exists() }?.reader()?.use(::load)
        }
    val releaseKey =
        local.getProperty("crossfin.release.storeFile")?.let { path ->
            signingConfigs.create("release") {
                storeFile = file(path)
                storePassword = local.getProperty("crossfin.release.storePassword")
                keyAlias = local.getProperty("crossfin.release.keyAlias")
                keyPassword = local.getProperty("crossfin.release.keyPassword")
            }
        }

    buildTypes {
        debug {
            // Debug and release install side by side.
            applicationIdSuffix = ".debug"
        }
        release {
            signingConfig = releaseKey
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":data:jellyfin"))
    implementation(project(":ui:app"))
    implementation(libs.androidx.activityCompose)
    testImplementation(kotlin("test-junit"))
    testImplementation(libs.robolectric)
}

// Settings › About › Open-source licences: the plugin lists the release build's dependencies with
// their licences.
aboutLibraries {
    // The licence texts are in the repository: the build does not download them.
    offlineMode = true
    collect { filterVariants.add("release") }
}

val licencesJson =
    tasks.register<LicencesJson>("licencesJson") {
        dependsOn("exportLibraryDefinitions")
        libraries = layout.buildDirectory.file("generated/aboutLibraries/aboutlibraries.json")
        names = layout.projectDirectory.file("licences/names.json")
        root = layout.settingsDirectory
        fonts.from(
            layout.settingsDirectory.dir("ui/app/src/commonMain/composeResources/font").asFileTree,
        )
        texts.from(
            layout.projectDirectory.dir("licences").asFileTree,
            layout.settingsDirectory.file("LICENSE"),
            layout.settingsDirectory
                .dir("ui/app/src/commonMain/composeResources/files/licenses")
                .asFileTree,
        )
    }

androidComponents {
    onVariants {
        it.sources.assets?.addGeneratedSourceDirectory(licencesJson, LicencesJson::output)
    }
}

/**
 * Writes licences.json: one line per project and per font, A to Z, with its licence and the
 * paragraphs of its text. licences/names.json gives the names: "projects" by group or
 * group:artifact, or their start (the longest one wins), "fonts" by file, "licences" by SPDX id or
 * published name, "texts" by project (when its text has its own copyright line) or by licence. A
 * dependency, font or licence without its name or text fails the build.
 */
@CacheableTask
abstract class LicencesJson : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val libraries: RegularFileProperty

    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val names: RegularFileProperty

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val fonts: ConfigurableFileCollection

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val texts: ConfigurableFileCollection

    /** What the paths of "texts" start from. */
    @get:Internal abstract val root: DirectoryProperty

    @get:OutputDirectory abstract val output: DirectoryProperty

    @TaskAction
    fun write() {
        val known = JsonSlurper().parse(names.get().asFile).map()
        fun name(kind: String, key: String?) =
            known[kind].map()[key]?.toString()
                ?: throw GradleException(
                    "\"$key\" is missing in \"$kind\" of ${names.get().asFile}",
                )

        val exported = JsonSlurper().parse(libraries.get().asFile).map()
        val published = exported["licenses"].map()
        val projects = known["projects"].map().keys.sortedByDescending { it.length }
        val lines =
            (exported["libraries"] as List<*>)
                .map { it.map() }
                .map { library ->
                    val id = library["uniqueId"].toString()
                    val project = projects.firstOrNull {
                        id == it || (id.startsWith(it) && id[it.length] in ".:-")
                    }
                    val licence =
                        (library["licenses"] as List<*>).singleOrNull()?.let { published[it].map() }
                            ?: throw GradleException("$id does not have one licence")
                    name("projects", project ?: id) to
                        name("licences", (licence["spdxId"] ?: licence["name"])?.toString())
                } + fonts.files.map { name("fonts", it.name) to "SIL Open Font License 1.1" }

        val sorted = lines.distinct().sortedBy { it.first.lowercase() }
        sorted
            .groupBy { it.first }
            .values
            .firstOrNull { it.size > 1 }
            ?.let {
                throw GradleException(
                    "${it.first().first} has several licences: name its parts apart in ${names.get().asFile}",
                )
            }
        val files = sorted.map { (project, licence) ->
            if (project in known["texts"].map()) name("texts", project) else name("texts", licence)
        }
        val used = files.distinct()
        val json =
            mapOf(
                "projects" to
                    sorted.mapIndexed { i, (project, licence) ->
                        mapOf(
                            "name" to project,
                            "licence" to licence,
                            "text" to used.indexOf(files[i]),
                        )
                    },
                "texts" to used.map { paragraphs(root.file(it).get().asFile.readText()) },
            )
        output.file("licences.json").get().asFile.writeText(JsonOutput.toJson(json))
    }

    /** The paragraphs of [text], the lines cut at about 75 characters joined again. */
    private fun paragraphs(text: String) =
        text
            .replace("\r", "")
            .split(Regex("\n\\s*\n"))
            .map { paragraph ->
                val lines =
                    paragraph.lines().map { it.trim() }.filter { line -> line.any { it != '-' } }
                lines.foldIndexed("") { i, joined, line ->
                    joined +
                        (if (i == 0) ""
                        else if (lines[i - 1].length < 50 || line.startsWith("*")) "\n" else " ") +
                        line
                }
            }
            .filter { it.isNotEmpty() }

    @Suppress("UNCHECKED_CAST") private fun Any?.map() = this as Map<String, Any?>
}
