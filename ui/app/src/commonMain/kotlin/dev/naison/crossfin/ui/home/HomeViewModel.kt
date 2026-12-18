package dev.naison.crossfin.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.FeaturedTitle
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.Image
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.signInAgainIfEnded
import dev.naison.crossfin.ui.design.ImageKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import dev.naison.crossfin.ui.player.PlayerOpening
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.player.PlayerTitle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** A carousel slide. [film]: the meta line, drawn only for a film. [start]: where a film stopped. */
data class Slide(
    val id: String,
    val title: String,
    val film: FilmFacts?,
    val overview: String?,
    val image: String?,
    /** The title as a picture (HandNew5); null: the title is text. */
    val logo: String?,
    val kind: ItemKind,
    val start: Duration,
)

/** "2026 · 2 h 52 min · Adventure": the parts the server gave. */
data class FilmFacts(val year: Int?, val runtime: Duration?, val genre: String?)

/** A "Continue watching" card: an episode ("S1 E2") or a film (its year). [progress]: null for a next episode. */
data class ContinueEntry(
    val id: String,
    val title: String,
    val season: Int?,
    val episode: Int?,
    val year: Int?,
    val image: String?,
    val kind: ImageKind,
    val progress: Float?,
    val start: Duration,
)

/** A poster of a "Recently added" row. [remaining]: episodes left, for a show. [open]: the detail screen. */
data class PosterEntry(
    val id: String,
    val title: String,
    val image: String?,
    val kind: ImageKind,
    val watched: Boolean,
    val remaining: Int?,
    val open: Screen?,
)

data class LatestRow(val library: Library, val items: List<PosterEntry>)

data class HomeContent(
    val libraries: List<Library>,
    val slides: List<Slide>,
    val continueWatching: List<ContinueEntry>,
    val rows: List<LatestRow>,
)

enum class HomeToast { CantPlayEpisode }

/**
 * [content] null: loading (board HoLoad). [unreachable]: board ShErr1. [slide]: the carousel slide
 * shown. [askExit]: the "Leave the app?" window (board ExitAsk).
 */
data class HomeUiState(
    val content: HomeContent? = null,
    val unreachable: Boolean = false,
    val slide: Int = 0,
    val askExit: Boolean = false,
    val toast: HomeToast? = null,
)

/** What the user can do on Home. Default bodies do nothing, for screenshots. */
interface HomeActions {
    fun openLibrary(library: Library) {}
    fun openSearch() {}
    fun openSettings() {}
    fun play(slide: Slide) {}
    fun more(slide: Slide) {}
    fun previousSlide() {}
    fun nextSlide() {}
    fun onHeroFocus(focused: Boolean) {}
    fun play(entry: ContinueEntry) {}
    fun open(entry: PosterEntry) {}
    fun retry() {}
    fun back() {}
    fun leave() {}
    fun toastShown() {}
}

/**
 * Home. Loads everything at once; coming back to Home ([onShown]) reloads it without the loading
 * state, so that "Continue watching" follows what was just played. The carousel moves on every
 * [SLIDE_TIME] while Home is on screen and the focus is not on the hero.
 */
