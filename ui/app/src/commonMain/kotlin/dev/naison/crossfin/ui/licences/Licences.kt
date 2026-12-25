package dev.naison.crossfin.ui.licences

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AppCoroutines
import dev.naison.crossfin.core.log
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A piece of software or a font the app is built with, its [licence] and the [paragraphs] of the
 * licence's text.
 */
data class LicensedProject(val name: String, val licence: String, val paragraphs: List<String>)

/** Reads the open-source licences of the installed build. */
fun interface LicencesReader {
    fun read(): List<LicensedProject>
}

/**
 * What [LicencesReader.read] gives; nothing when the file is missing or not as the build writes it.
 */
internal fun LicencesReader.readOrEmpty(): List<LicensedProject> =
    try {
        read()
    } catch (e: Exception) {
        log("licences not read", e)
        emptyList()
    }

/** Reads licences.json, which the build writes (task licencesJson of app/android). */
fun parseLicences(json: String): List<LicensedProject> {
    val file = Json.decodeFromString<LicencesFile>(json)
    return file.projects.map { LicensedProject(it.name, it.licence, file.texts[it.text]) }
}

@Serializable
private class LicencesFile(val projects: List<Project>, val texts: List<List<String>>) {
    /** [text]: its place in [texts]; projects share the text of a licence. */
    @Serializable class Project(val name: String, val licence: String, val text: Int)
}

/**
 * The list of the screen "Open-source licences", empty until [reader] has read it, off the main
 * thread; it stays empty when the licences cannot be read.
 */
@Inject
class LicencesViewModel(reader: LicencesReader, coroutines: AppCoroutines) : ViewModel() {
    private val _projects = MutableStateFlow<List<LicensedProject>>(emptyList())
    val projects: StateFlow<List<LicensedProject>> = _projects.asStateFlow()

    init {
        viewModelScope.launch {
            _projects.value = withContext(coroutines.default) { reader.readOrEmpty() }
        }
    }
}
