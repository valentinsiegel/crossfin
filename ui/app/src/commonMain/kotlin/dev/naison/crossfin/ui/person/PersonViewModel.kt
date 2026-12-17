package dev.naison.crossfin.ui.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Person
import dev.naison.crossfin.core.PersonCredit
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.signInAgainIfEnded
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A card of the cast detail: a film or show poster, or an episode ([season], [episode], [showName]).
 * [character] or else [roles] make its second line. [open]: the screen OK opens, if any.
 */
data class CreditCard(
    val id: String,
    val title: String,
    val image: String?,
    val character: String?,
    val roles: List<CreditType>,
    val watched: Boolean,
    val remaining: Int? = null,
    val season: Int? = null,
    val episode: Int? = null,
    val showName: String? = null,
    val open: Screen? = null,
)

enum class CreditRow { Films, Shows, Episodes }

data class PersonDetail(
    val name: String,
    val born: Date?,
    val birthPlace: String?,
    val overview: String?,
    val image: String?,
    /** The rows that have cards, in the boards' order: films, TV shows, episodes. */
    val rows: List<Pair<CreditRow, List<CreditCard>>>,
)

/** [person] null: loading (board CaLoad). [unreachable]: board ShErr1. */
data class PersonUiState(val person: PersonDetail? = null, val unreachable: Boolean = false)

/** What the user can do on a cast detail. Default bodies do nothing, for screenshots. */
interface PersonActions {
    fun open(card: CreditCard) {}
    fun retry() {}
    fun back() {}
}

/**
 * Cast detail: one call. The cards of each row keep the order the server gives. OK on an episode
 * does nothing: no rule says where it goes (as in Search).
 */
class PersonViewModel(
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val personId: String,
    private val navigate: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
    private val leave: () -> Unit,
) : ViewModel(), PersonActions {
    private val _state = MutableStateFlow(PersonUiState())
    val state: StateFlow<PersonUiState> = _state.asStateFlow()

    init {
        load()
    }

    private fun load() {
        _state.value = PersonUiState()
        viewModelScope.launch {
            when (val result = details.person(personId)) {
                is Outcome.Success -> _state.update { it.copy(person = result.value.toDetail()) }
                is Outcome.Failure -> if (!signInAgainIfEnded(result.error, accounts, replace)) _state.update { it.copy(unreachable = true) }
            }
        }
    }

    override fun open(card: CreditCard) {
        card.open?.let(navigate)
    }

    override fun retry() = load()

    override fun back() = leave()

    private fun Person.toDetail() = PersonDetail(
        name = name,
        born = birthDate,
        birthPlace = birthPlace,
        overview = overview,
        image = image?.let { images.url(it, 232, 348) },
        rows = listOf(
            CreditRow.Films to films.map { it.toCard() },
            CreditRow.Shows to shows.map { it.toCard() },
            CreditRow.Episodes to episodes.map { it.toCard() },
        ).filter { it.second.isNotEmpty() },
    )

    private fun PersonCredit.toCard(): CreditCard {
        val episode = item.kind == ItemKind.Episode
        val show = item.kind == ItemKind.Series
        return CreditCard(
            id = item.id,
            title = item.name,
            image = (if (episode) item.primaryImage ?: item.thumbImage else item.primaryImage)?.let {
                if (episode) images.url(it, 320, 180) else images.url(it, 208, 312)
            },
            character = character,
            roles = types,
            watched = item.watch.played,
            remaining = if (show) item.watch.unplayedCount?.takeIf { it > 0 } else null,
            season = item.seasonNumber,
            episode = item.episodeNumber,
            showName = item.seriesName,
            open = when (item.kind) {
                ItemKind.Movie -> Screen.Film(item.id)
                ItemKind.Series -> Screen.Show(item.id)
                else -> null
            },
        )
    }
}
