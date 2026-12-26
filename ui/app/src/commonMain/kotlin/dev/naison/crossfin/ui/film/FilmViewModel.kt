package dev.naison.crossfin.ui.film

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.Film
import dev.naison.crossfin.core.HdrFormat
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.MediaFacts
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.design.ImageSize
import dev.naison.crossfin.ui.design.url
import dev.naison.crossfin.ui.detail.DetailCalls
import dev.naison.crossfin.ui.detail.PersonEntry
import dev.naison.crossfin.ui.detail.WatchToast
import dev.naison.crossfin.ui.detail.toEntry
import dev.naison.crossfin.ui.player.PlayerOpening
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.player.PlayerTitle
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlin.time.Duration
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the film detail shows. [badges]: see [qualityBadges]. */
data class FilmDetail(
    val id: String,
    val name: String,
    val logo: String?,
    val backdrop: String?,
    val year: Int?,
    val rating: String?,
    val runtime: Duration?,
    val watched: Boolean,
    val position: Duration,
    val overview: String?,
    val badges: List<String>,
    val directors: List<String>,
    val cast: List<PersonEntry>,
    /**
     * False: what the card that opened the screen knows, while the film loads (board FiLoadKnown).
     */
    val complete: Boolean = true,
    /** False: [watched] and [position] may be old; the buttons wait for the film. */
    val watchKnown: Boolean = true,
) {
    /** A resume position, played or not: the server keeps it on a film marked watched. */
    val inProgress: Boolean
        get() = position > Duration.ZERO

    /** What the mark button does: true marks as watched, which also clears the position. */
    val marksWatched: Boolean
        get() = inProgress || !watched
}

/**
 * [film] null: loading with nothing known (board FiLoad); see [FilmDetail.complete]. [unreachable]:
 * board ShErr1.
 */