class HomeViewModel(
    private val home: HomeRepository,
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val open: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
    private val exit: () -> Unit,
) : ViewModel(), HomeActions {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var loading: Job? = null
    private var playing: Job? = null
    private var timer: Job? = null
    private var visible = false
    private var heroFocused = false

    init {
        load()
    }

    private fun load() {
        loading?.cancel()
        _state.update { it.copy(content = null, unreachable = false) }
        loading = viewModelScope.launch {
            when (val loaded = fetch()) {
                is Outcome.Success -> _state.update { it.copy(content = loaded.value, slide = 0) }
                is Outcome.Failure -> failed(loaded.error, showError = true)
            }
            updateTimer()
        }
    }

    /** Home is on screen again, or for the first time. */
    fun onShown() {
        visible = true
        updateTimer()
        if (_state.value.content == null || loading?.isActive == true) return
        loading = viewModelScope.launch {
            PlayerStops.sent()
            when (val loaded = fetch()) {
                is Outcome.Success -> _state.update {
                    val slides = loaded.value.slides.size
                    it.copy(content = loaded.value, slide = if (slides == 0) 0 else it.slide % slides)
                }
                // The screen keeps what it shows; only a sign in the server ended changes it.
                is Outcome.Failure -> failed(loaded.error, showError = false)
            }
            updateTimer()
        }
    }

    fun onHidden() {
        visible = false
        updateTimer()
    }

    override fun retry() = load()

    override fun openLibrary(library: Library) = open(Screen.Library(library.id, _state.value.content?.libraries.orEmpty()))

    override fun openSearch() = open(Screen.Search)

    override fun openSettings() = open(Screen.Settings)

    override fun more(slide: Slide) = open(if (slide.kind == ItemKind.Series) Screen.Show(slide.id) else Screen.Film(slide.id))

    override fun play(entry: ContinueEntry) {
        val film = entry.kind == ImageKind.Film
        val title = PlayerTitle(entry.title, season = entry.season, number = entry.episode, year = entry.year.takeIf { film })
        open(Screen.Player(entry.id, entry.start, PlayerOpening(title, film, backdrop = entry.image)))
    }

    override fun open(entry: PosterEntry) {
        entry.open?.let(open)
    }

    /** A film plays from where it stopped; a show plays its start episode (see [dev.naison.crossfin.core.Show.startEpisode]). */
    override fun play(slide: Slide) {
        if (slide.kind != ItemKind.Series) {
            val opening = PlayerOpening(PlayerTitle(slide.title, year = slide.film?.year), film = slide.kind == ItemKind.Movie, backdrop = slide.image)
            return open(Screen.Player(slide.id, slide.start, opening))
        }
        if (playing?.isActive == true) return
        playing = viewModelScope.launch {
            val episode = (details.show(slide.id) as? Outcome.Success)?.value?.startEpisode
            if (episode == null) _state.update { it.copy(toast = HomeToast.CantPlayEpisode) }
            else open(
                Screen.Player(
                    episode.id,
                    episode.watch.position,
                    PlayerOpening(PlayerTitle(slide.title, episode.name, episode.seasonNumber, episode.number), film = false, backdrop = slide.image),
                ),
            )
        }
    }

    override fun previousSlide() = moveSlide(-1)

    override fun nextSlide() = moveSlide(1)

    override fun onHeroFocus(focused: Boolean) {
        heroFocused = focused
        updateTimer()
    }

    override fun back() {
        _state.update { it.copy(askExit = !it.askExit) }
        updateTimer()
    }

    override fun leave() = exit()

    override fun toastShown() = _state.update { it.copy(toast = null) }

    private fun moveSlide(step: Int) = _state.update {
        val count = it.content?.slides?.size ?: 0
        if (count == 0) it else it.copy(slide = (it.slide + step + count) % count)
    }

    private fun updateTimer() {
        val run = visible && !heroFocused && !_state.value.askExit && (_state.value.content?.slides?.size ?: 0) > 1
        if (!run) {
            timer?.cancel()
            timer = null
        } else if (timer == null) {
            timer = viewModelScope.launch {
                while (true) {
                    delay(SLIDE_TIME)
                    moveSlide(1)
                }
            }
        }
    }

    private fun failed(error: DataError, showError: Boolean) {
        if (!signInAgainIfEnded(error, accounts, replace) && showError) {
            _state.update { it.copy(unreachable = true) }
        }
    }

    private suspend fun fetch(): Outcome<HomeContent> = coroutineScope {
        val libraries = when (val result = home.libraries()) {
            is Outcome.Success -> result.value
            is Outcome.Failure -> return@coroutineScope result
        }
        val continueWatching = async { home.continueWatching() }
        val featured = async { home.featured(libraries) }
        val latest = libraries.map { async { home.latest(it.id) } }
        val c = continueWatching.await()
        val f = featured.await()
        val l = latest.awaitAll()
        listOf(c, f, *l.toTypedArray()).filterIsInstance<Outcome.Failure>().firstOrNull()?.let { return@coroutineScope it }
        Outcome.Success(
            homeContent(
                libraries,
                (f as Outcome.Success).value,
                (c as Outcome.Success).value,
                l.map { (it as Outcome.Success).value },
            ),
        )
    }

    /**
     * The rows of Home, in order: "Continue watching", then one "Recently added in <library>" row
     * per library, in the server's order. A row with nothing in it is left out by the screen.
     */
    private fun homeContent(libraries: List<Library>, featured: List<FeaturedTitle>, continueWatching: List<Item>, latest: List<List<Item>>) =
        HomeContent(
            libraries = libraries,
            slides = featured.map { it.toSlide() },
            continueWatching = continueWatching.map { it.toContinueEntry() },
            rows = libraries.zip(latest) { library, items -> LatestRow(library, items.map { it.toPosterEntry() }) },
        )

    private fun FeaturedTitle.toSlide() = Slide(
        id = item.id,
        title = item.name,
        film = if (item.kind == ItemKind.Series) null else FilmFacts(item.year, item.runtime, genres.firstOrNull()),
        overview = overview,
        image = url(item.backdropImage, 1280, 720),
        logo = url(logo, LOGO_WIDTH, LOGO_HEIGHT),
        kind = item.kind,
        start = item.watch.position,
    )

    private fun Item.toContinueEntry(): ContinueEntry {
        val episode = kind == ItemKind.Episode
        val position = watch.position
        val length = runtime
        return ContinueEntry(
            id = id,
            title = if (episode) seriesName ?: name else name,
            season = if (episode) seasonNumber else null,
            episode = if (episode) episodeNumber else null,
            year = if (episode) null else year,
            // Landscape cards: an episode's own picture is a still; a film's is a poster, so its thumb or backdrop.
            image = url(if (episode) primaryImage ?: thumbImage else thumbImage ?: backdropImage, 396, 225),
            kind = if (episode) ImageKind.Episode else ImageKind.Film,
            // Without a runtime the share played is unknown: no bar.
            progress = if (position > Duration.ZERO && length != null && length > Duration.ZERO) (position / length).toFloat() else null,
            start = position,
        )
    }

    private fun Item.toPosterEntry(): PosterEntry {
        val film = kind == ItemKind.Movie
        return PosterEntry(
            id = id,
            title = if (kind == ItemKind.Episode || kind == ItemKind.Season) seriesName ?: name else name,
            image = url(primaryImage, 208, 312),
            kind = if (film) ImageKind.Film else ImageKind.Show,
            watched = watch.played,
            remaining = if (film) null else watch.unplayedCount?.takeIf { it > 0 },
            open = when (kind) {
                ItemKind.Movie -> Screen.Film(id)
                ItemKind.Series -> Screen.Show(id)
                ItemKind.Season, ItemKind.Episode -> seriesId?.let { Screen.Show(it) }
                else -> null
            },
        )
    }

    private fun url(image: Image?, width: Int, height: Int) = image?.let { images.url(it, width, height) }
}

/** Largest logo picture asked of the server, in pixels: twice the 720 × 160 px box of HandNew5, for 4K TVs. */
private const val LOGO_WIDTH = 1440
private const val LOGO_HEIGHT = 320

/** Board HandBehave says 8 seconds; the owner changed it to 10. */
val SLIDE_TIME = 10.seconds
