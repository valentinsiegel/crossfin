package dev.naison.crossfin.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.naison.crossfin.core.AccountRepository
import dev.naison.crossfin.core.DataError
import dev.naison.crossfin.core.DetailsRepository
import dev.naison.crossfin.core.FeaturedTitle
import dev.naison.crossfin.core.HomeRepository
import dev.naison.crossfin.core.ImageUrls
import dev.naison.crossfin.core.Item
import dev.naison.crossfin.core.ItemKind
import dev.naison.crossfin.core.Library
import dev.naison.crossfin.core.Outcome
import dev.naison.crossfin.core.countWithoutSpecials
import dev.naison.crossfin.ui.ItemCard
import dev.naison.crossfin.ui.Screen
import dev.naison.crossfin.ui.WatchChanges
import dev.naison.crossfin.ui.toCard
import dev.naison.crossfin.ui.signInAgainIfEnded
import dev.naison.crossfin.ui.design.ImageKind
import dev.naison.crossfin.ui.design.Picture
import dev.naison.crossfin.ui.design.url
import dev.naison.crossfin.ui.update.UpdateNews
import dev.naison.crossfin.ui.update.Updates
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import dev.naison.crossfin.ui.player.PlayerOpening
import dev.naison.crossfin.ui.player.PlayerStops
import dev.naison.crossfin.ui.player.PlayerTitle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A carousel slide. [film] or [show]: the meta line. [start]: where a film stopped. [open]: the
 * screen More opens, with what the slide knows.
 */
data class Slide(
    val id: String,
    val title: String,
    val film: FilmFacts?,
    val show: ShowSlideFacts?,
    val overview: String?,
    val image: String?,
    /** The title as a picture (HandNew5); null: the title is text. */
    val logo: String?,
    val kind: ItemKind,
    val start: Duration,
    val open: Screen,
)

/** "2026 · 2 h 52 min · Adventure": the parts the server gave. */
data class FilmFacts(val year: Int?, val runtime: Duration?, val genre: String?)

/**
 * "2011–2018 · 7 seasons · Comedy", "2019– · 2 seasons · Drama" for a show still [running] (board
 * HoShowSlide). [seasons]: null while they load or when they failed; specials are not counted.
 */
data class ShowSlideFacts(val startYear: Int?, val endYear: Int?, val running: Boolean, val seasons: Int?, val genre: String?)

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

/** A "Recently added" row: posters, a season or an episode being drawn as its show. [items] null: loading. */
data class LatestRow(val library: Library, val items: List<ItemCard>?)

/**
 * What Home shows once its libraries are known. [slides], [continueWatching] and the rows' items are
 * null while they load; a part that failed is empty, as when the server has nothing for it.
 */
data class HomeContent(
    val libraries: List<Library>,
    val slides: List<Slide>?,
    val continueWatching: List<ContinueEntry>?,
    val rows: List<LatestRow>,
)

sealed interface HomeToast {
    data object CantPlayEpisode : HomeToast

    /** HoUpdated, HoUpdateReady. */
    data class Update(val news: UpdateNews) : HomeToast
}

/**
 * [content] null: the libraries load (board HoLoad). [unreachable]: board ShErr1. [slide]: the carousel slide
 * shown; [carouselMoves]: it changes once it has shown [SLIDE_TIME], counted while it moves (the dot
 * timer of AnHeroNorm); [slideShown]: the time it has shown so far, when it last started to move or
 * stopped. [askExit]: the "Leave the app?" window (board ExitAsk).
 */
data class HomeUiState(
    val content: HomeContent? = null,
    val unreachable: Boolean = false,
    val slide: Int = 0,
    val carouselMoves: Boolean = false,
    val slideShown: Duration = Duration.ZERO,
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
    fun onHeroOnScreen(onScreen: Boolean) {}
    fun play(entry: ContinueEntry) {}
    fun open(entry: ItemCard) {}
    fun retry() {}
    fun back() {}
    fun leave() {}
    fun toastShown() {}
}

/**
 * Home. The libraries first: their failure is the full-screen error. Then the carousel, "Continue
 * watching" and each "Recently added" row, all at once, each shown as it arrives. Coming back to
 * Home ([onShown]) after a watch state changed in the app ([WatchChanges]) asks those parts again,
 * without the loading state; else nothing is asked. The carousel moves on once a slide has shown
 * [SLIDE_TIME] while Home and the carousel are on screen and the focus is not on the hero: a pause
 * keeps the time shown, measured on [clock]. Off screen (the page scrolled to a lower row) it waits:
 * a change there would load and crossfade pictures no one sees, and the carousel would draw frames.
 */
