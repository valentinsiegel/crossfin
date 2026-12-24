package dev.naison.crossfin.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.LetterStart
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.signInAgainIfEnded
import dev.naison.crossfin.ui.toCard
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/** The letter rail: `#` then A to Z. */
val LETTERS = listOf('#') + ('A'..'Z')

/**
 * Where each letter of [LETTERS] starts in the library, in the server's order (one entry per
 * letter).
 */
data class Letters(val starts: List<LetterStart>) {
    fun indexOf(letter: Char): Int = starts.first { it.letter == letter }.index

    fun isEmpty(letter: Char): Boolean = starts.none { it.letter == letter && it.hasTitles }

    /**
     * The letter of the title at [index]: the last letter with titles that starts at or before it.
     */
    fun letterAt(index: Int): Char =
        starts.lastOrNull { it.hasTitles && it.index <= index }?.letter ?: '#'
}

/**
 * [posters] null: loading (board ShLoad1); else one entry per title of the library, null while its
 * page is not loaded. [letters] null while the rail loads, or for good when it failed
 * ([lettersFailed]): every letter is then usable and asks its start when pressed. [libraries]: the
 * tabs; [libraryId] the open one. [unreachable]: board ShErr1. [nextPageFailed]: the toast of board
 * LiNextErr, until shown.
 */
