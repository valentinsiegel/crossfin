package dev.naison.crossfin.ui.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.CreditType
import dev.naison.crossfin.core.Date
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Person
import dev.naison.crossfin.core.PersonCredit
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.ImageSize
import dev.naison.crossfin.ui.design.url
import dev.naison.crossfin.ui.signInAgainIfEnded
import dev.naison.crossfin.ui.toCard
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * A card of the cast detail and what the person did in it: [character], or else [roles], make a
 * poster's second line.
 */
data class CreditCard(val card: ItemCard, val character: String?, val roles: List<CreditType>)

enum class CreditRow {
    Films,
    Shows,
    Episodes,
}

data class PersonDetail(
    val name: String,
    val born: Date?,
    val birthPlace: String?,
    val overview: String?,
    val image: String?,
    /** The rows that have cards, in the boards' order: films, TV shows, episodes. */
    val rows: List<Pair<CreditRow, List<CreditCard>>>,
)

/**
 * [person] null: loading (board CaLoad), with the name and photo the opener knows, [name] and
 * [image], at their places (board CaLoadKnown). [unreachable]: board ShErr1.
 */
data class PersonUiState(
    val person: PersonDetail? = null,
    val name: String? = null,
    val image: String? = null,
    val unreachable: Boolean = false,
)

/** What the user can do on a cast detail. Default bodies do nothing, for screenshots. */
interface PersonActions {
    fun open(card: ItemCard) {}

    fun retry() {}

    fun back() {}
}

/**
 * Cast detail: one call. The cards of each row keep the order the server gives. OK on an episode
 * opens its show on that episode (HandNew14). A change on the server asks again without the loading
 * state ([refresh]); if that fails, the screen stays as it is.
 */
@AssistedInject
class PersonViewModel(
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val watchChanges: WatchChanges,
    @Assisted private val personId: String,
    @Assisted private val name: String?,
    @Assisted private val image: String?,
    @Assisted private val navigate: (Screen) -> Unit,
    @Assisted private val replace: (List<Screen>) -> Unit,
    @Assisted private val leave: () -> Unit,
) : ViewModel(), PersonActions {
    @AssistedFactory
    fun interface Factory {
        fun create(
            personId: String,
            name: String?,
            image: String?,
            navigate: (Screen) -> Unit,
            replace: (List<Screen>) -> Unit,
            leave: () -> Unit,
        ): PersonViewModel
    }

    private val _state = MutableStateFlow(PersonUiState())
    val state: StateFlow<PersonUiState> = _state.asStateFlow()

    private var loading: Job? = null

    init {
        load()
    }

    private fun load() {
        _state.value = PersonUiState(name = name, image = image)
        loading = viewModelScope.launch {
            when (val result = details.person(personId)) {
                is Outcome.Success -> _state.update { it.copy(person = result.value.toDetail()) }
                is Outcome.Failure ->
                    if (!signInAgainIfEnded(result.error, accounts, replace))
                        _state.update { it.copy(unreachable = true) }
            }
        }
    }

    /** The server's content changed. */
    fun refresh() {
        val before = loading
        loading = viewModelScope.launch {
            before?.join()
            if (_state.value.person == null) return@launch
            when (val result = details.person(personId)) {
                is Outcome.Success -> _state.update { it.copy(person = result.value.toDetail()) }
                is Outcome.Failure -> signInAgainIfEnded(result.error, accounts, replace)
            }
        }
    }

    override fun open(card: ItemCard) {
        card.open?.let(navigate)
    }

    override fun retry() = load()

    override fun back() = leave()

    private fun Person.toDetail() =
        PersonDetail(
            name = name,
            born = birthDate,
            birthPlace = birthPlace,
            overview = overview,
            image = images.url(image, ImageSize.Person),
            rows =
                listOf(
                        CreditRow.Films to films.map { it.toCard() },
                        CreditRow.Shows to shows.map { it.toCard() },
                        CreditRow.Episodes to episodes.map { it.toCard() },
                    )
                    .filter { it.second.isNotEmpty() },
        )

    private fun PersonCredit.toCard() =
        CreditCard(item.toCard(images, watchChanges.count), character, types)
}
