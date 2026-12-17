package dev.naison.crossfin.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.LetterStart
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.signInAgainIfEnded
import dev.naison.crossfin.ui.design.ImageKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/** A poster of the grid. [remaining]: episodes left, for a show. */
data class Poster(
    val id: String,
    val title: String,
    val image: String?,
    val kind: ImageKind,
    val watched: Boolean,
    val remaining: Int?,
    val open: Screen,
)

/** The letter rail: `#` then A to Z. */
val LETTERS = listOf('#') + ('A'..'Z')

/** Where each letter of [LETTERS] starts in the library, in the server's order (one entry per letter). */
data class Letters(val starts: List<LetterStart>) {
    fun indexOf(letter: Char): Int = starts.first { it.letter == letter }.index

    fun isEmpty(letter: Char): Boolean = starts.none { it.letter == letter && it.hasTitles }

    /** The letter of the title at [index]: the last letter with titles that starts at or before it. */
    fun letterAt(index: Int): Char = starts.lastOrNull { it.hasTitles && it.index <= index }?.letter ?: '#'
}

/**
 * [posters] null: loading (board ShLoad1); else one entry per title of the library, null while its
 * page is not loaded. [letters] null while the rail loads, or for good when it failed
 * ([lettersFailed]): every letter is then usable and asks its start when pressed.
 * [libraries]: the tabs; [libraryId] the open one. [unreachable]: board ShErr1.
 * [nextPageFailed]: the toast of board LiNextErr, until shown.
 */
data class LibraryUiState(
    val libraryId: String,
    val libraries: List<Library>,
    val posters: List<Poster?>? = null,
    val letters: Letters? = null,
    val lettersFailed: Boolean = false,
    val unreachable: Boolean = false,
    val nextPageFailed: Boolean = false,
)

/** What the user can do on a library. Default bodies do nothing, for screenshots. */
interface LibraryActions {
    fun openLibrary(library: Library) {}
    fun openSearch() {}
    fun openSettings() {}
    fun open(poster: Poster) {}

    /** The grid shows the titles from [first] to [last]: their pages, and the ones around, are loaded. A failed page is not asked again. */
    fun show(first: Int, last: Int) {}

    /** The focus tries to reach the title at [index]: its page is asked if it is not there, also after a failure. */
    fun need(index: Int) {}

    /** Where [letter] starts, or null when it cannot be known. */
    suspend fun indexOfLetter(letter: Char): Int? = null
    fun retry() {}
    fun back() {}
    fun toastShown() {}
}

/**
 * A library: the first page and the letter rail load in parallel; the grid shows as soon as the
 * first page is there, the rail when its starts are there. The other pages load as the grid shows
 * them, so that a jump to a letter loads only the page around it. A failed page shows the toast
 * once and is asked again only when the focus tries to reach it anew.
 */
