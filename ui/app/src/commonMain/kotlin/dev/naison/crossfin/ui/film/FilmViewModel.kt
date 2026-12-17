package dev.naison.crossfin.ui.film

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Film
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.MediaFacts
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.design.LOGO_REQUEST_HEIGHT
import dev.naison.crossfin.ui.design.LOGO_REQUEST_WIDTH
import dev.naison.crossfin.ui.show.PersonEntry
import dev.naison.crossfin.ui.signInAgainIfEnded
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** What the film detail shows. [badges]: see [qualityBadges]. */
data class FilmDetail(
    val id: String,
    val name: String,
    val logo: String?,
    val backdrop: String?,
    val year: Int?,
    val rating: String?,
    val runtime: Duration?,
    val played: Boolean,
    val position: Duration,
    val overview: String?,
    val badges: List<String>,
    val directors: List<String>,
    val cast: List<PersonEntry>,
) {
    val inProgress: Boolean get() = !played && position > Duration.ZERO
}

/** [film] null: loading (board FiLoad). [unreachable]: board ShErr1. */
data class FilmUiState(
    val film: FilmDetail? = null,
    val unreachable: Boolean = false,
    /** The server refused a change of the watched mark, until the toast shows: true for "Mark as watched". */
    val failedMark: Boolean? = null,
)

/** What the user can do on a film detail. Default bodies do nothing, for screenshots. */
interface FilmActions {
    fun resume() {}
    fun startOver() {}
    fun play() {}
    fun toggleWatched() {}
    fun openPerson(person: PersonEntry) {}
    fun retry() {}
    fun back() {}
    fun toastShown() {}
}

/**
 * Film detail: one call. "Mark as watched" changes the buttons at once and goes back with a toast
 * if the server refuses (HandBehave). Coming back to the screen ([onShown]) asks again, without the
 * loading state, for what playback changed.
 */
class FilmViewModel(
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val filmId: String,
    private val navigate: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
    private val leave: () -> Unit,
) : ViewModel(), FilmActions {
    private val _state = MutableStateFlow(FilmUiState())
    val state: StateFlow<FilmUiState> = _state.asStateFlow()

    private var loading: Job? = null
    private var hidden = false

    init {
        load()
    }

    private fun load() {
        loading?.cancel()
        _state.value = FilmUiState()
        loading = viewModelScope.launch {
            when (val result = details.film(filmId)) {
                is Outcome.Success -> _state.update { it.copy(film = result.value.toDetail()) }
                is Outcome.Failure -> if (!signInAgainIfEnded(result.error, accounts, replace)) _state.update { it.copy(unreachable = true) }
            }
        }
    }

    fun onShown() {
        if (!hidden) return
        hidden = false
        if (_state.value.film == null || loading?.isActive == true) return
        loading = viewModelScope.launch {
            when (val result = details.film(filmId)) {
                is Outcome.Success -> _state.update { it.copy(film = result.value.toDetail()) }
                is Outcome.Failure -> signInAgainIfEnded(result.error, accounts, replace)
            }
        }
    }

    fun onHidden() {
        hidden = true
    }

    override fun resume() = _state.value.film?.let { navigate(Screen.Player(it.id, it.position)) } ?: Unit

    override fun startOver() = play()

    override fun play() = _state.value.film?.let { navigate(Screen.Player(it.id, Duration.ZERO)) } ?: Unit

    override fun toggleWatched() {
        val before = _state.value.film ?: return
        val watched = !before.played
        _state.update { it.copy(film = before.copy(played = watched, position = Duration.ZERO)) }
        viewModelScope.launch {
            val result = details.setWatched(before.id, watched)
            if (result is Outcome.Failure && !signInAgainIfEnded(result.error, accounts, replace)) {
                _state.update { it.copy(film = before, failedMark = watched) }
            }
        }
    }

    override fun openPerson(person: PersonEntry) = navigate(Screen.Person(person.personId))

    override fun retry() = load()

    override fun back() = leave()

    override fun toastShown() = _state.update { it.copy(failedMark = null) }

    private fun Film.toDetail() = FilmDetail(
        id = id,
        name = name,
        logo = logo?.let { images.url(it, LOGO_REQUEST_WIDTH, LOGO_REQUEST_HEIGHT) },
        backdrop = backdropImage?.let { images.url(it, 1280, 720) },
        year = year,
        rating = officialRating,
        runtime = runtime,
        played = watch.played,
        position = watch.position,
        overview = overview,
        badges = qualityBadges(media),
        directors = directors.map { it.name },
        cast = cast.map { PersonEntry(it.personId, it.name, it.character, it.image?.let { image -> images.url(image, 168, 252) }) },
    )
}

/**
 * The badges after the film's facts (board Film): resolution ("4K", "1080p", "720p", "SD") from the
 * picture size, HDR format (none for a standard picture), and the sound: format and channel layout
 * of the default audio track ("DTS-HD MA 5.1"). Rule confirmed by the owner.
 */
fun qualityBadges(media: MediaFacts?): List<String> {
    if (media == null) return emptyList()
    val w = media.width ?: 0
    val h = media.height ?: 0
    val resolution = when {
        w == 0 && h == 0 -> null
        // Width first: a wide film in 4K is 3840 × 1600.
        w >= 3200 || h >= 2000 -> "4K"
        w >= 1800 || h >= 1000 -> "1080p"
        w >= 1200 || h >= 700 -> "720p"
        else -> "SD"
    }
    val hdr = when (media.hdr) {
        HdrFormat.Hdr10 -> "HDR10"
        HdrFormat.Hdr10Plus -> "HDR10+"
        HdrFormat.DolbyVision -> "Dolby Vision"
        HdrFormat.Hlg -> "HLG"
        null -> null
    }
    val format = media.audioProfile ?: media.audioCodec?.uppercase()
    val sound = listOfNotNull(format, media.audioChannelLayout).joinToString(" ").ifEmpty { null }
    return listOfNotNull(resolution, hdr, sound)
}