data class LibraryUiState(
    val libraryId: String,
    val libraries: List<Library>,
    val posters: List<ItemCard?>? = null,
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

    fun open(poster: ItemCard) {}

    /**
     * The grid shows the titles from [first] to [last]: their pages, and the ones around, are
     * loaded. A failed page is not asked again.
     */
    fun show(first: Int, last: Int) {}

    /**
     * The focus tries to reach the title at [index]: its page is asked if it is not there, also
     * after a failure.
     */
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
 * once and is asked again only when the focus tries to reach it anew. When the server's content
 * changed ([refresh]), the titles stay until their page, asked again as the grid shows it, answers.
 */
@AssistedInject
class LibraryViewModel(
    private val repository: LibraryRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    @Assisted libraryId: String,
    @Assisted libraries: List<Library>,
    @Assisted private val navigate: (Screen) -> Unit,
    @Assisted private val replace: (List<Screen>) -> Unit,
    @Assisted private val leave: () -> Unit,
) : ViewModel(), LibraryActions {
    @AssistedFactory
    fun interface Factory {
        fun create(
            libraryId: String,
            libraries: List<Library>,
            navigate: (Screen) -> Unit,
            replace: (List<Screen>) -> Unit,
            leave: () -> Unit,
        ): LibraryViewModel
    }

    private val _state = MutableStateFlow(LibraryUiState(libraryId, libraries))
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    /**
     * Scope of the loads of the open library, a child of the view model's: cancelled when another
     * library opens.
     */
    private var session = newSession()
    private val loadedPages = mutableSetOf<Int>()
    private val loadingPages = mutableSetOf<Int>()
    private val failedPages = mutableSetOf<Int>()

    /** The titles the grid showed last. */
    private var shown = 0 to 0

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

    override fun open(poster: ItemCard) {
        poster.open?.let(navigate)
    }

    override fun retry() = load()

    override fun back() = leave()

    override fun toastShown() = _state.update { it.copy(nextPageFailed = false) }

    override fun show(first: Int, last: Int) {
        shown = first to last
        val total = _state.value.posters?.size ?: return
        if (total == 0) return
        val from = (first - PREFETCH).coerceIn(0, total - 1) / PAGE
        val to = (last + PREFETCH).coerceIn(0, total - 1) / PAGE
        for (page in from..to) {
            if (page !in loadedPages && page !in loadingPages && page !in failedPages)
                loadPage(page)
        }
    }

    override fun need(index: Int) {
        val page = index / PAGE
        if (page !in loadedPages && page !in loadingPages) loadPage(page)
    }

    override suspend fun indexOfLetter(letter: Char): Int? {
        _state.value.letters?.let {
            return it.indexOf(letter)
        }
        return when (val answer = repository.indexOfLetter(_state.value.libraryId, letter)) {
            is Outcome.Success -> answer.value
            // No board has a message for it: the grid stays where it is.
            is Outcome.Failure -> {
                signInAgainIfEnded(answer.error, accounts, replace)
                null
            }
        }
    }

    /**
     * The server's content changed: the letters and the pages on screen are asked again, the others
     * once the grid nears them.
     */
    fun refresh() {
        val state = _state.value
        if (state.unreachable) return
        val posters = state.posters ?: return load()
        forgetPages()
        askLetters()
        if (posters.isEmpty()) loadPage(0) else show(shown.first, shown.second)
    }

    /** Drops the requests running and asks every page again when it is needed. */
    private fun forgetPages() {
        session.cancel()
        session = newSession()
        loadedPages.clear()
        loadingPages.clear()
        failedPages.clear()
    }

    private fun load() {
        forgetPages()
        shown = 0 to 0
        val id = _state.value.libraryId
        _state.update {
            it.copy(
                posters = null,
                letters = null,
                lettersFailed = false,
                unreachable = false,
                nextPageFailed = false,
            )
        }
        askLetters()
        session.launch {
            when (val page = repository.items(id, 0, PAGE)) {
                is Outcome.Success -> {
                    loadedPages += 0
                    val posters = arrayOfNulls<ItemCard>(page.value.totalCount)
                    page.value.items.forEachIndexed { i, item ->
                        if (i < posters.size) posters[i] = item.toCard(images)
                    }
                    _state.update { it.copy(posters = posters.asList()) }
                }
                is Outcome.Failure -> failed(page.error, showError = true)
            }
        }
    }

    private fun askLetters() {
        val id = _state.value.libraryId
        session.launch {
            when (val answer = repository.letterStarts(id)) {
                is Outcome.Success ->
                    _state.update {
                        it.copy(letters = Letters(answer.value), lettersFailed = false)
                    }
                // The grid works without the rail: never the full-screen error for it. Asked again,
                // it keeps its letters.
                is Outcome.Failure ->
                    if (!signInAgainIfEnded(answer.error, accounts, replace))
                        _state.update { it.copy(lettersFailed = it.letters == null) }
            }
        }
    }

    private fun loadPage(page: Int) {
        loadingPages += page
        failedPages -= page
        val id = _state.value.libraryId
        session.launch {
            val result = repository.items(id, page * PAGE, PAGE)
            loadingPages -= page
            when (result) {
                is Outcome.Success -> {
                    loadedPages += page
                    // The grid follows the count of the last answer.
                    _state.update { state ->
                        val before = state.posters ?: return@update state
                        val posters = MutableList(result.value.totalCount) { before.getOrNull(it) }
                        result.value.items.forEachIndexed { i, item ->
                            val index = result.value.startIndex + i
                            if (index < posters.size) posters[index] = item.toCard(images)
                        }
                        state.copy(posters = posters)
                    }
                }
                // Asked again after a change on the server, the titles shown stay.
                is Outcome.Failure ->
                    if (_state.value.posters?.getOrNull(page * PAGE) != null) {
                        loadedPages += page
                        signInAgainIfEnded(result.error, accounts, replace)
                    } else {
                        failedPages += page
                        failed(result.error, showError = false)
                    }
            }
        }
    }

    private fun newSession() =
        CoroutineScope(viewModelScope.coroutineContext + Job(viewModelScope.coroutineContext.job))

    /**
     * [showError]: the full-screen error; else the toast. A sign in the server ended opens the
     * password form.
     */
    private fun failed(error: DataError, showError: Boolean) {
        if (signInAgainIfEnded(error, accounts, replace)) return
        _state.update {
            if (showError) it.copy(unreachable = true) else it.copy(nextPageFailed = true)
        }
    }
}

/** Titles per page: 12 rows of the grid. */
const val PAGE = 96

/**
 * Titles loaded ahead of what the grid shows, so that holding a key does not reach unloaded rows.
 */
private const val PREFETCH = PAGE / 2
