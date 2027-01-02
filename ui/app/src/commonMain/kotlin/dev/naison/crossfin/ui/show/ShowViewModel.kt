package dev.naison.crossfin.ui.show

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Episode
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.Show
import dev.naison.crossfin.core.countWithoutSpecials
import dev.naison.crossfin.ui.PersonEntry
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.EpisodeAction
import dev.naison.crossfin.ui.design.ImageSize
import dev.naison.crossfin.ui.design.url
import dev.naison.crossfin.ui.detail.DetailCalls
import dev.naison.crossfin.ui.detail.WatchToast
import dev.naison.crossfin.ui.player.PlayerOpening
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.player.PlayerTitle
import dev.naison.crossfin.ui.toEntry
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlin.time.Duration
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "2011–2018 · 7 seasons · Comedy · TV-14": the parts the server gave; [seasonCount] 0 leaves the
 * count out. [overview]: the show's summary, shown when a season does not load (board
 * SdEpisodesErr).
 */
data class ShowFacts(
    val name: String,
    val logo: String?,
    val backdrop: String?,
    val startYear: Int?,
    val endYear: Int?,
    val seasonCount: Int,
    val genre: String?,
    val rating: String?,
    val overview: String? = null,
)

data class SeasonPill(val id: String, val name: String)

data class EpisodeEntry(
    val id: String,
    val name: String,
    val season: Int?,
    val number: Int?,
    val runtime: Duration?,
    val overview: String?,
    val image: String?,
    val watched: Boolean,
    val position: Duration,
    val guests: List<PersonEntry>,
) {
    /** A resume position, played or not: the server keeps it on an episode marked watched. */
    val inProgress: Boolean
        get() = position > Duration.ZERO

    /** Share played, for the bar of an episode in progress; null without a runtime. */
    val progress: Float?
        get() =
            runtime?.takeIf { inProgress && it > Duration.ZERO }?.let { (position / it).toFloat() }
}

/**
 * [show] null: loading (board SdLoad), with what the opener knows in [known] (board SdLoadKnown);
 * [titleKnown] false: the title keeps its placeholder (logo or name not known). [season]: index in
 * [seasons] of the open season, whose [episodes] are null while they load; [seasonFailed]: they did
 * not load (board SdEpisodesErr). [current]: the episode in the header, the focused one or the last
 * focused one (HandNew4). [rowFocus]: the card Down from the pills goes to. [rowStart]: the card
 * the row starts at when a season is shown. [holding]: the episode whose window is open. [next]:
 * the episode the button of the tablet's header plays (boards TbLShow, TbPShow): the one the screen
 * opens on, then the show's start episode each time the show is asked again after a playback.
 */
data class ShowUiState(
    val show: ShowFacts? = null,
    val known: ShowFacts? = null,
    val titleKnown: Boolean = false,
    val seasons: List<SeasonPill> = emptyList(),
    val season: Int = 0,
    val episodes: List<EpisodeEntry>? = null,
    val seasonFailed: Boolean = false,
    val current: EpisodeEntry? = null,
    val next: EpisodeEntry? = null,
    val rowFocus: String? = null,
    val rowStart: Int = 0,
    val cast: List<PersonEntry> = emptyList(),
    val holding: EpisodeEntry? = null,
    val unreachable: Boolean = false,
    val toast: WatchToast? = null,
)

/** What the user can do on a show detail. Default bodies do nothing, for screenshots. */
interface ShowActions {
    fun focusEpisode(episode: EpisodeEntry) {}

    fun openSeason(index: Int) {}

    /** Goes on from [episode], the last one of the open season, to the next season. */
    fun openNextSeason(episode: EpisodeEntry) {}

    /** Goes back from [episode], the first one of the open season, to the season before. */
    fun openPreviousSeason(episode: EpisodeEntry) {}

