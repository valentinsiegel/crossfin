package dev.naison.crossfin.ui.show

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.Credit
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Season
import dev.naison.crossfin.core.Show
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.design.LOGO_REQUEST_HEIGHT
import dev.naison.crossfin.ui.design.LOGO_REQUEST_WIDTH
import dev.naison.crossfin.ui.signInAgainIfEnded
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration

/** "2011–2018 · 7 seasons · Comedy · TV-14": the parts the server gave. */
data class ShowFacts(
    val name: String,
    val logo: String?,
    val backdrop: String?,
    val startYear: Int?,
    val endYear: Int?,
    val seasonCount: Int,
    val genre: String?,
    val rating: String?,
)

data class SeasonPill(val id: String, val name: String)

data class PersonEntry(val personId: String, val name: String, val role: String?, val image: String?)

data class EpisodeEntry(
    val id: String,
    val name: String,
    val season: Int?,
    val number: Int?,
    val runtime: Duration?,
    val overview: String?,
    val image: String?,
    val played: Boolean,
    val position: Duration,
    val guests: List<PersonEntry>,
) {
    val inProgress: Boolean get() = !played && position > Duration.ZERO

    /** Share played, for the bar of an episode in progress; null without a runtime. */
    val progress: Float?
        get() = runtime?.takeIf { inProgress && it > Duration.ZERO }?.let { (position / it).toFloat() }
}

enum class ShowToast { CantMarkWatched, CantMarkUnwatched }

/**
 * [show] null: loading (board SdLoad). [season]: index in [seasons] of the open season, whose
 * [episodes] are null while they load. [current]: the episode in the header, the focused one or the
 * last focused one (HandNew4). [rowFocus]: the card Down from the pills goes to. [rowStart]: the
 * card the row starts at when a season is shown. [holding]: the episode whose window is open.
 */
data class ShowUiState(
    val show: ShowFacts? = null,
    val seasons: List<SeasonPill> = emptyList(),
    val season: Int = 0,
    val episodes: List<EpisodeEntry>? = null,
    val current: EpisodeEntry? = null,
    val rowFocus: String? = null,
    val rowStart: Int = 0,
    val cast: List<PersonEntry> = emptyList(),
    val holding: EpisodeEntry? = null,
    val unreachable: Boolean = false,
    val toast: ShowToast? = null,
)

/** What the user can do on a show detail. Default bodies do nothing, for screenshots. */
interface ShowActions {
    fun focusEpisode(episode: EpisodeEntry) {}
    fun openSeason(index: Int) {}
    fun play(episode: EpisodeEntry) {}
    fun hold(episode: EpisodeEntry) {}
    fun closeWindow() {}
    fun apply(episode: EpisodeEntry, action: EpisodeAction) {}
    fun openPerson(person: PersonEntry) {}
    fun retry() {}
    fun back() {}
    fun toastShown() {}
}

/**
 * Show detail. One call for the show, then one for the season of the episode to open on (both at
 * once when the screen was given that episode). A season already loaded is not asked again; coming
 * back to the screen ([onShown]) asks again for the show and the open season, without the loading
 * state, for what playback changed.
 */
