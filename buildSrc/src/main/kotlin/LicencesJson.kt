import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register

/**
 * The task `licencesJson` of an app, for Settings › About › Open-source licences. [export]: the
 * task of the aboutLibraries plugin that lists the app's dependencies. [file]: the path of the file
 * written, from the task's output folder.
 */
fun Project.licencesJson(export: String, file: String): TaskProvider<LicencesJson> =
    tasks.register<LicencesJson>("licencesJson") {
        dependsOn(export)
        libraries.set(layout.buildDirectory.file("generated/aboutLibraries/aboutlibraries.json"))
        names.set(layout.settingsDirectory.file("app/android/licences/names.json"))
        root.set(layout.settingsDirectory)
        fonts.from(
            layout.settingsDirectory.dir("ui/app/src/commonMain/composeResources/font").asFileTree,
        )
        texts.from(
            layout.settingsDirectory.dir("app/android/licences").asFileTree,
            layout.settingsDirectory.file("LICENSE"),
            layout.settingsDirectory
                .dir("ui/app/src/commonMain/composeResources/files/licenses")
                .asFileTree,
        )
        others.convention(emptyMap())
        this.file.set(file)
    }

/**
 * Writes [file]: one line per project and per font, A to Z, with its licence and the paragraphs of
 * its text. app/android/licences/names.json gives the names: "projects" by group or group:artifact,
 * or their start (the longest one wins), "fonts" by file, "licences" by SPDX id or published name,
 * "texts" by project (when its text has its own copyright line) or by licence. A dependency, font
 * or licence without its name or text fails the build. [others]: the projects in the app that are
 * not Gradle dependencies, each with the name of its licence.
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

    @get:Input abstract val others: MapProperty<String, String>

    /** What the paths of "texts" start from. */
    @get:Internal abstract val root: DirectoryProperty

    @get:Input abstract val file: Property<String>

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
        val projects =
            known["projects"].map().keys.map { it.toString() }.sortedByDescending { it.length }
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
                } +
                fonts.files.map { name("fonts", it.name) to "SIL Open Font License 1.1" } +
                others.get().toList()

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
        val written = output.file(file).get().asFile
        written.parentFile.mkdirs()
        written.writeText(JsonOutput.toJson(json))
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

    private fun Any?.map() = this as Map<*, *>
}