class HomeViewModel(
    private val home: HomeRepository,
    private val details: DetailsRepository,
    private val accounts: AccountRepository,
    private val images: ImageUrls,
    private val navigate: (Screen) -> Unit,
    private val replace: (List<Screen>) -> Unit,
    private val exit: () -> Unit,
    private val clock: TimeSource = TimeSource.Monotonic,
    private val updates: Updates? = null,
) : ViewModel(), HomeActions {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private var loading: Job? = null
    private var playing: Job? = null
    private var timer: Job? = null

    /** Time the current slide has shown while the carousel moved, before [movingSince]. */
    private var slideShown = Duration.ZERO
    private var movingSince: TimeMark? = null
    private var visible = false
    private var heroFocused = false
    private var heroOnScreen = true

    /** [WatchChanges.count] when the parts were last asked. */
    private var watchChanges = 0

    init {
        load()
        // The app's update news: taken once the toast shows on screen, dropped if Settings dealt with it first.
        if (updates != null) {
            viewModelScope.launch {
                updates.state.map { it.news }.distinctUntilChanged().collect { news ->
                    _state.update {
                        when {
                            news != null -> it.copy(toast = HomeToast.Update(news))
                            it.toast is HomeToast.Update -> it.copy(toast = null)
                            else -> it
                        }
                    }
                }
            }
        }
    }

    private fun load() {
        loading?.cancel()
        _state.update { it.copy(content = null, unreachable = false) }
        watchChanges = WatchChanges.count
        loading = viewModelScope.launch {
            val libraries = when (val answer = home.libraries()) {
                is Outcome.Success -> answer.value
                is Outcome.Failure -> return@launch failed(answer.error, showError = true)
            }
            _state.update { it.copy(content = HomeContent(libraries, null, null, libraries.map { LatestRow(it, null) }), slide = 0) }
            loadParts(libraries, reload = false)
        }
    }

    /** Home is on screen again, or for the first time. */
    fun onShown() {
        visible = true
        updateTimer()
        val libraries = _state.value.content?.libraries ?: return
        if (loading?.isActive == true || watchChanges == WatchChanges.count) return
        watchChanges = WatchChanges.count
        loading = viewModelScope.launch {
            PlayerStops.sent()
            loadParts(libraries, reload = true)
        }
    }

    /**
     * Asks the carousel, "Continue watching" and the rows at once; each part shows when it arrives. A
     * part that fails is left out ([reload]: the screen keeps what it shows); a sign in the server
     * ended opens the password form, once.
     */
    private suspend fun loadParts(libraries: List<Library>, reload: Boolean) = coroutineScope {
        var ended = false
        fun <T> part(answer: Outcome<T>, show: (T?) -> Unit) {
            when (answer) {
                is Outcome.Success -> show(answer.value)
                is Outcome.Failure -> {
                    if (!ended && signInAgainIfEnded(answer.error, accounts, replace)) ended = true
                    if (!reload) show(null)
                }
            }
        }
        launch {
            part(home.featured(libraries)) { featured ->
                _state.update {
                    // A reload keeps the season counts it had until they are asked again.
                    val before = it.content?.slides.orEmpty().associate { s -> s.id to s.show?.seasons }
                    val slides = featured.orEmpty().map { title ->
                        val slide = title.toSlide()
                        slide.copy(show = slide.show?.copy(seasons = before[slide.id]))
                    }
                    val slide = if (reload && slides.isNotEmpty()) it.slide % slides.size else 0
                    it.copy(content = it.content?.copy(slides = slides), slide = slide)
                }
                updateTimer()
                featured.orEmpty().filter { it.item.kind == ItemKind.Series }.forEach { title -> launch { countSeasons(title.item.id) } }
            }
        }
        launch {
            part(home.continueWatching()) { items ->
                val entries = items.orEmpty().map { it.toContinueEntry() }
                _state.update { it.copy(content = it.content?.copy(continueWatching = entries)) }
            }
        }
        libraries.forEach { library ->
            launch {
                part(home.latest(library.id)) { items ->
                    val cards = items.orEmpty().map { it.toCard(images, asShow = true) }
                    _state.update { state ->
                        val content = state.content ?: return@update state
                        state.copy(content = content.copy(rows = content.rows.map { if (it.library.id == library.id) it.copy(items = cards) else it }))
                    }
                }
            }
        }
    }

    /** The number of seasons of a show slide: asked after the carousel shows; without it, the line has no count. */
    private suspend fun countSeasons(showId: String) {
        val seasons = (details.seasons(showId) as? Outcome.Success)?.value ?: return
        _state.update { state ->
            val content = state.content ?: return@update state
            val slides = content.slides?.map { slide ->
                if (slide.id == showId) slide.copy(show = slide.show?.copy(seasons = seasons.countWithoutSpecials())) else slide
            }
            state.copy(content = content.copy(slides = slides))
        }
    }

    fun onHidden() {
        visible = false
        updateTimer()
    }

    override fun retry() = load()

    override fun openLibrary(library: Library) = navigate(Screen.Library(library.id, _state.value.content?.libraries.orEmpty()))

    override fun openSearch() = navigate(Screen.Search)

    override fun openSettings() = navigate(Screen.Settings)

    override fun more(slide: Slide) = navigate(slide.open)

    override fun play(entry: ContinueEntry) {
        val film = entry.kind == ImageKind.Film
        val title = PlayerTitle(entry.title, season = entry.season, number = entry.episode, year = entry.year.takeIf { film })
        navigate(Screen.Player(entry.id, entry.start, PlayerOpening(title, film, backdrop = entry.image)))
    }

    override fun open(entry: ItemCard) {
        entry.open?.let(navigate)
    }

    /** A film plays from where it stopped; a show plays its start episode (see [dev.naison.crossfin.core.Show.startEpisode]). */
    override fun play(slide: Slide) {
        if (slide.kind != ItemKind.Series) {
            val opening = PlayerOpening(PlayerTitle(slide.title, year = slide.film?.year), film = slide.kind == ItemKind.Movie, backdrop = slide.image)
            return navigate(Screen.Player(slide.id, slide.start, opening))
        }
        if (playing?.isActive == true) return
        playing = viewModelScope.launch {
            val episode = (details.show(slide.id) as? Outcome.Success)?.value?.startEpisode
            if (episode == null) _state.update { it.copy(toast = HomeToast.CantPlayEpisode) }
            else navigate(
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

    override fun onHeroOnScreen(onScreen: Boolean) {
        heroOnScreen = onScreen
        updateTimer()
    }

    override fun back() {
        _state.update { it.copy(askExit = !it.askExit) }
        updateTimer()
    }

    override fun leave() = exit()

    override fun toastShown() {
        if (_state.value.toast is HomeToast.Update) updates?.newsShown()
        _state.update { it.copy(toast = null) }
    }

    private fun moveSlide(step: Int) {
        val count = _state.value.content?.slides?.size ?: 0
        if (count == 0) return
        timer?.cancel()
        timer = null
        movingSince = null
        slideShown = Duration.ZERO
        _state.update { it.copy(slide = (it.slide + step + count) % count, slideShown = Duration.ZERO) }
        updateTimer()
    }

    private fun updateTimer() {
        val run = visible && heroOnScreen && !heroFocused && !_state.value.askExit && (_state.value.content?.slides?.size ?: 0) > 1
        if (!run) {
            movingSince?.let { slideShown += it.elapsedNow() }
            movingSince = null
            timer?.cancel()
            timer = null
        } else if (timer == null) {
            movingSince = clock.markNow()
            timer = viewModelScope.launch {
                delay((SLIDE_TIME - slideShown).coerceAtLeast(Duration.ZERO))
                timer = null
                moveSlide(1)
            }
        }
        _state.update { it.copy(carouselMoves = run, slideShown = slideShown) }
    }

    private fun failed(error: DataError, showError: Boolean) {
        if (!signInAgainIfEnded(error, accounts, replace) && showError) {
            _state.update { it.copy(unreachable = true) }
        }
    }

    private fun FeaturedTitle.toSlide() = Slide(
        id = item.id,
        title = item.name,
        film = if (item.kind == ItemKind.Series) null else FilmFacts(item.year, item.runtime, genres.firstOrNull()),
        show = if (item.kind == ItemKind.Series) ShowSlideFacts(item.year, item.endYear, running, null, genres.firstOrNull()) else null,
        overview = overview,
        image = images.url(item.backdropImage, Picture.Backdrop),
        logo = images.url(logo, Picture.Logo),
        kind = item.kind,
        start = item.watch.position,
        open = if (item.kind == ItemKind.Series) Screen.Show(item.id, known = item) else Screen.Film(item.id, known = item, overview = overview),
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
            // Landscape cards: an episode's own picture is a still; a film's is a poster, so its backdrop or thumb.
            image = images.url(if (episode) primaryImage ?: thumbImage else backdropImage ?: thumbImage, Picture.Still),
            kind = if (episode) ImageKind.Episode else ImageKind.Film,
            // Without a runtime the share played is unknown: no bar.
            progress = if (position > Duration.ZERO && length != null && length > Duration.ZERO) (position / length).toFloat() else null,
            start = position,
        )
    }

}

/** Time each carousel slide shows. */
val SLIDE_TIME = 10.seconds
