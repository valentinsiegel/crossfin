package dev.naison.crossfin.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.SearchKind
import dev.naison.crossfin.core.SearchRepository
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.signInAgainIfEnded
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A result card. [season] and [episode]: "S1 E3 · <name>" on an episode, under which [showName] is
 * written. [open]: the screen OK opens; null when OK does nothing.
 */
data class ResultCard(
    val id: String,
    val name: String,
    val image: String?,
    val season: Int? = null,
    val episode: Int? = null,
    val showName: String? = null,
    val watched: Boolean = false,
    val remaining: Int? = null,
    val open: Screen? = null,
)

/** A row of results: [count] is the total the server gives, [cards] the first ones. */
data class ResultRow(val kind: SearchKind, val count: Int, val cards: List<ResultCard>)

/**
 * [query]: the text typed; blank, the hint shows (board SearchEmptyHint). [rows]: null while
 * searching (board SeLoad), empty when nothing was found (board SearchNoneMsg). [unreachable]: board ShErr1.
 */
data class SearchUiState(
    val query: String = "",
    val rows: List<ResultRow>? = emptyList(),
    val unreachable: Boolean = false,
)

/** What the user can do on Search. Default bodies do nothing, for screenshots. */
interface SearchActions {
    fun type(text: String) {}
    fun delete() {}
    fun open(card: ResultCard) {}
    fun retry() {}
}

/**
 * Search. Each change of the text starts a new search and cancels the one running: one call per
 * kind, in parallel. Spaces at the ends are not searched, as in the official Android TV app. A kind
 * that fails is left out; when nothing can be shown because the server cannot be reached, the
 * full-screen error.
 */
class SearchViewModel(
    private val search: SearchRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val navigate: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
) : ViewModel(), SearchActions {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()

    private var searching: Job? = null

    override fun type(text: String) = setQuery(_state.value.query + text)

    override fun delete() = setQuery(_state.value.query.dropLast(1))

    override fun retry() = start(_state.value.query.trim())

    override fun open(card: ResultCard) {
        card.open?.let(navigate)
    }

    private fun setQuery(query: String) {
        val searched = _state.value.query.trim()
        _state.update { it.copy(query = query) }
        if (query.trim() != searched) start(query.trim())
    }

    private fun start(text: String) {
        searching?.cancel()
        if (text.isEmpty()) {
            _state.update { it.copy(rows = emptyList(), unreachable = false) }
            return
        }
        _state.update { it.copy(rows = null, unreachable = false) }
        searching = viewModelScope.launch {
            val answers = SearchKind.entries.map { kind -> async { kind to search.search(text, kind, RESULTS_PER_KIND) } }.awaitAll()
            val failures = answers.mapNotNull { (it.second as? Outcome.Failure)?.error }
            val rows = answers.mapNotNull { (kind, answer) ->
                val page = (answer as? Outcome.Success)?.value ?: return@mapNotNull null
                if (page.items.isEmpty()) null else ResultRow(kind, page.totalCount, page.items.map { it.toCard(kind) })
            }
            when {
                DataError.Unauthorized in failures && signInAgainIfEnded(DataError.Unauthorized, accounts, replace) -> Unit
                // Only a server that cannot be reached gets the full-screen error; other failures show no result.
                rows.isEmpty() && DataError.Unreachable in failures -> _state.update { it.copy(unreachable = true) }
                else -> _state.update { it.copy(rows = rows) }
            }
        }
    }

    private fun Item.toCard(kind: SearchKind) = when (kind) {
        SearchKind.Movies -> ResultCard(id, name, url(primaryImage, 208, 312), watched = watch.played, open = Screen.Film(id))
        SearchKind.Shows -> ResultCard(
            id,
            name,
            url(primaryImage, 208, 312),
            watched = watch.played,
            remaining = watch.unplayedCount?.takeIf { it > 0 },
            open = Screen.Show(id),
        )
        // No rule says what OK on an episode does.
        SearchKind.Episodes -> ResultCard(
            id,
            name,
            url(primaryImage ?: thumbImage, 320, 180),
            season = seasonNumber,
            episode = episodeNumber,
            showName = seriesName,
            watched = watch.played,
        )
        // Cast detail can be opened from Search (board NavBack).
        SearchKind.People -> ResultCard(id, name, url(primaryImage, 168, 252), open = Screen.Person(id))
    }

    private fun url(image: Image?, width: Int, height: Int) = image?.let { images.url(it, width, height) }
}

/**
 * Results asked per kind. No board or rule gives a number: 25 is what the official Android TV app
 * asks (jellyfin-androidtv, ui/search/SearchRepository.kt, QUERY_LIMIT).
 */
private const val RESULTS_PER_KIND = 25
