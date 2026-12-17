package dev.naison.crossfin.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.LibraryRepository
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.design.ImageKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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

/**
 * Where each letter of [LETTERS] starts in the library, in the server's order. A letter whose start
 * equals the next letter's start (or, for Z, [total]) has no title.
 */
data class Letters(val starts: List<Int>, val total: Int) {
    fun indexOf(letter: Char): Int = starts[LETTERS.indexOf(letter)]

    fun isEmpty(letter: Char): Boolean {
        val i = LETTERS.indexOf(letter)
        return starts[i] == (starts.getOrNull(i + 1) ?: total)
    }

    /** The letter of the title at [index]: the last letter that starts at or before it. */
    fun letterAt(index: Int): Char = LETTERS[starts.indexOfLast { it <= index }.coerceAtLeast(0)]
}

/** [posters] has one entry per title of the library; null while its page is not loaded. */
data class LibraryGrid(val posters: List<Poster?>, val letters: Letters)

/**
 * [grid] null: loading (board ShLoad1). [libraries]: the tabs; [libraryId] the open one.
 * [unreachable]: board ShErr1. [nextPageFailed]: the toast of board LiNextErr, until shown.
 */
data class LibraryUiState(
    val libraryId: String,
    val libraries: List<Library> = emptyList(),
    val grid: LibraryGrid? = null,
    val unreachable: Boolean = false,
    val nextPageFailed: Boolean = false,
)

/** What the user can do on a library. Default bodies do nothing, for screenshots. */
interface LibraryActions {
    fun openLibrary(library: Library) {}
    fun openSearch() {}
    fun openSettings() {}
    fun open(poster: Poster) {}

    /** The grid shows the titles from [first] to [last]: their pages, and the ones around, are loaded. */
    fun show(first: Int, last: Int) {}
    fun retry() {}
    fun back() {}
    fun toastShown() {}
}

/**
 * A library: the first page, the letter starts and the tabs load together; the other pages load
 * as the grid shows them, so that a jump to a letter loads only the page around it. A page that
 * fails shows the toast and is asked again the next time the grid needs it.
 */
class LibraryViewModel(
    private val repository: LibraryRepository,
    private val home: HomeRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    libraryId: String,
    private val navigate: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
    private val leave: () -> Unit,
) : ViewModel(), LibraryActions {
    private val _state = MutableStateFlow(LibraryUiState(libraryId))
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    /** Parent of the loads of the open library: cancelled when another library opens. */
    private var session = Job()
    private val loadedPages = mutableSetOf<Int>()
    private val loadingPages = mutableSetOf<Int>()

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
        val total = _state.value.grid?.posters?.size ?: return
        if (total == 0) return
        val from = (first - PREFETCH).coerceAtLeast(0) / PAGE
        val to = (last + PREFETCH).coerceIn(0, total - 1) / PAGE
        for (page in from..to) {
            if (page !in loadedPages && page !in loadingPages) loadPage(page)
        }
    }

    private fun load() {
        session.cancel()
        session = Job(viewModelScope.coroutineContext.job)
        loadedPages.clear()
        loadingPages.clear()
        val id = _state.value.libraryId
        _state.update { it.copy(grid = null, unreachable = false, nextPageFailed = false) }
        viewModelScope.launch(session) {
            val libraries = async { _state.value.libraries.takeIf { it.isNotEmpty() }?.let { Outcome.Success(it) } ?: home.libraries() }
            val first = async { repository.items(id, 0, PAGE) }
            val starts = ('A'..'Z').map { async { repository.indexOfLetter(id, it) } }
            val l = libraries.await()
            val page = first.await()
            val s = starts.awaitAll()
            listOf(l, page, *s.toTypedArray()).filterIsInstance<Outcome.Failure>().firstOrNull()?.let {
                return@launch failed(it.error, showError = true)
            }
            page as Outcome.Success
            val total = page.value.totalCount
            val posters = arrayOfNulls<Poster>(total)
            page.value.items.forEachIndexed { i, item -> if (i < total) posters[i] = item.toPoster() }
            loadedPages += 0
            val letters = Letters(listOf(0) + s.map { (it as Outcome.Success).value.coerceIn(0, total) }, total)
            _state.update {
                it.copy(libraries = (l as Outcome.Success).value, grid = LibraryGrid(posters.asList(), letters))
            }
        }
    }

    private fun loadPage(page: Int) {
        loadingPages += page
        val id = _state.value.libraryId
        viewModelScope.launch(session) {
            val result = repository.items(id, page * PAGE, PAGE)
            loadingPages -= page
            when (result) {
                is Outcome.Success -> {
                    loadedPages += page
                    _state.update { state ->
                        val grid = state.grid ?: return@update state
                        val posters = grid.posters.toMutableList()
                        result.value.items.forEachIndexed { i, item ->
                            val index = result.value.startIndex + i
                            if (index < posters.size) posters[index] = item.toPoster()
                        }
                        state.copy(grid = grid.copy(posters = posters))
                    }
                }
                is Outcome.Failure -> failed(result.error, showError = false)
            }
        }
    }

    /** [showError]: the full-screen error; else the toast. A sign in the server ended opens the password form. */
    private fun failed(error: DataError, showError: Boolean) {
        val account = accounts.currentAccount.value
        when {
            error == DataError.Unauthorized && account != null -> replace(
                listOf(Screen.Servers, Screen.Users(account.server), Screen.Password(account.server, account.user.name, expired = true)),
            )
            showError -> _state.update { it.copy(unreachable = true) }
            else -> _state.update { it.copy(nextPageFailed = true) }
        }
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