class LibraryViewModel(
    private val repository: LibraryRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    libraryId: String,
    libraries: List<Library>,
    private val navigate: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
    private val leave: () -> Unit,
) : ViewModel(), LibraryActions {
    private val _state = MutableStateFlow(LibraryUiState(libraryId, libraries))
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    /** Parent of the loads of the open library: cancelled when another library opens. */
    private var session = Job()
    private val loadedPages = mutableSetOf<Int>()
    private val loadingPages = mutableSetOf<Int>()
    private val failedPages = mutableSetOf<Int>()

    init {
        load()
    }

    /** A tab opens its library in this screen: Back still goes to Home (board NavBack). */
    override fun openLibrary(library: Library) {
        if (library.id == _state.value.libraryId) return
        _state.update { it.copy(libraryId = library.id) }
        load()
    }

    override fun openSearch() = navigate(Screen.Search)

    override fun openSettings() = navigate(Screen.Settings)

    override fun open(poster: Poster) = navigate(poster.open)

    override fun retry() = load()

    override fun back() = leave()

    override fun toastShown() = _state.update { it.copy(nextPageFailed = false) }

    override fun show(first: Int, last: Int) {
        val total = _state.value.posters?.size ?: return
        if (total == 0) return
        val from = (first - PREFETCH).coerceAtLeast(0) / PAGE
        val to = (last + PREFETCH).coerceIn(0, total - 1) / PAGE
        for (page in from..to) {
            if (page !in loadedPages && page !in loadingPages && page !in failedPages) loadPage(page)
        }
    }

    override fun need(index: Int) {
        val page = index / PAGE
        if (page !in loadedPages && page !in loadingPages) loadPage(page)
    }

    override suspend fun indexOfLetter(letter: Char): Int? {
        _state.value.letters?.let { return it.indexOf(letter) }
        return when (val answer = repository.indexOfLetter(_state.value.libraryId, letter)) {
            is Outcome.Success -> answer.value
            // No board has a message for it: the grid stays where it is.
            is Outcome.Failure -> {
                signInAgainIfEnded(answer.error, accounts, replace)
                null
            }
        }
    }

    private fun load() {
        session.cancel()
        session = Job(viewModelScope.coroutineContext.job)
        loadedPages.clear()
        loadingPages.clear()
        failedPages.clear()
        val id = _state.value.libraryId
        _state.update { it.copy(posters = null, letters = null, lettersFailed = false, unreachable = false, nextPageFailed = false) }
        viewModelScope.launch(session) {
            when (val answer = repository.letterStarts(id)) {
                is Outcome.Success -> _state.update { it.copy(letters = Letters(answer.value)) }
                // The grid works without the rail: never the full-screen error for it.
                is Outcome.Failure -> if (!signInAgainIfEnded(answer.error, accounts, replace)) _state.update { it.copy(lettersFailed = true) }
            }
        }
        viewModelScope.launch(session) {
            when (val page = repository.items(id, 0, PAGE)) {
                is Outcome.Success -> {
                    loadedPages += 0
                    val posters = arrayOfNulls<Poster>(page.value.totalCount)
                    page.value.items.forEachIndexed { i, item -> if (i < posters.size) posters[i] = item.toPoster() }
                    _state.update { it.copy(posters = posters.asList()) }
                }
                is Outcome.Failure -> failed(page.error, showError = true)
            }
        }
    }

    private fun loadPage(page: Int) {
        loadingPages += page
        failedPages -= page
        val id = _state.value.libraryId
        viewModelScope.launch(session) {
            val result = repository.items(id, page * PAGE, PAGE)
            loadingPages -= page
            when (result) {
                is Outcome.Success -> {
                    loadedPages += page
                    // The grid keeps the count of the first page: titles added on the server since then
                    // are left out, and the places of removed ones stay empty, until the library opens again.
                    _state.update { state ->
                        val posters = state.posters?.toMutableList() ?: return@update state
                        result.value.items.forEachIndexed { i, item ->
                            val index = result.value.startIndex + i
                            if (index < posters.size) posters[index] = item.toPoster()
                        }
                        state.copy(posters = posters)
                    }
                }
                is Outcome.Failure -> {
                    failedPages += page
                    failed(result.error, showError = false)
                }
            }
        }
    }

    /** [showError]: the full-screen error; else the toast. A sign in the server ended opens the password form. */
    private fun failed(error: DataError, showError: Boolean) {
        if (signInAgainIfEnded(error, accounts, replace)) return
        _state.update { if (showError) it.copy(unreachable = true) else it.copy(nextPageFailed = true) }
    }

    private fun Item.toPoster(): Poster {
        val show = kind == ItemKind.Series
        return Poster(
            id = id,
            title = name,
            image = primaryImage?.let { images.url(it, 188, 282) },
            kind = if (show) ImageKind.Show else ImageKind.Film,
            watched = watch.played,
            remaining = if (show) watch.unplayedCount?.takeIf { it > 0 } else null,
            open = if (show) Screen.Show(id) else Screen.Film(id),
        )
    }
}

/** Titles per page: 12 rows of the grid. */
const val PAGE = 96

/** Titles loaded ahead of what the grid shows, so that holding a key does not reach unloaded rows. */
private const val PREFETCH = PAGE / 2