    fun retrySeason() {}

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
 * Show detail. One call for the show, then one for the season of the episode to open on: both at
 * once when the screen is given that episode's season ([openSeasonId]). While they run, what the
 * opener knows ([known]) shows. A season already loaded is not asked again. A season that fails
 * stays selected with a message and "Try again" in place of its episodes (HandNew14). Back from the
 * player ([onShown]), the positions it stopped at show at once, then the show and the open season
 * are asked again, for what playback changed; so they are when the server's content changed
 * ([refresh]). A watched mark made while episodes are asked is kept over their answer.
 */
@AssistedInject
class ShowViewModel(
    private val details: DetailsRepository,
    accounts: AccountRepository,
    private val images: ImageUrls,
    watchChanges: WatchChanges,
    private val playerStops: PlayerStops,
    @Assisted private val showId: String,
    @Assisted private val openEpisodeId: String?,
    @Assisted private val openSeasonId: String?,
    @Assisted private val openSeasonNumber: Int?,
    @Assisted known: Item?,
    @Assisted logoKnown: Boolean,
    @Assisted private val navigate: (Screen) -> Unit,
    @Assisted replace: (List<Screen>) -> Unit,
    @Assisted private val leave: () -> Unit,
) : ViewModel(), ShowActions {
    @AssistedFactory
    fun interface Factory {
        fun create(
            showId: String,
            openEpisodeId: String?,
            openSeasonId: String?,
            openSeasonNumber: Int?,
            known: Item?,
            logoKnown: Boolean,
            navigate: (Screen) -> Unit,
            replace: (List<Screen>) -> Unit,
            leave: () -> Unit,
        ): ShowViewModel
    }

    private val _state = MutableStateFlow(ShowUiState())
    val state: StateFlow<ShowUiState> = _state.asStateFlow()

    private val calls =
        DetailCalls(viewModelScope, details, accounts, watchChanges, navigate, replace)
    private val loaded = mutableMapOf<String, List<EpisodeEntry>>()
    private var seasonIds = emptyList<String>()
    private var loading: Job? = null
    private var seasonLoading: Job? = null
    private var besideLoading: Job? = null

    /** Episodes marked watched or not since their season was last asked. */
    private val marked = mutableSetOf<String>()

    /**
     * Where the player stopped, by episode, shown over the answers until the open season is asked
     * again.
     */
    private var stops = emptyMap<String, Duration>()

    /** Something was played from here: [ShowUiState.next] follows the show's start episode. */
    private var watchedHere = false
    private val titleKnown = logoKnown && !known?.name.isNullOrBlank()
    private val preview = known?.let {
        ShowFacts(
            name = it.name,
            logo = images.url(it.logo, ImageSize.Logo),
            backdrop = images.url(it.backdropImage, ImageSize.Backdrop),
            startYear = it.year,
            endYear = it.endYear,
            seasonCount = 0,
            genre = null,
            rating = it.officialRating,
        )
    }

    init {
        // Opened by the player in place of the detail below (HandPlayer): shown at once with the
        // positions it stopped at, asked again once the player's stop report is sent, for the new
        // position.
        val fromPlayer = playerStops.pending
        if (fromPlayer) stops = playerStops.positions.toMap()
        watchedHere = fromPlayer
        load()
        if (fromPlayer) reload()
    }

    private fun selectedSeasonId() = seasonIds.getOrNull(_state.value.season)

    private fun load() {
        loading?.cancel()
        seasonLoading?.cancel()
        loaded.clear()
        _state.value = ShowUiState(known = preview, titleKnown = titleKnown)
        loading = viewModelScope.launch {
            forgetSentMarks()
            val early = openSeasonId?.let { async { details.episodes(showId, it) } }
            val show =
                when (val result = details.show(showId)) {
                    is Outcome.Success -> result.value
                    is Outcome.Failure -> return@launch failed(result.error)
                }
            seasonIds = show.seasons.map { it.id }
            val index = seasonIndex(show)
            val start =
                show.startEpisode?.takeIf { openEpisodeId == null || it.id == openEpisodeId }
            // For the tablet's header when the episode to open on is not in its season.
            val showStart = show.startEpisode?.toEntry()?.let(::withStop)
            _state.update {
                it.copy(
                    show = show.toFacts(),
                    seasons = show.seasons.map { s -> SeasonPill(s.id, s.name) },
                    season = index ?: 0,
                    current = start?.toEntry()?.let(::withStop),
                    next = start?.toEntry()?.let(::withStop),
                    rowFocus = openEpisodeId ?: start?.id,
                    cast = show.cast.map { c -> c.toEntry(images) },
                )
            }
            val seasonId =
                index?.let { seasonIds[it] }
                    ?: return@launch _state.update {
                        it.copy(episodes = emptyList(), next = it.next ?: showStart)
                    }
            val result =
                if (early != null && seasonId == openSeasonId) early.await()
                else details.episodes(showId, seasonId)
            val list =
                when (result) {
                    is Outcome.Success ->
                        withMarks(result.value.map { it.toEntry() }.map(::withStop)).also {
                            loaded[seasonId] = it
                        }
                    is Outcome.Failure ->
                        if (calls.signInEnded(result.error)) return@launch else null
                }
            if (selectedSeasonId() != seasonId) return@launch
            // The screen stays; the pills can still open the other seasons.
            if (list == null)
                return@launch _state.update {
                    it.copy(
                        episodes = emptyList(),
                        seasonFailed = true,
                        next = it.next ?: showStart,
                    )
                }
            _state.update { s ->
                val focus = list.indexOfFirst { it.id == s.rowFocus }
                s.copy(
                    episodes = list,
                    current = list.getOrNull(focus) ?: s.current,
                    next = list.getOrNull(focus) ?: s.next ?: showStart,
                    rowFocus = list.getOrNull(focus.coerceAtLeast(0))?.id,
                    // The row starts one card before the episode to open on (boards Detail,
                    // SdOneSeason).
                    rowStart = (focus - 1).coerceAtLeast(0),
                )
            }
        }
    }

    /**
     * The screen is on screen again. Back from the player, the positions it stopped at show at
     * once, then the show and the open season are asked again.
     */
    fun onShown() {
        if (!calls.backFromPlayer()) return
        stops = playerStops.positions.toMap()
        stops.forEach { (id, position) -> changeEpisode(id) { it.copy(position = position) } }
        reload()
    }

    /** The server's content changed: a season or an episode may be new or gone. */
    fun refresh() = reload()

    /** After the load running, if any: its answer may be from before the change. */
    private fun reload() {
        val before = loading
        loading = viewModelScope.launch {
            before?.join()
            if (_state.value.show == null) return@launch
            val seasonId = selectedSeasonId()
            playerStops.sent()
            forgetSentMarks()
            // Other seasons may have changed too (next episode, watched marks): they are asked
            // again when opened.
            loaded.keys.retainAll(setOfNotNull(seasonId))
            val show = async { calls.refresh("show") { details.show(showId) } }
            val episodes = seasonId?.let {
                calls.refresh("season") { details.episodes(showId, it) }
            }
            val s = show.await()
            if (s is Outcome.Success && !showSeasons(s.value)) return@launch
            if (episodes !is Outcome.Success) return@launch
            stops = emptyMap()
            val list = withMarks(episodes.value.map { it.toEntry() })
            loaded[seasonId] = list
            if (selectedSeasonId() != seasonId) return@launch
            _state.update { st ->
                // An episode gone from the season: the one now at its place.
                val at = { id: String? ->
                    list.firstOrNull { it.id == id }
                        ?: st.episodes
                            .orEmpty()
                            .indexOfFirst { it.id == id }
                            .takeIf { it >= 0 }
                            ?.let { list.getOrNull(it.coerceAtMost(list.lastIndex)) }
                }
                // Of another season while its row has not had the focus: it stays.
                val current =
                    if (st.current == null || st.episodes.orEmpty().any { it.id == st.current.id })
                        at(st.current?.id) ?: list.firstOrNull()
                    else st.current
                st.copy(
                    episodes = list,
                    seasonFailed = false,
                    current = list.firstOrNull { it.id == current?.id } ?: current,
                    next = list.firstOrNull { it.id == st.next?.id } ?: st.next,
                    rowFocus = (at(st.rowFocus) ?: list.firstOrNull())?.id,
                )
            }
        }
    }

    /**
     * Shows [show] as asked again: its seasons may have changed. The open season stays open; true
     * then. If it is gone, or the show had none, the season to open on is asked.
     */
    private fun showSeasons(show: Show): Boolean {
        val open = selectedSeasonId()
        seasonIds = show.seasons.map { it.id }
        val index = seasonIds.indexOf(open).takeIf { it >= 0 } ?: seasonIndex(show)
        // Opened on a given episode, the tablet's header keeps it until something is played.
        val start =
            show.startEpisode
                ?.takeIf { openEpisodeId == null || watchedHere }
                ?.let { withMarks(listOf(it.toEntry())).first() }
        _state.update {
            it.copy(
                show = show.toFacts(),
                seasons = show.seasons.map { s -> SeasonPill(s.id, s.name) },
                season = index ?: 0,
                next = start ?: it.next,
                cast = show.cast.map { c -> c.toEntry(images) },
            )
        }
        val now = index?.let { seasonIds[it] }
        if (now == open) return true
        if (now == null)
            _state.update {
                it.copy(episodes = emptyList(), current = null, next = null, rowFocus = null)
            }
        else loadSeason(now)
        return false
    }

    override fun focusEpisode(episode: EpisodeEntry) = _state.update {
        it.copy(current = episode, rowFocus = episode.id)
    }

    /**
     * OK on a pill: the season opens, its row starting at its first unwatched episode (board
     * SdPillOpen).
     */
    override fun openSeason(index: Int) {
        val seasonId = seasonIds.getOrNull(index) ?: return
        if (index == _state.value.season) return
        seasonLoading?.cancel()
        val cached = loaded[seasonId]
        _state.update { it.copy(season = index, episodes = cached, seasonFailed = false) }
        if (cached != null) return showSeason(cached)
        loadSeason(seasonId)
    }

    override fun openNextSeason(episode: EpisodeEntry) {
        if (episode.id == _state.value.episodes?.lastOrNull()?.id) openSeasonBeside(episode, 1)
    }

    override fun openPreviousSeason(episode: EpisodeEntry) {
        if (episode.id == _state.value.episodes?.firstOrNull()?.id) openSeasonBeside(episode, -1)
    }

    /**
     * The open season stays, with the focus on [episode], until the one [step] away is there: it
     * then shows from its first episode, or from its last one going back, watched or not. Nothing
     * opens if the user left that card or that season meanwhile.
     */
    private fun openSeasonBeside(episode: EpisodeEntry, step: Int) {
        val open = selectedSeasonId()
        val seasonId = seasonIds.getOrNull(_state.value.season + step) ?: return
        if (besideLoading?.isActive == true) return
        loaded[seasonId]?.let {
            return showSeasonBeside(seasonId, it, step)
        }
        besideLoading = viewModelScope.launch {
            val result = askSeason(seasonId)
            if (selectedSeasonId() != open || _state.value.current?.id != episode.id) return@launch
            when (result) {
                is Outcome.Success -> showSeasonBeside(seasonId, loaded.getValue(seasonId), step)
                is Outcome.Failure ->
                    if (!calls.signInEnded(result.error)) showSeasonBeside(seasonId, null, step)
            }
        }
    }

    /** [episodes] null: they did not load. */
    private fun showSeasonBeside(seasonId: String, episodes: List<EpisodeEntry>?, step: Int) {
        val index = seasonIds.indexOf(seasonId)
        if (index < 0) return
        seasonLoading?.cancel()
        val list = episodes.orEmpty()
        val at = if (step > 0) 0 else list.lastIndex.coerceAtLeast(0)
        _state.update {
            it.copy(
                season = index,
                episodes = list,
                seasonFailed = episodes == null,
                current = list.getOrNull(at) ?: it.current,
                rowFocus = list.getOrNull(at)?.id,
                rowStart = at,
            )
        }
    }

    /** "Try again" in place of the episodes of a season that did not load. */
    override fun retrySeason() {
        val seasonId = selectedSeasonId() ?: return
        seasonLoading?.cancel()
        _state.update { it.copy(episodes = null, seasonFailed = false) }
        loadSeason(seasonId)
    }

    private fun loadSeason(seasonId: String) {
        seasonLoading = viewModelScope.launch {
            val result = askSeason(seasonId)
            if (selectedSeasonId() != seasonId) return@launch
            when (result) {
                is Outcome.Success -> {
                    val list = loaded.getValue(seasonId)
                    _state.update { it.copy(episodes = list) }
                    showSeason(list)
                }
                is Outcome.Failure ->
                    if (!calls.signInEnded(result.error))
                        _state.update { it.copy(episodes = emptyList(), seasonFailed = true) }
            }
        }
    }

    /** Its episodes go in [loaded]. */
    private suspend fun askSeason(seasonId: String): Outcome<List<Episode>> {
        forgetSentMarks()
        val result = details.episodes(showId, seasonId)
        if (result is Outcome.Success)
            loaded[seasonId] = withMarks(result.value.map { it.toEntry() }.map(::withStop))
        return result
    }

    private fun showSeason(episodes: List<EpisodeEntry>) {
        val first = episodes.indexOfFirst { !it.watched }.coerceAtLeast(0)
        _state.update {
            it.copy(
                current = it.current ?: episodes.getOrNull(first),
                rowFocus = episodes.getOrNull(first)?.id,
                rowStart = first,
            )
        }
    }

    /** An episode in progress resumes where it stopped (HandNew4). */
    override fun play(episode: EpisodeEntry) =
        play(episode, if (episode.inProgress) episode.position else Duration.ZERO)

    private fun play(episode: EpisodeEntry, start: Duration) {
        watchedHere = true
        val show = _state.value.show
        val title = show?.let { PlayerTitle(it.name, episode.name, episode.season, episode.number) }
        calls.play(
            episode.id,
            start,
            PlayerOpening(title, film = false, backdrop = show?.backdrop, showId = showId),
        )
    }

    override fun hold(episode: EpisodeEntry) = _state.update { it.copy(holding = episode) }

    override fun closeWindow() = _state.update { it.copy(holding = null) }

    override fun apply(episode: EpisodeEntry, action: EpisodeAction) {
        closeWindow()
        when (action) {
            EpisodeAction.Resume,
            EpisodeAction.Play -> play(episode)
            EpisodeAction.StartOver -> play(episode, Duration.ZERO)
            EpisodeAction.MarkWatched,
            EpisodeAction.MarkUnwatched ->
                calls.setWatched(
                    episode.id,
                    action == EpisodeAction.MarkWatched,
                    episode.watched,
                    episode.position,
                    { watched, position ->
                        marked += episode.id
                        changeEpisode(episode.id) {
                            it.copy(watched = watched, position = position)
                        }
                    },
                    { toast -> _state.update { it.copy(toast = toast) } },
                )
        }
    }

    /** Marks already on the server need not be kept over the next answer. */
    private fun forgetSentMarks() {
        if (calls.marking == 0) marked.clear()
    }

    /**
     * [list] with the marks made since it was asked, or still being sent, as the screen shows them.
     */
    private fun withMarks(list: List<EpisodeEntry>): List<EpisodeEntry> {
        if (marked.isEmpty()) return list
        val shown =
            (loaded.values.flatten() + listOfNotNull(_state.value.current, _state.value.next))
                .associateBy { it.id }
        return list.map { e ->
            shown[e.id]
                ?.takeIf { e.id in marked }
                ?.let { e.copy(watched = it.watched, position = it.position) } ?: e
        }
    }

    private fun withStop(episode: EpisodeEntry) =
        stops[episode.id]?.let { episode.copy(position = it) } ?: episode

    private fun changeEpisode(id: String, change: (EpisodeEntry) -> EpisodeEntry) {
        val update = { e: EpisodeEntry -> if (e.id == id) change(e) else e }
        loaded.entries.forEach { entry -> entry.setValue(entry.value.map(update)) }
        _state.update { s ->
            s.copy(
                episodes = s.episodes?.map(update),
                current = s.current?.let(update),
                next = s.next?.let(update),
            )
        }
    }

    override fun openPerson(person: PersonEntry) =
        navigate(Screen.Person(person.personId, person.name, person.image))

    override fun retry() = load()

    override fun back() = leave()

    override fun toastShown() = _state.update { it.copy(toast = null) }

    private fun failed(error: DataError) {
        if (!calls.signInEnded(error)) _state.update { it.copy(unreachable = true) }
    }

    /** The season to open: the given one, else the start episode's; null without seasons. */
    private fun seasonIndex(show: Show): Int? {
        if (show.seasons.isEmpty()) return null
        openSeasonId?.let { id ->
            show.seasons
                .indexOfFirst { it.id == id }
                .takeIf { it >= 0 }
                ?.let {
                    return it
                }
        }
        openSeasonNumber?.let { n ->
            show.seasons
                .indexOfFirst { it.number == n }
                .takeIf { it >= 0 }
                ?.let {
                    return it
                }
        }
        val episode = show.startEpisode ?: return 0
        return show.seasons.indexOfFirst { it.id == episode.seasonId }.takeIf { it >= 0 }
            ?: show.seasons
                .indexOfFirst { it.number != null && it.number == episode.seasonNumber }
                .takeIf { it >= 0 }
            ?: 0
    }

    private fun Show.toFacts() =
        ShowFacts(
            name = name,
            logo = images.url(logo, ImageSize.Logo),
            backdrop = images.url(backdropImage, ImageSize.Backdrop),
            startYear = startYear,
            endYear = endYear,
            seasonCount = seasons.countWithoutSpecials(),
            genre = genres.firstOrNull(),
            rating = officialRating,
            overview = overview,
        )

    private fun Episode.toEntry() =
        EpisodeEntry(
            id = id,
            name = name,
            season = seasonNumber,
            number = number,
            runtime = runtime,
            overview = overview,
            image = images.url(image, ImageSize.Still),
            watched = watch.watched,
            position = watch.position,
            guests = guestStars.map { it.toEntry(images) },
        )
}