data class FilmUiState(
    val film: FilmDetail? = null,
    val unreachable: Boolean = false,
    val toast: WatchToast? = null,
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
 * Film detail: one call. While it runs, what the opener knows ([known], [overview]) shows, buttons
 * included (HandNew13), unless a watch state changed in the app since the opener got them
 * ([knownAt], [WatchChanges]). "Mark as watched" changes the buttons at once and goes back with a
 * toast if the server refuses (HandBehave); an answer asked before the mark, or while it is sent,
 * keeps it. Back from the player ([onShown]), the position it stopped at shows at once, then the
 * film is asked again, after the load running if any, without the loading state, for what playback
 * changed; so it is when the server's content changed ([refresh]).
 */
@AssistedInject
class FilmViewModel(
    private val details: DetailsRepository,
    accounts: AccountRepository,
    private val images: ImageUrls,
    private val watchChanges: WatchChanges,
    private val playerStops: PlayerStops,
    @Assisted private val filmId: String,
    @Assisted known: Item?,
    @Assisted overview: String?,
    @Assisted knownAt: Int,
    @Assisted private val navigate: (Screen) -> Unit,
    @Assisted replace: (List<Screen>) -> Unit,
    @Assisted private val leave: () -> Unit,
) : ViewModel(), FilmActions {
    @AssistedFactory
    fun interface Factory {
        fun create(
            filmId: String,
            known: Item?,
            overview: String?,
            knownAt: Int,
            navigate: (Screen) -> Unit,
            replace: (List<Screen>) -> Unit,
            leave: () -> Unit,
        ): FilmViewModel
    }

    private val _state = MutableStateFlow(FilmUiState())
    val state: StateFlow<FilmUiState> = _state.asStateFlow()

    private val calls =
        DetailCalls(viewModelScope, details, accounts, watchChanges, navigate, replace)
    private var loading: Job? = null

    /** Watched marks made on this screen. */
    private var marks = 0
    private val preview = known?.let {
        FilmDetail(
            id = filmId,
            name = it.name,
            logo = images.url(it.logo, ImageSize.Logo),
            backdrop = images.url(it.backdropImage, ImageSize.Backdrop),
            year = it.year,
            rating = it.officialRating,
            runtime = it.runtime,
            watched = it.watch.watched,
            position = it.watch.position,
            overview = overview,
            badges = emptyList(),
            directors = emptyList(),
            cast = emptyList(),
            complete = false,
            watchKnown = knownAt == watchChanges.count,
        )
    }

    init {
        load()
    }

    private fun load() {
        loading?.cancel()
        _state.value = FilmUiState(preview)
        loading = viewModelScope.launch { ask(first = true) }
    }

    /**
     * The screen is on screen again. Back from the player, the position it stopped at shows at
     * once, and again over the answer of the load running if any; then the film is asked again.
     */
    fun onShown() {
        if (!calls.backFromPlayer()) return
        val stop = playerStops.positions[filmId]
        val showStop = {
            if (stop != null) _state.update { s -> s.copy(film = s.film?.copy(position = stop)) }
        }
        showStop()
        val before = loading
        loading = viewModelScope.launch {
            before?.join()
            if (_state.value.film?.complete != true) return@launch
            showStop()
            playerStops.sent()
            ask(first = false)
        }
    }

    /** The server's content changed. */
    fun refresh() {
        val before = loading
        loading = viewModelScope.launch {
            before?.join()
            if (_state.value.film?.complete != true) return@launch
            playerStops.sent()
            ask(first = false)
        }
    }

    /**
     * [first]: a failure is the full-screen error; else it is tried again, and the screen stays as
     * it is.
     */
    private suspend fun ask(first: Boolean) {
        val before = marks
        val result =
            if (first) details.film(filmId) else calls.refresh("film") { details.film(filmId) }
        when (result) {
            is Outcome.Success ->
                _state.update { s ->
                    val film = result.value.toDetail()
                    val shown =
                        s.film?.takeIf { it.watchKnown && (marks != before || calls.marking > 0) }
                    s.copy(
                        film =
                            if (shown == null) film
                            else film.copy(watched = shown.watched, position = shown.position),
                    )
                }
            is Outcome.Failure ->
                if (first && !calls.signInEnded(result.error))
                    _state.update { it.copy(unreachable = true) }
        }
    }

    override fun resume() =
        _state.value.film
            ?.takeIf { it.watchKnown }
            ?.let { calls.play(it.id, it.position, it.opening()) } ?: Unit

    override fun startOver() = play()

    override fun play() =
        _state.value.film
            ?.takeIf { it.watchKnown }
            ?.let { calls.play(it.id, Duration.ZERO, it.opening()) } ?: Unit

    private fun FilmDetail.opening() =
        PlayerOpening(PlayerTitle(name, year = year), film = true, backdrop = backdrop)

    override fun toggleWatched() {
        val film = _state.value.film?.takeIf { it.watchKnown } ?: return
        marks++
        calls.setWatched(
            film.id,
            film.marksWatched,
            film.watched,
            film.position,
            { watched, position ->
                _state.update { s ->
                    s.copy(film = s.film?.copy(watched = watched, position = position))
                }
            },
            { toast -> _state.update { it.copy(toast = toast) } },
        )
    }

    override fun openPerson(person: PersonEntry) =
        navigate(Screen.Person(person.personId, person.name, person.image))

    override fun retry() = load()

    override fun back() = leave()

    override fun toastShown() = _state.update { it.copy(toast = null) }

    private fun Film.toDetail() =
        FilmDetail(
            id = id,
            name = name,
            logo = images.url(logo, ImageSize.Logo),
            backdrop = images.url(backdropImage, ImageSize.Backdrop),
            year = year,
            rating = officialRating,
            runtime = runtime,
            watched = watch.watched,
            position = watch.position,
            overview = overview,
            badges = qualityBadges(media),
            directors = directors.map { it.name },
            cast = cast.map { it.toEntry(images) },
        )
}

/**
 * The badges after the film's facts (board Film): resolution ("4K", "1080p", "720p", "SD") from the
 * picture size; HDR format, none for a standard picture; sound, the format and channel layout of
 * the default audio track ("DTS-HD MA 5.1").
 */
fun qualityBadges(media: MediaFacts?): List<String> {
    if (media == null) return emptyList()
    val w = media.width ?: 0
    val h = media.height ?: 0
    val resolution =
        when {
            w == 0 && h == 0 -> null
            // Width first: a wide film in 4K is 3840 × 1600.
            w >= 3200 || h >= 2000 -> "4K"
            w >= 1800 || h >= 1000 -> "1080p"
            w >= 1200 || h >= 700 -> "720p"
            else -> "SD"
        }
    val hdr =
        when (media.hdr) {
            HdrFormat.Hdr10 -> "HDR10"
            HdrFormat.Hdr10Plus -> "HDR10+"
            HdrFormat.DolbyVision -> "Dolby Vision"
            HdrFormat.Hlg -> "HLG"
            null -> null
        }
    val sound =
        listOfNotNull(
                soundFormat(media.audioProfile, media.audioCodec),
                channels(media.audioChannelLayout),
            )
            .joinToString(" ")
    return listOfNotNull(resolution, hdr, sound.ifEmpty { null })
}

/**
 * The format as the server's own track titles write it (jellyfin v12.4, MediaStream.DisplayTitle
 * and AudioCodec.GetFriendlyName): the profile when it names the format ("DTS-HD MA"), not AAC's
 * "LC"; else the codec, with the server's names for ac3, eac3 and dca.
 */
private fun soundFormat(profile: String?, codec: String?): String? {
    if (!profile.isNullOrBlank() && !profile.equals("lc", ignoreCase = true)) return profile
    return when (codec?.lowercase()) {
        null,
        "" -> null
        "ac3" -> "Dolby Digital"
        "eac3" -> "Dolby Digital+"
        "dca",
        "dts" -> "DTS"
        else -> codec.uppercase()
    }
}

/**
 * The layout as the board writes it, "2.0", "5.1", "7.1", from ffmpeg's names ("stereo",
 * "5.1(side)").
 */
private fun channels(layout: String?): String? {
    val name = layout?.lowercase()?.substringBefore('(')?.trim() ?: return null
    return when {
        name == "mono" -> "1.0"
        name == "stereo" -> "2.0"
        name == "quad" -> "4.0"
        CHANNELS.matches(name) -> name
        else -> null
    }
}

private val CHANNELS = Regex("""\d+\.\d+(\.\d+)?""")