class ShowViewModel(
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val showId: String,
    private val openOn: Episode?,
    private val navigate: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
    private val leave: () -> Unit,
) : ViewModel(), ShowActions {
    private val _state = MutableStateFlow(ShowUiState())
    val state: StateFlow<ShowUiState> = _state.asStateFlow()

    private val loaded = mutableMapOf<String, List<EpisodeEntry>>()
    private var seasonIds = emptyList<String>()
    private var loading: Job? = null
    private var hidden = false

    init {
        load()
    }

    private fun load() {
        loading?.cancel()
        loaded.clear()
        _state.value = ShowUiState()
        loading = viewModelScope.launch {
            val early = openOn?.seasonId?.let { async { details.episodes(showId, it) } }
            val show = when (val result = details.show(showId)) {
                is Outcome.Success -> result.value
                is Outcome.Failure -> return@launch failed(result.error)
            }
            val start = openOn ?: show.startEpisode
            val index = seasonIndex(show.seasons, start)
            seasonIds = show.seasons.map { it.id }
            _state.update {
                it.copy(
                    show = show.toFacts(),
                    seasons = show.seasons.map { s -> SeasonPill(s.id, s.name) },
                    season = index ?: 0,
                    current = start?.toEntry(),
                    rowFocus = start?.id,
                    cast = show.cast.map { c -> c.toEntry() },
                )
            }
            val seasonId = index?.let { seasonIds[it] } ?: return@launch _state.update { it.copy(episodes = emptyList()) }
            val episodes = if (early != null && seasonId == openOn?.seasonId) early.await() else details.episodes(showId, seasonId)
            when (episodes) {
                is Outcome.Success -> {
                    val list = episodes.value.map { it.toEntry() }
                    loaded[seasonId] = list
                    _state.update { s ->
                        val focus = list.indexOfFirst { it.id == start?.id }
                        s.copy(
                            episodes = list,
                            current = list.getOrNull(focus) ?: s.current,
                            // The row starts one card before the episode to open on (boards Detail, SdOneSeason).
                            rowStart = (focus - 1).coerceAtLeast(0),
                        )
                    }
                }
                is Outcome.Failure -> failed(episodes.error)
            }
        }
    }

    /** The screen is shown: the first time, or coming back from the player or another screen. */
    fun onShown() {
        if (!hidden) return
        hidden = false
        val shown = _state.value
        if (shown.show == null || shown.episodes == null || loading?.isActive == true) return
        loading = viewModelScope.launch {
            val seasonId = seasonIds.getOrNull(shown.season) ?: return@launch
            val show = async { details.show(showId) }
            val episodes = details.episodes(showId, seasonId)
            val s = show.await()
            if (s is Outcome.Failure) return@launch failed(s.error, showError = false)
            if (episodes is Outcome.Failure) return@launch failed(episodes.error, showError = false)
            val list = (episodes as Outcome.Success).value.map { it.toEntry() }
            loaded.clear()
            loaded[seasonId] = list
            _state.update { st ->
                st.copy(
                    show = (s as Outcome.Success).value.toFacts(),
                    cast = s.value.cast.map { it.toEntry() },
                    episodes = list,
                    current = list.firstOrNull { it.id == st.current?.id } ?: st.current,
                )
            }
        }
    }

    fun onHidden() {
        hidden = true
    }

    override fun focusEpisode(episode: EpisodeEntry) = _state.update { it.copy(current = episode, rowFocus = episode.id) }

    /** OK on a pill: the season opens, its row starting at its first unwatched episode (board SdPillOpen). */
    override fun openSeason(index: Int) {
        val seasonId = seasonIds.getOrNull(index) ?: return
        if (index == _state.value.season) return
        val cached = loaded[seasonId]
        _state.update { it.copy(season = index, episodes = cached) }
        if (cached != null) return showSeason(cached)
        loading?.cancel()
        loading = viewModelScope.launch {
            when (val result = details.episodes(showId, seasonId)) {
                is Outcome.Success -> {
                    val list = result.value.map { it.toEntry() }
                    loaded[seasonId] = list
                    if (_state.value.season == index) {
                        _state.update { it.copy(episodes = list) }
                        showSeason(list)
                    }
                }
                is Outcome.Failure -> failed(result.error)
            }
        }
    }

    private fun showSeason(episodes: List<EpisodeEntry>) {
        val first = episodes.indexOfFirst { !it.played }.coerceAtLeast(0)
        _state.update { it.copy(rowFocus = episodes.getOrNull(first)?.id, rowStart = first) }
    }

    /** An episode in progress resumes where it stopped (HandNew4). */
    override fun play(episode: EpisodeEntry) =
        navigate(Screen.Player(episode.id, if (episode.inProgress) episode.position else Duration.ZERO))

    override fun hold(episode: EpisodeEntry) = _state.update { it.copy(holding = episode) }

    override fun closeWindow() = _state.update { it.copy(holding = null) }

    override fun apply(episode: EpisodeEntry, action: EpisodeAction) {
        closeWindow()
        when (action) {
            EpisodeAction.Resume, EpisodeAction.Play -> play(episode)
            EpisodeAction.StartOver -> navigate(Screen.Player(episode.id, Duration.ZERO))
            EpisodeAction.MarkWatched -> setWatched(episode, true)
            EpisodeAction.MarkUnwatched -> setWatched(episode, false)
        }
    }

    /** The card changes at once and goes back with a toast if the server refuses (HandBehave). */
    private fun setWatched(episode: EpisodeEntry, watched: Boolean) {
        val before = episode
        replaceEpisode(episode.copy(played = watched, position = Duration.ZERO))
        viewModelScope.launch {
            val result = details.setWatched(episode.id, watched)
            if (result is Outcome.Failure && !signInAgainIfEnded(result.error, accounts, replace)) {
                replaceEpisode(before)
                _state.update { it.copy(toast = if (watched) ShowToast.CantMarkWatched else ShowToast.CantMarkUnwatched) }
            }
        }
    }

    private fun replaceEpisode(episode: EpisodeEntry) {
        loaded.entries.forEach { entry -> entry.setValue(entry.value.map { if (it.id == episode.id) episode else it }) }
        _state.update { s ->
            s.copy(
                episodes = s.episodes?.map { if (it.id == episode.id) episode else it },
                current = if (s.current?.id == episode.id) episode else s.current,
            )
        }
    }

    override fun openPerson(person: PersonEntry) = navigate(Screen.Person(person.personId))

    override fun retry() = load()

    override fun back() = leave()

    override fun toastShown() = _state.update { it.copy(toast = null) }

    /** [showError]: the full-screen error; else the screen keeps what it shows. */
    private fun failed(error: DataError, showError: Boolean = true) {
        if (!signInAgainIfEnded(error, accounts, replace) && showError) _state.update { it.copy(unreachable = true) }
    }

    private fun seasonIndex(seasons: List<Season>, episode: Episode?): Int? {
        if (seasons.isEmpty()) return null
        if (episode == null) return 0
        return seasons.indexOfFirst { it.id == episode.seasonId }.takeIf { it >= 0 }
            ?: seasons.indexOfFirst { it.number != null && it.number == episode.seasonNumber }.takeIf { it >= 0 }
            ?: 0
    }

    private fun Show.toFacts() = ShowFacts(
        name = name,
        logo = logo?.let { images.url(it, LOGO_REQUEST_WIDTH, LOGO_REQUEST_HEIGHT) },
        backdrop = backdropImage?.let { images.url(it, 1280, 720) },
        startYear = startYear,
        endYear = endYear,
        seasonCount = seasons.size,
        genre = genres.firstOrNull(),
        rating = officialRating,
    )

    private fun Episode.toEntry() = EpisodeEntry(
        id = id,
        name = name,
        season = seasonNumber,
        number = number,
        runtime = runtime,
        overview = overview,
        image = image?.let { images.url(it, 320, 180) },
        played = watch.played,
        position = watch.position,
        guests = guestStars.map { it.toEntry() },
    )

    private fun Credit.toEntry() = PersonEntry(personId, name, character, image?.let { images.url(it, 168, 252) })
}
