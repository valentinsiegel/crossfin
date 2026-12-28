package dev.naison.crossfin.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.signInAgainIfEnded
import dev.naison.crossfin.ui.toCard
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A row of results: [count] is the total the server gives, [cards] the first ones. */
data class ResultRow(val kind: SearchKind, val count: Int, val cards: List<ItemCard>)

/**
 * [query]: the text typed; blank, the hint shows (board SearchEmptyHint). [rows]: null while
 * searching (board SeLoad), empty when nothing was found (board SearchNoneMsg). [failed]: every
 * kind failed, not for the network (board SeErr). [unreachable]: board ShErr1. [libraries]: for the
 * island of a phone.
 */
data class SearchUiState(
    val query: String = "",
    val rows: List<ResultRow>? = emptyList(),
    val failed: Boolean = false,
    val unreachable: Boolean = false,
    val libraries: List<Library> = emptyList(),
)

/** What the user can do on Search. Default bodies do nothing, for screenshots. */
interface SearchActions {
    fun type(text: String) {}

    fun delete() {}

    /** The whole text, as the system keyboard of a phone or a tablet leaves it. */
    fun write(text: String) {}

    fun open(card: ItemCard) {}

    /** From the island of a phone. */
    fun openLibrary(library: Library) {}

    fun retry() {}

    fun back() {}
}

/**
 * Search. Each change of the text starts a new search and cancels the one running: one call per
 * kind, in parallel. Spaces at the ends are not searched, as in the official Android TV app. A kind
 * that fails is left out; when nothing can be shown because the server cannot be reached, the
 * full-screen error; when every kind failed for another reason, a message, and the next key typed
 * searches again (HandNew14).
 */
@AssistedInject
class SearchViewModel(
    private val search: SearchRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val watchChanges: WatchChanges,
    @Assisted libraries: List<Library>,
    @Assisted private val navigate: (Screen) -> Unit,
    @Assisted private val replace: (List<Screen>) -> Unit,
    @Assisted private val leave: () -> Unit,
) : ViewModel(), SearchActions {
    @AssistedFactory
    fun interface Factory {
        fun create(
            libraries: List<Library>,
            navigate: (Screen) -> Unit,
            replace: (List<Screen>) -> Unit,
            leave: () -> Unit,
        ): SearchViewModel
    }

    private val _state = MutableStateFlow(SearchUiState(libraries = libraries))
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searching: Job? = null

    override fun type(text: String) = setQuery(_state.value.query + text)

    override fun delete() = setQuery(_state.value.query.dropLast(1))

    override fun write(text: String) = setQuery(text)

    override fun retry() = start(_state.value.query.trim())

    override fun back() = leave()

    override fun open(card: ItemCard) {
        card.open?.let(navigate)
    }

    override fun openLibrary(library: Library) =
        navigate(Screen.Library(library.id, _state.value.libraries))

    private fun setQuery(query: String) {
        val searched = _state.value.query.trim()
        val failed = _state.value.failed
        _state.update { it.copy(query = query) }
        if (failed || query.trim() != searched) start(query.trim())
    }

    /**
     * The server's content changed: the same search again, the results shown staying until its
     * answer.
     */
    fun refresh() {
        val text = _state.value.query.trim()
        if (text.isEmpty() || _state.value.unreachable || _state.value.failed) return
        start(text, again = _state.value.rows != null)
    }

    /** [again]: no loading state, and a failure leaves the screen as it is. */
    private fun start(text: String, again: Boolean = false) {
        searching?.cancel()
        if (text.isEmpty()) {
            _state.update { it.copy(rows = emptyList(), failed = false, unreachable = false) }
            return
        }
        if (!again) _state.update { it.copy(rows = null, failed = false, unreachable = false) }
        searching = viewModelScope.launch {
            val answers =
                SearchKind.entries
                    .map { kind -> async { kind to search.search(text, kind, RESULTS_PER_KIND) } }
                    .awaitAll()
            val failures = mutableListOf<DataError>()
            val rows = answers.mapNotNull { (kind, answer) ->
                when (answer) {
                    is Outcome.Failure -> {
                        failures += answer.error
                        null
                    }
                    is Outcome.Success ->
                        answer.value
                            .takeIf { it.items.isNotEmpty() }
                            ?.let { page ->
                                ResultRow(
                                    kind,
                                    page.totalCount,
                                    page.items.map { it.toCard(images, watchChanges.count) },
                                )
                            }
                }
            }
            when {
                DataError.Unauthorized in failures &&
                    signInAgainIfEnded(DataError.Unauthorized, accounts, replace) -> Unit
                again && failures.isNotEmpty() -> Unit
                // Only a server that cannot be reached gets the full-screen error; other failures
                // show no result.
                rows.isEmpty() && DataError.Unreachable in failures ->
                    _state.update { it.copy(unreachable = true) }
                failures.size == answers.size ->
                    _state.update { it.copy(rows = emptyList(), failed = true) }
                else -> _state.update { it.copy(rows = rows) }
            }
        }
    }
}

/**
 * Results asked per kind. No board or rule gives a number: 25 is what the official Android TV app
 * asks (jellyfin-androidtv, ui/search/SearchRepository.kt, QUERY_LIMIT).
 */
private const val RESULTS_PER_KIND = 25
